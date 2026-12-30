package pl.zmianki;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.ShaderProgramKeys;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.function.Consumer;

/** Miękkie efekty: nie zapisują głębi, więc ich tło nigdy nie wycina graczy za nimi. */
final class Soft {
    private static final double TAU = Math.PI * 2;
    private static final Random R = new Random();

    private Soft() {}

    static Matrix4f matrix(WorldRenderContext context) {
        return context.matrixStack() == null ? new Matrix4f() : context.matrixStack().peek().getPositionMatrix();
    }

    /** Rysuje od razu, po graczach i przezroczystych blokach; bloki nadal zasłaniają. */
    static void draw(boolean additive, boolean cull, Consumer<BufferBuilder> body) {
        BufferBuilder out = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
        body.accept(out);
        BuiltBuffer built = out.endNullable();
        if (built == null) return;
        RenderSystem.enableBlend();
        if (additive) RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        else RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        if (cull) RenderSystem.enableCull();
        else RenderSystem.disableCull();
        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
        BufferRenderer.drawWithGlobalProgram(built);
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    static void init() {
        WorldRenderEvents.AFTER_TRANSLUCENT.register(Soft::render);
    }

    static void clear() {
        PUFFS.clear();
        LAST.clear();
        ORBITS.clear();
    }

    // ---------- kolejka i ślad z dymu ----------

    private record Orbit(Vec3d pos, double r, double height, int rgb) {}

    private static final List<Orbit> ORBITS = new ArrayList<>();

    static void orbits(Vec3d pos, double r, double height, int rgb) {
        ORBITS.add(new Orbit(pos, r, height, rgb));
    }

    private record Puff(Vec3d pos, long born, double seed) {}

    private static final Deque<Puff> PUFFS = new ArrayDeque<>();
    private static final Map<UUID, Vec3d> LAST = new HashMap<>();
    private static final Map<UUID, Integer> COUNT = new HashMap<>();

    static void smokeStep(PlayerEntity p) {
        Vec3d now = p.getPos();
        Vec3d last = LAST.get(p.getUuid());
        if (last == null || last.squaredDistanceTo(now) > 9) {
            LAST.put(p.getUuid(), now);
            return;
        }
        double distance = last.distanceTo(now);
        double gap = new double[]{0.26, 0.18, 0.12}[Visuals.opt("trail.amount", 1, 3)];
        int steps = (int) (distance / gap);
        if (steps == 0) return;
        for (int i = 1; i <= steps; i++) {
            int n = COUNT.merge(p.getUuid(), 1, Integer::sum);
            if (n % 10 >= 7) continue; // przerwy w smudze
            Vec3d at = last.lerp(now, i / (double) steps)
                    .add((R.nextDouble() - 0.5) * 0.12, 0.45 + Math.sin(n * 0.35) * 0.12, (R.nextDouble() - 0.5) * 0.12);
            PUFFS.add(new Puff(at, System.currentTimeMillis(), R.nextDouble() * TAU));
        }
        LAST.put(p.getUuid(), now);
        while (PUFFS.size() > 500) PUFFS.removeFirst();
    }

    // ---------- rysowanie ----------

    private static Matrix4f m;
    private static Vec3d camera, right, up;

    private static void render(WorldRenderContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null || client.player == null) return;
        m = matrix(context);
        camera = context.camera().getPos();
        Vector3f r = new Vector3f(1, 0, 0).rotate(context.camera().getRotation());
        Vector3f u = new Vector3f(0, 1, 0).rotate(context.camera().getRotation());
        right = new Vec3d(r.x, r.y, r.z);
        up = new Vec3d(u.x, u.y, u.z);
        float delta = context.tickCounter().getTickDelta(false);
        long now = System.currentTimeMillis();
        double time = now % 1_000_000 / 1000.0;

        long life = new long[]{800, 1400, 2400}[Visuals.opt("trail.life", 1, 3)];
        PUFFS.removeIf(p -> now - p.born() > life);

        // zwykłe mieszanie: dym, anielskie skrzydła, pióra, ptaki
        draw(false, false, out -> {
            if (Visuals.on("trail")) smoke(out, now, life);
            for (SkinGhost g : SkinGhost.all()) {
                if (g.angel) angel(out, g.getLerpedPos(delta).subtract(camera), g.bodyYaw, g.age(delta) / 20.0);
            }
            if (Visuals.on("birds")) {
                for (PlayerEntity p : client.world.getPlayers()) {
                    boolean me = p == client.player;
                    if (!Effects.visible(p) || !Effects.allowed("birds", me)) continue;
                    int count = new int[]{3, 5, 8}[Visuals.opt("birds.amount", 1, 3)];
                    flock(out, p.getLerpedPos(delta).subtract(camera).add(0, p.getHeight() + 0.55, 0),
                            count, 1.1, time, Visuals.color("birds.color", 6), 1);
                }
            }
        });

        // dodawanie światła: orbity i poświaty
        draw(true, false, out -> {
            for (Orbit o : ORBITS) ghosts(out, o, time);
            for (SkinGhost g : SkinGhost.all()) {
                if (g.angel) light(out, g.getLerpedPos(delta).subtract(camera), g.getHeight(), g.age(delta) / 20.0);
            }
        });
        ORBITS.clear();
    }

