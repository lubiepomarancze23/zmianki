package pl.zmianki;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Świecące kształty: aury i ślady. Zasłaniają je bloki, jak wszystko inne w świecie. */
public final class Shapes {
    private static final double TAU = Math.PI * 2;
    private static final long[] LIFE = {900, 1800, 3200};

    private record Stamp(UUID owner, Vec3d pos, double yaw, long born, int side) {}

    private static final Deque<Stamp> STAMPS = new ArrayDeque<>();
    private static final Map<UUID, Stamp> LAST = new HashMap<>();

    private static VertexConsumer buffer;
    private static Matrix4f matrix;
    private static Vec3d camera;

    static void init() {
        WorldRenderEvents.AFTER_ENTITIES.register(Shapes::render);
    }

    static void clear() {
        STAMPS.clear();
        LAST.clear();
    }

    /** Co tick: zostawia ślad, gdy gracz przeszedł wystarczająco daleko. */
    static void step(PlayerEntity p) {
        Vec3d pos = p.getPos();
        Stamp last = LAST.get(p.getUuid());
        int style = Visuals.opt("trail.style", 0, 6);
        double gap = style == 0 ? 0.2 : new double[]{1.3, 0.8, 0.5}[Visuals.opt("trail.amount", 1, 3)];
        long now = System.currentTimeMillis();
        if (last != null && last.pos().squaredDistanceTo(pos) < gap * gap) return;
        double yaw = last == null ? 0 : Math.atan2(pos.z - last.pos().z, pos.x - last.pos().x);
        Stamp stamp = new Stamp(p.getUuid(), pos, yaw, now, last == null ? 1 : -last.side());
        LAST.put(p.getUuid(), stamp);
        STAMPS.add(stamp);
        while (STAMPS.size() > 600) STAMPS.removeFirst();
    }

    private static void render(WorldRenderContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null || client.player == null
                || context.consumers() == null || context.matrixStack() == null) return;
        buffer = context.consumers().getBuffer(RenderLayer.getLightning());
        matrix = context.matrixStack().peek().getPositionMatrix();
        camera = context.camera().getPos();
        float delta = context.tickCounter().getTickDelta(false);
        long now = System.currentTimeMillis();

        STAMPS.removeIf(s -> now - s.born() > LIFE[Visuals.opt("trail.life", 1, 3)]);
        if (Visuals.on("trail")) trails(now);

