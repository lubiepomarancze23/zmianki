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
        RIBBON.clear();
        FINISHERS.clear();
        LAST.clear();
    }

    /** Co tick: zostawia ślad, gdy gracz przeszedł wystarczająco daleko. */
    static void step(PlayerEntity p) {
        Vec3d pos = p.getPos();
        Stamp last = LAST.get(p.getUuid());
        int style = Visuals.opt("trail.pattern", 0, 5) + 1;
        double gap = new double[]{1.3, 0.8, 0.5}[Visuals.opt("trail.amount", 1, 3)];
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

        finishers(now);
        ribbons(client, delta, now);

        angelic = true;
        for (SkinGhost g : SkinGhost.all()) {
            if (!g.angel) continue;
            Vec3d at = g.getLerpedPos(delta);
            wings(at, g.bodyYaw, 1.3, now % 1_000_000 / 250.0, 0xE6FFFFFF, 0x70FFF0C0);
            ring(at.add(0, g.getHeight() + 0.35, 0), 0.34, 0.04, 0xE6FFD860);
        }
        angelic = false;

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

    // ---------- wstęga (Trails) ----------

    private record Point(UUID owner, Vec3d pos, long born) {}

    private static final Deque<Point> RIBBON = new ArrayDeque<>();
    private static boolean angelic;

    static void ribbonStep(PlayerEntity p) {
        RIBBON.add(new Point(p.getUuid(), p.getPos(), System.currentTimeMillis()));
        while (RIBBON.size() > 1500) RIBBON.removeFirst();
    }

    private static void ribbons(MinecraftClient client, float delta, long now) {
        long life = new long[]{500, 1000, 2000}[Visuals.opt("ribbon.life", 1, 3)];
        RIBBON.removeIf(p -> now - p.born() > life);
        if (!Visuals.on("ribbon")) return;
        int rgb = Visuals.color("ribbon.color", 1);
        int strength = new int[]{60, 110, 180}[Visuals.opt("ribbon.alpha", 1, 3)];
        double half = new double[]{0.1, 0.22, 0.38}[Visuals.opt("ribbon.width", 1, 3)];
        Map<UUID, Point> previous = new HashMap<>();
        for (Point p : RIBBON) {
            Point before = previous.put(p.owner(), p);
            if (before == null || before.pos().squaredDistanceTo(p.pos()) > 4) continue;
            int from = (int) (strength * Math.max(0, 1 - (now - before.born()) / (double) life)) << 24 | rgb;
            int to = (int) (strength * Math.max(0, 1 - (now - p.born()) / (double) life)) << 24 | rgb;
            // 0.95 nad stopami to wysokość brzucha
            Vec3d a = before.pos().add(0, 0.95, 0), b = p.pos().add(0, 0.95, 0);
            fill(a.add(0, -half, 0), b.add(0, -half, 0), b.add(0, half, 0), a.add(0, half, 0), from, to, to, from);
        }
    }

    // ---------- aury ----------

    private static void aura(int style, PlayerEntity p, Vec3d o, float bodyYaw, double t) {
        double r = Visuals.scale("aura");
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
        int style = (angelic ? 0 : Visuals.opt("aura.wing", 0, 5));
        double flap = 0.35 + Math.sin(t * (style == 2 ? 5 : 2.5)) * 0.25;
        int rgb = main & 0xFFFFFF;
        for (int side = -1; side <= 1; side += 2) {
            Vec3d out = right.multiply(side * Math.cos(flap)).add(forward.multiply(-Math.sin(flap)));
            Wing w = new Wing(root.add(out.multiply(0.08)), out, r);
            switch (style) {
                case 1 -> demon(w, rgb, main);
                case 2 -> moth(w, rgb, main);
                case 3 -> crystal(w, rgb, main, t);
                case 4 -> fire(w, rgb, t);
                default -> angel(w, rgb, t);
            }
        }
    }

    /** Płaszczyzna skrzydła: u od pleców na zewnątrz, v w górę. */
    private record Wing(Vec3d root, Vec3d out, double r) {
        Vec3d at(double u, double v) {
            return root.add(out.multiply(u * r)).add(0, v * r, 0);
        }
    }

    /** Trzy warstwy piór: długie lotki, średnie i krótkie pokrywy. */
    private static void angel(Wing w, int rgb, double t) {
        double[][] layers = {{1.05, 70}, {0.68, 100}, {0.36, 150}};
        for (double[] layer : layers) {
            for (int i = 0; i < 13; i++) {
                double f = i / 12.0;
                double u = f * 1.25, v = Math.sin(f * 2.3) * 0.55;
                double length = layer[0] * (0.4 + 0.6 * f) + Math.sin(t * 2.5 - i * 0.4) * 0.02;
                double angle = -1.55 + f * 1.15;
                feather(w, u, v, angle, length, 0.085, (int) layer[1] << 24 | rgb, rgb);
            }
        }
        for (int i = 0; i < 12; i++) {
            double f = i / 12.0, g = (i + 1) / 12.0;
            line(w.at(f * 1.25, Math.sin(f * 2.3) * 0.55), w.at(g * 1.25, Math.sin(g * 2.3) * 0.55),
                    0.03 * (1.1 - f), 0xE0000000 | rgb);
        }
    }

    private static void feather(Wing w, double u, double v, double angle, double length, double width,
                                int base, int tip) {
        double dx = Math.cos(angle), dy = Math.sin(angle);
        Vec3d a = w.at(u, v);
        Vec3d left = w.at(u + dx * length * 0.6 - dy * width, v + dy * length * 0.6 + dx * width);
        Vec3d end = w.at(u + dx * length, v + dy * length);
        Vec3d right = w.at(u + dx * length * 0.6 + dy * width, v + dy * length * 0.6 - dx * width);
        fill(a, left, end, right, base, base, 0x20000000 | tip, base);
        line(a, end, 0.006, 0xC0000000 | rgbOf(base));
    }

    private static int rgbOf(int argb) {
        return argb & 0xFFFFFF;
    }

    /** Kości i błona z wcięciami między palcami. */
    private static void demon(Wing w, int rgb, int main) {
        double[] wrist = {0.6, 0.65};
        double[][] tips = {{1.55, 0.6}, {1.35, -0.05}, {0.95, -0.45}, {0.45, -0.6}, {0.05, -0.25}};
        for (int i = 0; i < tips.length - 1; i++) {
            double[] a = tips[i], b = tips[i + 1];
            double[] mid = {(a[0] + b[0]) / 2 * 0.82 + wrist[0] * 0.18, (a[1] + b[1]) / 2 * 0.82 + wrist[1] * 0.18};
            Vec3d hub = w.at(wrist[0], wrist[1]), notch = w.at(mid[0], mid[1]);
            fill(hub, w.at(a[0], a[1]), notch, w.at(b[0], b[1]),
                    0x90000000 | rgb, 0x50000000 | rgb, 0x38000000 | rgb, 0x50000000 | rgb);
            line(w.at(a[0], a[1]), notch, 0.009, 0xC0000000 | rgb);
            line(notch, w.at(b[0], b[1]), 0.009, 0xC0000000 | rgb);
        }
        fill(w.at(0, 0), w.at(wrist[0], wrist[1]), w.at(0.05, -0.25), w.at(0, -0.1),
                0x70000000 | rgb, 0x90000000 | rgb, 0x40000000 | rgb, 0x40000000 | rgb);
        line(w.at(0, 0), w.at(wrist[0], wrist[1]), 0.045, main);
        for (int i = 0; i < 4; i++) line(w.at(wrist[0], wrist[1]), w.at(tips[i][0], tips[i][1]), 0.022, main);
        line(w.at(wrist[0], wrist[1]), w.at(0.72, 0.95), 0.02, main); // pazur
    }

    /** Skrzydła motyla: górny i dolny płat z żyłkami i oczkami. */
    private static void moth(Wing w, int rgb, int main) {
        double[][][] lobes = {
                {{0.25, 0.65}, {0.8, 1.0}, {1.3, 0.9}, {1.25, 0.45}, {0.9, 0.12}, {0.45, 0.02}},
                {{0.6, -0.1}, {0.95, -0.35}, {0.85, -0.75}, {0.55, -0.85}, {0.3, -0.6}, {0.12, -0.25}}};
        for (double[][] lobe : lobes) {
            Vec3d last = w.at(0, 0);
            for (double[] p : lobe) {
                Vec3d next = w.at(p[0], p[1]);
                fill(w.at(0, 0), last, next, w.at(0, 0),
                        0xB0000000 | rgb, 0x40000000 | rgb, 0x40000000 | rgb, 0xB0000000 | rgb);
                line(last, next, 0.018, main);
                line(w.at(0, 0), w.at(p[0] * 0.75, p[1] * 0.75), 0.005, main);
                last = next;
            }
            line(last, w.at(0, 0), 0.018, main);
        }
        star(w.at(0.95, 0.65), 0.09 * w.r(), 0xE0FFFFFF);
        star(w.at(0.6, -0.5), 0.06 * w.r(), 0xE0FFFFFF);
    }

    /** Unoszące się kryształy ułożone w wachlarz. */
    private static void crystal(Wing w, int rgb, int main, double t) {
        for (int i = 0; i < 7; i++) {
            double angle = 1.0 - i * 0.33;
            double float_ = Math.sin(t * 2 + i) * 0.04;
            double u = Math.cos(angle) * 0.45 + 0.05, v = Math.sin(angle) * 0.45 + float_;
            double length = 0.95 - i * 0.08;
            feather(w, u, v, angle, length, 0.1, 0xA0000000 | rgb, 0xFFFFFF);
            Vec3d end = w.at(u + Math.cos(angle) * length, v + Math.sin(angle) * length);
            star(end, 0.035 * w.r(), main);
        }
    }

    /** Płomienie, które falują. */
    private static void fire(Wing w, int rgb, double t) {
        for (int i = 0; i < 9; i++) {
            double f = i / 8.0;
            Vec3d last = w.at(f * 0.3, 0);
            for (int k = 1; k <= 10; k++) {
                double p = k / 10.0;
                double u = f * 0.3 + p * (0.6 + f * 0.8);
                double v = Math.sin(p * 2.6) * (0.75 - f * 1.3) + p * p * 0.25
                        + Math.sin(t * 7 - k * 0.8 + i) * 0.06 * p;
                Vec3d next = w.at(u, v);
                line(last, next, 0.07 * (1 - p) + 0.004, (int) (170 * (1 - p * 0.6)) << 24 | rgb);
                if (k < 8) line(last, next, 0.014 * (1 - p), 0xD0FFF0C0);
                last = next;
            }
        }
    }

    // ---------- efekty po zabiciu ----------

    private record Finisher(int kind, Vec3d pos, int rgb, long born) {}

    private static final java.util.List<Finisher> FINISHERS = new java.util.ArrayList<>();

    /** 0 plusk, 1 wir, 2 nova, 3 słup światła, 4 spirala serc. */
    static void finisher(int kind, Vec3d pos, int rgb) {
        FINISHERS.add(new Finisher(kind, pos, rgb, System.currentTimeMillis()));
    }

    private static void finishers(long now) {
        FINISHERS.removeIf(f -> now - f.born() > 2000);
        for (Finisher f : FINISHERS) {
            double t = (now - f.born()) / 2000.0, fade = 1 - t;
            int color = (int) (230 * fade) << 24 | f.rgb();
            Vec3d o = f.pos().add(0, 0.05, 0);
            switch (f.kind()) {
                case 0 -> { // fale i słupy wody
                    for (int i = 0; i < 4; i++) {
                        double p = t * 2 - i * 0.2;
                        if (p > 0 && p < 1) ring(o, p * 3, 0.07 * (1 - p), (int) (230 * (1 - p)) << 24 | f.rgb());
                    }
                    double rise = Math.sin(Math.min(1, t * 1.8) * Math.PI);
                    for (int i = 0; i < 14; i++) {
                        double a = i * TAU / 14;
                        line(around(o, a, 0.3, 0), around(o, a, 0.5 + t, rise * (1 + i % 3 * 0.4)),
                                0.07 * fade, color);
                    }
                }
                case 1 -> { // wir
                    for (int s = 0; s < 4; s++) {
                        Vec3d last = null;
                        for (int i = 0; i <= 30; i++) {
                            double p = i / 30.0;
                            Vec3d next = around(o, s * TAU / 4 + p * 7 + t * 12, 0.2 + p * 1.2 * fade,
                                    p * 3 * Math.min(1, t * 3));
                            if (last != null) line(last, next, 0.04 * fade, color);
                            last = next;
                        }
                    }
                }
                case 2 -> { // nova: promienie i pierścienie
                    double size = 3.5 * (1 - fade * fade);
                    Vec3d c = o.add(0, 1, 0);
                    for (int i = 0; i < 32; i++) {
                        double y = 1 - 2 * (i + 0.5) / 32, w = Math.sqrt(1 - y * y), a = i * 2.4;
                        Vec3d d = new Vec3d(Math.cos(a) * w, y, Math.sin(a) * w);
                        line(c.add(d.multiply(size * 0.55)), c.add(d.multiply(size)), 0.04 * fade, color);
                    }
                    ring(c, size, 0.05 * fade, color);
                }
                case 3 -> { // słup światła
                    line(o, o.add(0, 12, 0), 0.6 * fade, (int) (90 * fade) << 24 | f.rgb());
                    line(o, o.add(0, 12, 0), 0.22 * fade, color);
                    line(o, o.add(0, 12, 0), 0.06 * fade, (int) (230 * fade) << 24 | 0xFFFFFF);
                    for (int i = 0; i < 3; i++) ring(o.add(0, (t * 3 + i * 0.8) % 3, 0), 0.9, 0.04, color);
                }
                default -> { // spirala serc
                    for (int i = 0; i < 16; i++) {
                        Vec3d c = around(o, i * 0.8 + t * 5, 0.5 + t * 0.6, i * 0.14 + t * 2);
                        heart(c, 0.16 * fade + 0.04, i * 0.8, color);
                    }
                }
            }
        }
    }

    /** Wypełniony czworokąt widoczny z obu stron. */
    private static void fill(Vec3d a, Vec3d b, Vec3d c, Vec3d d, int ca, int cb, int cc, int cd) {
        vertex(a, ca);
        vertex(b, cb);
        vertex(c, cc);
        vertex(d, cd);
        vertex(d, cd);
        vertex(c, cc);
        vertex(b, cb);
        vertex(a, ca);
    }

    // ---------- ślady ----------

    private static void trails(long now) {
        int style = Visuals.opt("trail.pattern", 0, 5) + 1;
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