    /** Okrągła kula: pełna w środku, na brzegu całkiem przezroczysta. */
    private static void orb(VertexConsumer out, Vec3d c, double r, int rgb, int alpha) {
        if (alpha <= 0) return;
        int parts = 18;
        for (int i = 0; i < parts; i++) {
            double a = i * TAU / parts, b = (i + 1) * TAU / parts;
            Glow.vertex(out, m, c, alpha << 24 | rgb);
            Glow.vertex(out, m, c, alpha << 24 | rgb);
            Glow.vertex(out, m, c.add(right.multiply(Math.cos(a) * r)).add(up.multiply(Math.sin(a) * r)), rgb);
            Glow.vertex(out, m, c.add(right.multiply(Math.cos(b) * r)).add(up.multiply(Math.sin(b) * r)), rgb);
        }
    }

    private static void quad(VertexConsumer out, Vec3d a, Vec3d b, Vec3d c, Vec3d d, int ca, int cb) {
        Glow.vertex(out, m, a, ca);
        Glow.vertex(out, m, b, cb);
        Glow.vertex(out, m, c, cb);
        Glow.vertex(out, m, d, ca);
    }

    /** Trzy duszki: okrągła głowa i długi, falujący ogon z wielu miękkich kul. */
    private static void ghosts(VertexConsumer out, Orbit o, double time) {
        Vec3d base = o.pos().subtract(camera);
        for (int k = 0; k < 3; k++) {
            for (int i = 39; i >= 0; i--) {
                double f = 1 - i / 40.0;
                double t = time - i * 0.014;
                double a = t * 3.4 + k * TAU / 3;
                double wave = Math.sin(t * 9 + k * 2) * 0.05 * (1 - f);
                Vec3d p = base.add(Math.cos(a) * (o.r() + wave),
                        o.height() * (0.5 + 0.4 * Math.sin(t * 2.1 + k * 2.1)) + wave,
                        Math.sin(a) * (o.r() + wave));
                orb(out, p, 0.035 + 0.1 * f, o.rgb(), (int) (75 * f * f));
                if (i == 0) {
                    orb(out, p, 0.27, o.rgb(), 90);
                    orb(out, p, 0.13, o.rgb(), 230);
                    orb(out, p, 0.06, 0xFFFFFF, 255);
                }
            }
        }
    }

    private static void smoke(VertexConsumer out, long now, long life) {
        int rgb = Visuals.color("trail.color", 0);
        for (Puff p : PUFFS) {
            double age = Math.min(1, (now - p.born()) / (double) life);
            Vec3d c = p.pos().subtract(camera).add(Math.sin(p.seed() + age * 3) * 0.1 * age, age * 0.35,
                    Math.cos(p.seed() + age * 3) * 0.1 * age);
            double fade = Math.min(1, age * 6) * (1 - age);
            orb(out, c, 0.12 + age * 0.24, rgb, (int) (80 * fade));
        }
    }