        if (!Visuals.on("aura")) return;
        double time = now % 1_000_000 / 1000.0;
        for (PlayerEntity p : client.world.getPlayers()) {
            if (!Effects.visible(p) || !Effects.allowed("aura", p == client.player)) continue;
            int style = Visuals.opt("aura.style", 0, 6);
            // w pierwszej osobie u siebie tylko krąg pod nogami, żeby nic nie zasłaniało widoku
            if (p == client.player && style != 0 && client.options.getPerspective().isFirstPerson()) continue;
            aura(style, p, p.getLerpedPos(delta), MathHelper.lerp(delta, p.prevBodyYaw, p.bodyYaw), time);
        }
    }

    // ---------- aury ----------

    private static void aura(int style, PlayerEntity p, Vec3d o, float bodyYaw, double t) {
        double r = new double[]{0.75, 1.0, 1.4}[Visuals.opt("aura.size", 1, 3)];
        int main = argb("aura.color", 1, 220);
        int soft = argb("aura.color", 1, 90);
        double height = p.getHeight();
        switch (style) {
            case 0 -> { // magiczny krąg z sześcioramienną gwiazdą i runami
                Vec3d c = o.add(0, 0.05, 0);
                ring(c, r, 0.025, main);
                ring(c, r * 0.86, 0.012, main);
                ring(c, r * 0.42, 0.012, soft);
                polygon(c, r * 0.86, 3, t * 0.8, 0.018, main);
                polygon(c, r * 0.86, 3, t * 0.8 + Math.PI / 3, 0.018, main);
                for (int i = 0; i < 12; i++) {
                    double a = -t * 0.5 + i * TAU / 12;
                    polygon(c.add(Math.cos(a) * r * 1.12, 0, Math.sin(a) * r * 1.12), 0.07, 4, a, 0.01, soft);
                }
            }
            case 1 -> wings(o, bodyYaw, r, t, main, soft);
            case 2 -> { // aureola
                Vec3d c = o.add(0, height + 0.3 + Math.sin(t * 2) * 0.05, 0);
                ring(c, 0.34 * r, 0.04, main);
                ring(c, 0.34 * r, 0.09, soft);
                for (int i = 0; i < 8; i++) {
                    double a = t + i * TAU / 8;
                    line(around(c, a, 0.42 * r, 0), around(c, a, 0.55 * r, 0), 0.01, soft);
                }
            }
            case 3 -> { // podwójna helisa
                for (int strand = 0; strand < 2; strand++) {
                    Vec3d prev = null;
                    for (int i = 0; i <= 60; i++) {
                        double f = i / 60.0;
                        double a = t * 2 + f * TAU * 2 + strand * Math.PI;
                        Vec3d next = around(o, a, r * 0.7, f * (height + 0.3));
                        if (prev != null) line(prev, next, 0.012 + 0.02 * Math.sin(f * Math.PI), main);
                        if (strand == 0 && i % 6 == 0) {
                            line(next, around(o, a + Math.PI, r * 0.7, f * (height + 0.3)), 0.006, soft);
                        }
                        prev = next;
                    }
                }
            }
            case 4 -> { // atom: trzy pochylone orbity z kometami
                Vec3d c = o.add(0, height / 2, 0);
                for (int k = 0; k < 3; k++) {
                    double turn = k * TAU / 3 + t * 0.4;
                    Vec3d prev = null;
                    for (int i = 0; i <= 48; i++) {
                        Vec3d next = orbit(c, r, turn, i * TAU / 48);
                        if (prev != null) line(prev, next, 0.006, soft);
                        prev = next;
                    }
                    double head = t * 3 + k * 2;
                    for (int i = 0; i < 12; i++) {
                        line(orbit(c, r, turn, head - i * 0.09), orbit(c, r, turn, head - (i + 1) * 0.09),
                                0.045 * (1 - i / 12.0), main);
                    }
                }
            }
            default -> { // korona
                Vec3d c = o.add(0, height + 0.22, 0);
                int points = 16;
                ring(c, 0.34 * r, 0.02, main);
                for (int i = 0; i < points; i++) {
                    double a = t + i * TAU / points, b = t + (i + 1) * TAU / points;
                    double ya = i % 2 == 0 ? 0.05 : 0.25, yb = i % 2 == 0 ? 0.25 : 0.05;
                    line(around(c, a, 0.34 * r, ya), around(c, b, 0.34 * r, yb), 0.016, main);
                    if (i % 2 == 1) star(around(c, a, 0.34 * r, 0.3), 0.05, soft);
                }
            }
        }
    }

    private static void wings(Vec3d o, float bodyYaw, double r, double t, int main, int soft) {
        double yaw = Math.toRadians(bodyYaw);
        Vec3d forward = new Vec3d(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec3d right = new Vec3d(-Math.cos(yaw), 0, -Math.sin(yaw));
        Vec3d root = o.add(0, 1.25, 0).add(forward.multiply(-0.22));
        double flap = 0.35 + Math.sin(t * 2.5) * 0.25;
        for (int side = -1; side <= 1; side += 2) {
            Vec3d out = right.multiply(side * Math.cos(flap)).add(forward.multiply(-Math.sin(flap)));
            Vec3d bone = root;
            for (int i = 1; i <= 9; i++) {
                double f = i / 9.0;
                Vec3d next = root.add(out.multiply(f * r * 1.3)).add(0, Math.sin(f * 2.4) * r * 0.55, 0);
                line(bone, next, 0.035 * (1.2 - f), main);
                // pióro w dół od każdego odcinka skrzydła
                double length = r * (0.35 + 0.6 * f);
                Vec3d tip = next.add(out.multiply(length * 0.35)).add(0, -length, 0);
                Vec3d mid = next.add(tip).multiply(0.5);
                line(next, mid, 0.04, soft);
                line(mid, tip, 0.018, main);
                bone = next;
            }
        }
    }

    // ---------- ślady ----------

    private static void trails(long now) {
        int style = Visuals.opt("trail.style", 0, 6);
        long life = LIFE[Visuals.opt("trail.life", 1, 3)];
        Map<UUID, Stamp> previous = new HashMap<>();
        for (Stamp s : STAMPS) {
            double age = (now - s.born()) / (double) life; // 0 świeży, 1 znika
            if (age >= 1) continue;
            int color = argb("trail.color", 0, (int) (230 * (1 - age)));
            Stamp before = previous.put(s.owner(), s);
            // miejsce po lewej albo prawej stronie, jak kroki
            double sx = -Math.sin(s.yaw()) * 0.18 * s.side(), sz = Math.cos(s.yaw()) * 0.18 * s.side();
            Vec3d foot = s.pos().add(sx, 0.04, sz);
            switch (style) {
                case 0 -> { // wstęga łącząca kolejne punkty
                    if (before == null || before.pos().squaredDistanceTo(s.pos()) > 4) continue;
                    for (int k = 0; k < 3; k++) {
                        double y = 0.15 + k * 0.28;
                        line(before.pos().add(0, y, 0), s.pos().add(0, y, 0), (k == 1 ? 0.09 : 0.03) * (1 - age), color);
                    }
                }
                case 1 -> flatStar(foot, 0.22 * (1 - age * 0.4), s.yaw() + age * 3, color);
                case 2 -> heart(foot.add(0, age * 0.5, 0), 0.2, s.yaw(), color);
                case 3 -> butterfly(foot.add(0, 0.2 + age * 1.1, 0), s.yaw(), now / 90.0 + s.born() % 7, color);
                case 4 -> snowflake(foot, 0.22, s.born() % 6 + age, color);
                default -> { // fale jak na wodzie
                    ring(foot, 0.1 + age * 0.7, 0.018, color);
                    ring(foot, 0.04 + age * 0.4, 0.01, color);
                }
            }
        }
    }

    private static void flatStar(Vec3d c, double r, double turn, int color) {
        for (int i = 0; i < 5; i++) {
            line(around(c, turn + i * TAU * 2 / 5, r, 0), around(c, turn + (i + 1) * TAU * 2 / 5, r, 0), 0.018, color);
        }
    }

    private static void heart(Vec3d c, double r, double yaw, int color) {
        Vec3d prev = null;
        double cos = Math.cos(yaw), sin = Math.sin(yaw);
        for (int i = 0; i <= 24; i++) {
            double a = i * TAU / 24;
            double hx = Math.pow(Math.sin(a), 3) * r;
            double hy = (13 * Math.cos(a) - 5 * Math.cos(2 * a) - 2 * Math.cos(3 * a) - Math.cos(4 * a)) / 16 * r;
            Vec3d next = c.add(cos * hy - sin * hx, 0, sin * hy + cos * hx); // czubek w tył
            if (prev != null) line(prev, next, 0.022, color);
            prev = next;
        }
    }

    private static void butterfly(Vec3d c, double yaw, double phase, int color) {
        Vec3d forward = new Vec3d(Math.cos(yaw), 0, Math.sin(yaw));
        Vec3d right = new Vec3d(-Math.sin(yaw), 0, Math.cos(yaw));
        double lift = 0.3 + 0.7 * Math.sin(phase);
        for (int side = -1; side <= 1; side += 2) {
            Vec3d out = right.multiply(side * Math.cos(lift) * 0.17).add(0, Math.sin(lift) * 0.17, 0);
            Vec3d top = c.add(out).add(forward.multiply(0.13));
            Vec3d low = c.add(out.multiply(0.8)).add(forward.multiply(-0.11));
            line(c, top, 0.012, color);
            line(top, c.add(out.multiply(0.6)), 0.03, color);
            line(c.add(out.multiply(0.6)), low, 0.03, color);
            line(low, c, 0.012, color);
        }
        line(c.add(forward.multiply(0.08)), c.add(forward.multiply(-0.08)), 0.012, color);
    }

    private static void snowflake(Vec3d c, double r, double turn, int color) {
        for (int i = 0; i < 6; i++) {
            double a = turn + i * TAU / 6;
            Vec3d end = around(c, a, r, 0);
            Vec3d mid = around(c, a, r * 0.6, 0);
            line(c, end, 0.012, color);
            line(mid, around(mid, a + 0.8, r * 0.3, 0), 0.01, color);
            line(mid, around(mid, a - 0.8, r * 0.3, 0), 0.01, color);
        }
    }

    // ---------- rysowanie ----------

    private static int argb(String key, int def, int alpha) {
        return (alpha << 24) | Visuals.color(key, def);
    }

    private static Vec3d around(Vec3d c, double angle, double r, double y) {
        return c.add(Math.cos(angle) * r, y, Math.sin(angle) * r);
    }

    private static Vec3d orbit(Vec3d c, double r, double turn, double a) {
        double x = Math.cos(a) * r, y = Math.sin(a) * r * 0.6, z = Math.sin(a) * r * 0.8;
        return c.add(x * Math.cos(turn) - z * Math.sin(turn), y, x * Math.sin(turn) + z * Math.cos(turn));
    }

    private static void ring(Vec3d c, double r, double width, int color) {
        polygon(c, r, 40, 0, width, color);
    }

    private static void polygon(Vec3d c, double r, int sides, double turn, double width, int color) {
        for (int i = 0; i < sides; i++) {
            line(around(c, turn + i * TAU / sides, r, 0), around(c, turn + (i + 1) * TAU / sides, r, 0), width, color);
        }
    }

    private static void star(Vec3d c, double r, int color) {
        line(c.add(0, -r, 0), c.add(0, r, 0), r * 0.2, color);
        line(c.add(-r, 0, 0), c.add(r, 0, 0), r * 0.2, color);
        line(c.add(0, 0, -r), c.add(0, 0, r), r * 0.2, color);
    }

    /** Odcinek jako pasek obrócony przodem do kamery. */
    private static void line(Vec3d a, Vec3d b, double width, int color) {
        Vec3d side = b.subtract(a).crossProduct(camera.subtract(a));
        if (side.lengthSquared() < 1.0E-10) return;
        side = side.normalize().multiply(width);
        Vec3d p1 = a.add(side), p2 = a.subtract(side), p3 = b.subtract(side), p4 = b.add(side);
        quad(p1, p2, p3, p4, color);
        quad(p4, p3, p2, p1, color); // druga strona
    }

    private static void quad(Vec3d a, Vec3d b, Vec3d c, Vec3d d, int color) {
        vertex(a, color);
        vertex(b, color);
        vertex(c, color);
        vertex(d, color);
    }

    private static void vertex(Vec3d v, int color) {
        buffer.vertex(matrix, (float) (v.x - camera.x), (float) (v.y - camera.y), (float) (v.z - camera.z))
                .color(color);
    }
}
