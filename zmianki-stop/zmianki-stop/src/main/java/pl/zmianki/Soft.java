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
            for (Orbit o : ORBITS) ghostWings(out, o, time);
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
                if (!g.angel) continue;
                Vec3d feet = g.getLerpedPos(delta).subtract(camera);
                double age = g.age(delta) / 20.0;
                light(out, feet, g.getHeight(), age);
                glory(out, feet, g.bodyYaw, age);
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

    private static Vec3d ghostAt(Orbit o, int k, double t) {
        double a = t * 2.8 + k * TAU / 3;
        double r = o.r() * 1.15 + Math.sin(t * 9 + k * 2) * 0.04;
        return o.pos().subtract(camera).add(Math.cos(a) * r,
                o.height() * (0.52 + 0.38 * Math.sin(t * 2.1 + k * 2.1)), Math.sin(a) * r);
    }

    /** Trzy duże duszki: świecąca głowa, gruby ogon i cienkie, rwane smugi. */
    private static void ghosts(VertexConsumer out, Orbit o, double time) {
        for (int k = 0; k < 3; k++) {
            // smugi ciągnące się daleko za duszkiem
            for (int strand = -1; strand <= 1; strand += 2) {
                for (int i = 0; i < 34; i++) {
                    if ((i + k * 3) % 9 >= 7) continue;
                    double t = time - 0.1 - i * 0.022, f = 1 - i / 34.0;
                    Vec3d a = ghostAt(o, k, t).add(0, strand * (0.07 + Math.sin(t * 7) * 0.08), 0);
                    Vec3d b = ghostAt(o, k, t - 0.022).add(0, strand * (0.07 + Math.sin((t - 0.022) * 7) * 0.08), 0);
                    Glow.line(out, m, a, b, 0.035 * f, 0.03 * f, o.rgb(), (int) (150 * f));
                }
            }
            for (int i = 47; i >= 0; i--) {
                double f = 1 - i / 48.0;
                orb(out, ghostAt(o, k, time - i * 0.012), 0.05 + 0.17 * f, o.rgb(), (int) (70 * f * f));
            }
            Vec3d head = ghostAt(o, k, time);
            orb(out, head, 0.5, o.rgb(), 85);
            orb(out, head, 0.24, o.rgb(), 230);
            orb(out, head, 0.12, 0xFFFFFF, 255);
        }
    }

    /** Małe anielskie skrzydełka przy każdym duszku. */
    private static void ghostWings(VertexConsumer out, Orbit o, double time) {
        for (int k = 0; k < 3; k++) {
            Vec3d head = ghostAt(o, k, time);
            Vec3d ahead = head.subtract(ghostAt(o, k, time - 0.02)).normalize();
            Vec3d side = ahead.crossProduct(new Vec3d(0, 1, 0)).normalize();
            double flap = Math.sin(time * 12 + k * 2);
            for (int s = -1; s <= 1; s += 2) {
                for (int i = 0; i < 5; i++) {
                    Vec3d dir = side.multiply(s).add(0, 0.75 - i * 0.28 + flap * 0.45, 0)
                            .add(ahead.multiply(-0.45)).normalize();
                    Vec3d across = dir.crossProduct(ahead).normalize();
                    feather(out, head.add(side.multiply(s * 0.09)), dir, across, 0.45 - i * 0.055, 0.05, 210, 0.03);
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

    /** Dwie pary wielkich skrzydeł, smugi, spadające pióra i stado ptaków. */
    private static void angel(VertexConsumer out, Vec3d feet, float bodyYaw, double age) {
        double fade = fade(age);
        double open = ease(age / 0.8);
        double yaw = Math.toRadians(bodyYaw);
        Vec3d forward = new Vec3d(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec3d side = new Vec3d(-Math.cos(yaw), 0, -Math.sin(yaw));
        Vec3d back = feet.add(0, 1.35, 0).add(forward.multiply(-0.22));
        double flap = Math.sin(age * 5) * open;

        for (int s = -1; s <= 1; s += 2) {
            double sweep = 0.28 + 0.32 * flap;
            Vec3d outward = side.multiply(s * Math.cos(sweep)).add(forward.multiply(-Math.sin(sweep)));
            wing(out, back, outward, forward, open, flap, 1.7, fade);
            // druga, mniejsza para niżej
            wing(out, back.add(0, -0.4, 0), outward, forward, open, -flap * 0.6 - 0.9, 0.85, fade * 0.9);
        }

        // smugi dymu za końcami skrzydeł i stopami
        for (int i = 1; i <= 34; i++) {
            double past = age - i * 0.035;
            if (past < 0) break;
            if (i % 8 >= 6) continue;
            double drop = rise(age) - rise(past) + i * 0.035;
            double f = 1 - i / 35.0;
            for (int s = -1; s <= 1; s++) {
                double wave = Math.sin(past * 8 + s * 2) * 0.12 * (1 - f);
                Vec3d at = s == 0 ? feet.add(wave, 0.2 - drop, wave)
                        : back.add(side.multiply(s * (2.1 + wave))).add(0, 0.5 + Math.sin(past * 5) * 0.6 - drop, 0);
                orb(out, at, 0.1 + (1 - f) * 0.28, 0xFFFFFF, (int) (95 * f * fade));
            }
        }

        // pióra zostające w powietrzu
        for (int i = 0; i < 36; i++) {
            double born = 0.3 + i * 0.1;
            double a = age - born;
            if (a < 0 || a > 1.8) continue;
            double turn = i * 2.4 + a * 3;
            double spread = 0.6 + i % 4 * 0.45;
            Vec3d p = feet.add(Math.cos(i * 2.4) * spread + Math.sin(a * 4) * 0.2,
                    1.3 - rise(age) + rise(born) - a * 0.6, Math.sin(i * 2.4) * spread);
            Vec3d dir = new Vec3d(Math.cos(turn) * 0.9, 0.35, Math.sin(turn) * 0.9).normalize();
            Vec3d across = dir.crossProduct(new Vec3d(0, 1, 0)).normalize();
            feather(out, p, dir, across, 0.34, 0.07, (int) (220 * (1 - a / 1.8) * fade), 0.07);
        }

        flock(out, feet.add(0, 1, 0), 10, 2.4 + age * 0.25, age, 0xFFFFFF, fade);
    }

    private static void wing(VertexConsumer out, Vec3d back, Vec3d outward, Vec3d forward, double open,
                             double flap, double size, double fade) {
        // cztery warstwy: od długich lotek po puszyste pokrywy
        double[][] layers = {{1.25, 0.11, 170}, {0.9, 0.11, 205}, {0.6, 0.1, 230}, {0.34, 0.09, 250}};
        for (int l = 0; l < layers.length; l++) {
            for (int i = 0; i < 14; i++) {
                double f = i / 13.0;
                double angle = -1.5 + f * 1.25 * open + flap * 0.2 * f;
                Vec3d root = wingBone(back, outward, open, flap, size, f).add(forward.multiply(-0.014 * l));
                Vec3d dir = outward.multiply(Math.cos(angle)).add(0, Math.sin(angle), 0);
                Vec3d across = outward.multiply(-Math.sin(angle)).add(0, Math.cos(angle), 0);
                feather(out, root, dir, across, layers[l][0] * (0.45 + 0.55 * f) * size, layers[l][1] * size,
                        (int) (layers[l][2] * fade), 0.08 * size);
            }
        }
    }

    /** Punkt na górnej krawędzi skrzydła, f od 0 (plecy) do 1 (koniec). */
    private static Vec3d wingBone(Vec3d back, Vec3d outward, double open, double flap, double size, double f) {
        double u = f * 1.3 * (0.35 + 0.65 * open) + 0.05;
        double v = Math.sin(f * 2.4) * (0.55 + 0.2 * flap) * open + f * f * flap * 0.35;
        return back.add(outward.multiply(u * size)).add(0, v * size, 0);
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

    private static void glory(VertexConsumer out, Vec3d feet, float bodyYaw, double age) {
        double fade = fade(age), open = ease(age / 0.8), flap = Math.sin(age * 5) * open;
        double yaw = Math.toRadians(bodyYaw);
        Vec3d forward = new Vec3d(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec3d side = new Vec3d(-Math.cos(yaw), 0, -Math.sin(yaw));
        Vec3d back = feet.add(0, 1.35, 0).add(forward.multiply(-0.22));
        for (int s = -1; s <= 1; s += 2) {
            double sweep = 0.28 + 0.32 * flap;
            Vec3d outward = side.multiply(s * Math.cos(sweep)).add(forward.multiply(-Math.sin(sweep)));
            for (int i = 0; i < 14; i++) {
                Glow.line(out, m, wingBone(back, outward, open, flap, 1.7, i / 14.0),
                        wingBone(back, outward, open, flap, 1.7, (i + 1) / 14.0), 0.09, 0.08,
                        0xFFE9B0, (int) (200 * fade));
            }
        }
        // promień z nieba
        Glow.line(out, m, feet.add(0, 2, 0), feet.add(0, 16, 0), 0.8, 0.3, 0xFFF1C8, (int) (90 * fade));
        // fale na ziemi w chwili startu
        Vec3d ground = feet.add(0, 0.08 - rise(age), 0);
        for (int wave = 0; wave < 3; wave++) {
            double p = age * 0.9 - wave * 0.22;
            if (p <= 0 || p >= 1) continue;
            double r = p * 3.5;
            for (int i = 0; i < 48; i++) {
                double a = i * TAU / 48, b = (i + 1) * TAU / 48;
                Glow.line(out, m, ground.add(Math.cos(a) * r, 0, Math.sin(a) * r),
                        ground.add(Math.cos(b) * r, 0, Math.sin(b) * r), 0.1 * (1 - p), 0.1 * (1 - p),
                        0xFFE9B0, (int) (230 * (1 - p)));
            }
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