    /** Miękko zakończone pióro od nasady w kierunku dir; side wyznacza szerokość. */
    private static void feather(VertexConsumer out, Vec3d root, Vec3d dir, Vec3d side, double length, double width,
                                int alpha, double bend) {
        if (alpha <= 0) return;
        Vec3d lastMid = root;
        double lastWidth = width * 0.35;
        for (int i = 1; i <= 8; i++) {
            double f = i / 8.0;
            double w = width * Math.sqrt(Math.max(0, 1 - Math.pow(f * 1.7 - 0.7, 2))); // zaokrąglony koniec
            Vec3d mid = root.add(dir.multiply(length * f)).add(side.multiply(bend * f * f));
            int base = alpha << 24 | 0xFFFFFF;
            int edge = (int) (alpha * 0.75) << 24 | 0xF1EFFF;
            quad(out, lastMid, lastMid.add(side.multiply(lastWidth)), mid.add(side.multiply(w)), mid, base, edge);
            quad(out, lastMid, lastMid.add(side.multiply(-lastWidth)), mid.add(side.multiply(-w)), mid, base, edge);
            lastMid = mid;
            lastWidth = w;
        }
    }

    private static double ease(double x) {
        double t = 1 - Math.max(0, Math.min(1, x));
        return 1 - t * t * t;
    }

    private static double fade(double age) {
        return Math.max(0, Math.min(1, Math.min(age * 4, (4.5 - age) / 0.9)));
    }

    /** Skrzydła, które się rozkładają i machają, spadające pióra i ptaki. */
    private static void angel(VertexConsumer out, Vec3d feet, float bodyYaw, double age) {
        double fade = fade(age);
        double open = ease(age / 0.9);
        double yaw = Math.toRadians(bodyYaw);
        Vec3d forward = new Vec3d(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec3d side = new Vec3d(-Math.cos(yaw), 0, -Math.sin(yaw));
        Vec3d back = feet.add(0, 1.3, 0).add(forward.multiply(-0.2));
        double flap = Math.sin(age * 5.2) * open;

        for (int s = -1; s <= 1; s += 2) {
            double sweep = 0.3 + 0.3 * flap;
            Vec3d outward = side.multiply(s * Math.cos(sweep)).add(forward.multiply(-Math.sin(sweep)));
            // trzy warstwy: lotki, pióra średnie, pokrywy
            double[][] layers = {{1.25, 0.11, 175}, {0.8, 0.1, 215}, {0.46, 0.09, 245}};
            for (int l = 0; l < layers.length; l++) {
                for (int i = 0; i < 11; i++) {
                    double f = i / 10.0;
                    double u = f * 1.3 * (0.35 + 0.65 * open);
                    double v = Math.sin(f * 2.4) * (0.5 + 0.2 * flap) * open + f * f * flap * 0.3;
                    double angle = -1.5 + f * 1.2 * open + flap * 0.18 * f;
                    Vec3d root = back.add(outward.multiply(u + 0.06)).add(0, v, 0)
                            .add(forward.multiply(-0.012 * l));
                    Vec3d dir = outward.multiply(Math.cos(angle)).add(0, Math.sin(angle), 0);
                    Vec3d across = outward.multiply(-Math.sin(angle)).add(0, Math.cos(angle), 0);
                    feather(out, root, dir, across, layers[l][0] * (0.45 + 0.55 * f), layers[l][1],
                            (int) (layers[l][2] * fade), 0.07);
                }
            }
        }

        // pióra zostające w powietrzu
        for (int i = 0; i < 16; i++) {
            double born = 0.4 + i * 0.2;
            double a = age - born;
            if (a < 0 || a > 1.6) continue;
            double turn = i * 2.4 + a * 3;
            Vec3d p = feet.add(Math.cos(i * 2.4) * (0.5 + i % 3 * 0.3) + Math.sin(a * 4) * 0.15,
                    1.2 - rise(age) + rise(born) - a * 0.6, Math.sin(i * 2.4) * (0.5 + i % 3 * 0.3));
            Vec3d dir = new Vec3d(Math.cos(turn) * 0.9, 0.35, Math.sin(turn) * 0.9).normalize();
            Vec3d across = dir.crossProduct(new Vec3d(0, 1, 0)).normalize();
            feather(out, p, dir, across, 0.25, 0.05, (int) (200 * (1 - a / 1.6) * fade), 0.05);
        }

        flock(out, feet.add(0, 0.9, 0), 6, 1.7 + age * 0.15, age, 0xFFFFFF, fade);
    }

    /** Przybliżona droga anioła w górę; ta sama krzywa co w SkinGhost. */
    private static double rise(double seconds) {
        double ticks = seconds * 20, y = 0;
        for (int i = 1; i <= ticks; i++) y += SkinGhost.speed(i);
        return y;
    }

    private static void light(VertexConsumer out, Vec3d feet, double height, double age) {
        double fade = fade(age);
        Vec3d chest = feet.add(0, 1.2, 0);
        orb(out, chest, 1.5, 0xFFF1C8, (int) (55 * fade));
        orb(out, chest, 0.7, 0xFFFFFF, (int) (45 * fade));
        // smuga światła pod aniołem
        Glow.line(out, m, feet, feet.add(0, -3.5 * ease(age / 1.5), 0), 0.3, 0.02, 0xFFE9B0, (int) (110 * fade));
        // aureola
        Vec3d c = feet.add(0, height + 0.38, 0);
        for (int i = 0; i < 40; i++) {
            double a = i * TAU / 40, b = (i + 1) * TAU / 40;
            Glow.line(out, m, c.add(Math.cos(a) * 0.34, 0, Math.sin(a) * 0.34),
                    c.add(Math.cos(b) * 0.34, 0, Math.sin(b) * 0.34), 0.04, 0.04, 0xFFD860, (int) (255 * fade));
        }
        // iskry
        for (int i = 0; i < 18; i++) {
            double p = (age * 0.7 + i / 18.0) % 1;
            Vec3d at = feet.add(Math.cos(i * 2.4 + age) * 0.9, 2.2 - p * 3, Math.sin(i * 2.4 + age) * 0.9);
            orb(out, at, 0.05, 0xFFF1C8, (int) (220 * (1 - p) * fade));
        }
    }

    private static void flock(VertexConsumer out, Vec3d center, int count, double radius, double time, int rgb,
                              double fade) {
        for (int i = 0; i < count; i++) {
            double a = time * (1.3 + i % 3 * 0.15) + i * TAU / count;
            double r = radius + Math.sin(time * 0.9 + i * 1.7) * 0.25;
            Vec3d p = center.add(Math.cos(a) * r, Math.sin(time * 1.6 + i * 2.1) * 0.35, Math.sin(a) * r);
            bird(out, p, new Vec3d(-Math.sin(a), 0, Math.cos(a)), Math.sin(time * 11 + i * 1.3), rgb,
                    (int) (235 * fade));
        }
    }

    /** Mały gołąb: tułów, ogon i dwa machające skrzydła. */
    private static void bird(VertexConsumer out, Vec3d p, Vec3d ahead, double flap, int rgb, int alpha) {
        if (alpha <= 0) return;
        Vec3d side = new Vec3d(-ahead.z, 0, ahead.x);
        int solid = alpha << 24 | rgb, soft = (alpha / 2) << 24 | rgb;
        Vec3d head = p.add(ahead.multiply(0.12)), tail = p.add(ahead.multiply(-0.09));
        quad(out, head, p.add(side.multiply(0.028)), tail, p.add(side.multiply(-0.028)), solid, solid);
        quad(out, head, p.add(0, 0.03, 0), tail, p.add(0, -0.03, 0), solid, solid);
        quad(out, tail, tail.add(ahead.multiply(-0.09)).add(side.multiply(0.05)),
                tail.add(ahead.multiply(-0.07)), tail.add(ahead.multiply(-0.09)).add(side.multiply(-0.05)), solid, soft);
        for (int s = -1; s <= 1; s += 2) {
            Vec3d elbow = p.add(side.multiply(s * 0.13)).add(0, flap * 0.08, 0);
            Vec3d tip = p.add(side.multiply(s * 0.27)).add(0, flap * 0.17, 0).add(ahead.multiply(-0.09));
            quad(out, p.add(ahead.multiply(0.06)), elbow.add(ahead.multiply(0.04)),
                    elbow.add(ahead.multiply(-0.06)), p.add(ahead.multiply(-0.04)), solid, solid);
            quad(out, elbow.add(ahead.multiply(0.04)), tip, tip, elbow.add(ahead.multiply(-0.06)), solid, soft);
        }
    }
}
