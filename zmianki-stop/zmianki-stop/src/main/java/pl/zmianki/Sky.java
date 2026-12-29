package pl.zmianki;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

import java.util.Random;

/** Presety nieba: kolor, pora dnia i ozdoby rysowane na kopule nad światem. */
final class Sky {
    static final String[] NAMES = {"Brak", "Fioletowa burza", "Czerwona burza", "Niebieska burza",
            "Galaktyka", "Zorza", "Różowy zachód", "Nocne niebo", "Śnieżna mgławica"};
    private static final int[] SKY = {0, 0x1A0626, 0x200406, 0x050B22, 0x070514, 0x041018, 0xE8739F, 0x03061A, 0x8E8E90};
    private static final long[] HOUR = {0, 18000, 18000, 18000, 18000, 18000, 12500, 18000, 6000};
    private static final int[] GLOW = {0, 0xC040FF, 0xFF3040, 0x40A0FF, 0xB8A0FF, 0x40FFA0, 0xFFC0E0, 0xFFFFFF, 0xFFFFFF};

    private Sky() {}

    private static int preset() {
        return Visuals.on("sky") ? Visuals.opt("sky.preset", 0, NAMES.length) : 0;
    }

    static Integer color() {
        int p = preset();
        return p == 0 ? null : 0xFF000000 | SKY[p];
    }

    static Long time() {
        int p = preset();
        return p == 0 ? null : HOUR[p];
    }

    static void init() {
        WorldRenderEvents.AFTER_ENTITIES.register(Sky::render);
    }

    private static void render(WorldRenderContext context) {
        int p = preset();
        if (p == 0 || context.consumers() == null || context.matrixStack() == null) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (!context.world().getDimension().hasSkyLight()) return;
        double radius = client.options.getClampedViewDistance() * 16 * 1.3;
        Matrix4f m = context.matrixStack().peek().getPositionMatrix();
        VertexConsumer out = context.consumers().getBuffer(RenderLayer.getDebugQuads());
        long now = System.currentTimeMillis();
        int rgb = GLOW[p];
        haze(out, m, radius, now, p == 8 ? 0xD8D8DE : rgb);
        if (p <= 3) storm(out, m, radius, now, rgb);
        if (p == 4) stars(out, m, radius, now, rgb, 650);
        if (p == 5) {
            stars(out, m, radius, now, 0xFFFFFF, 150);
            aurora(out, m, radius, now);
        }
        if (p == 6) stars(out, m, radius, now, rgb, 60);
        if (p == 7) stars(out, m, radius, now, rgb, 700);
        if (p == 8) snowNebula(out, m, radius, now);
    }

    /** Punkt na kopule: kąt dookoła i wysokość nad horyzontem (radiany). */
    private static Vec3d dome(double radius, double around, double up) {
        return new Vec3d(Math.cos(up) * Math.cos(around), Math.sin(up), Math.cos(up) * Math.sin(around))
                .multiply(radius);
    }

    /** Suwak 0.50-1.50 daje od 1/4 do ponad dwukrotności zwykłej ilości. */
    private static int amount(String id, int normal) {
        float s = Visuals.scale(id);
        return Math.round(normal * s * s);
    }

    private static void storm(VertexConsumer out, Matrix4f m, double radius, long now, int rgb) {
        double thick = radius * 0.032 * Visuals.scale("skywidth");
        for (int i = 0; i < amount("skybolts", 32); i++) {
            long life = 1400 + i % 7 * 230;
            long shifted = now + i * 577L;
            Random r = new Random(shifted / life * 31 + i);
            float t = (shifted % life) / (float) life;
            // błysk, krótkie mrugnięcie i powolne gaśnięcie
            double light = t < 0.06 ? t / 0.06 : t < 0.12 ? 0.45 : Math.pow(1 - (t - 0.12) / 0.88, 1.6);
            int alpha = (int) (255 * light);
            if (alpha < 8) continue;
            double around = r.nextDouble() * Math.PI * 2, up = -0.05 + r.nextDouble() * 1.35;
            double endAround = around + (r.nextDouble() - 0.5) * 1.5;
            double endUp = Math.max(-0.2, up - 0.25 - r.nextDouble() * 0.55);
            cloud(out, m, radius, around, up, 0.42, rgb, alpha / 5);
            cloud(out, m, radius, around + 0.18, up - 0.05, 0.22, rgb, alpha / 4);
            cloud(out, m, radius, around, up, 0.09, rgb, alpha / 2);
            bolt(out, m, radius, r, around, up, endAround, endUp, thick, rgb, alpha, 2);
        }
    }

    /** Piorun łamany metodą dzielenia na pół; cieńszy ku końcowi, z odnogami. */
    private static void bolt(VertexConsumer out, Matrix4f m, double radius, Random r, double a1, double u1,
                             double a2, double u2, double width, int rgb, int alpha, int depth) {
        int parts = depth == 2 ? 32 : depth == 1 ? 16 : 8;
        double[] a = new double[parts + 1], u = new double[parts + 1];
        a[0] = a1;
        u[0] = u1;
        a[parts] = a2;
        u[parts] = u2;
        double jag = Math.hypot(a2 - a1, u2 - u1) * 0.24;
        for (int step = parts; step > 1; step /= 2) {
            for (int i = step / 2; i < parts; i += step) {
                a[i] = (a[i - step / 2] + a[i + step / 2]) / 2 + (r.nextDouble() - 0.5) * jag * 2;
                u[i] = (u[i - step / 2] + u[i + step / 2]) / 2 + (r.nextDouble() - 0.5) * jag * 2;
            }
            jag *= 0.52;
        }
        for (int i = 0; i < parts; i++) {
            // cienkie oba końce, żeby piorun nie zaczynał się kanciasto
            double from = width * (1 - 0.85 * i / parts) * Math.min(1, 0.1 + i / 6.0);
            double to = width * (1 - 0.85 * (i + 1) / parts) * Math.min(1, 0.1 + (i + 1) / 6.0);
            Glow.line(out, m, dome(radius, a[i], u[i]), dome(radius, a[i + 1], u[i + 1]), from, to, rgb, alpha);
            if (depth > 0 && i > 2 && i < parts - 2 && r.nextInt(depth == 2 ? 6 : 7) == 0) {
                double length = 0.12 + r.nextDouble() * 0.25 * depth;
                double side = (r.nextDouble() - 0.5) * 2;
                bolt(out, m, radius, r, a[i], u[i], a[i] + side * length,
                        Math.max(-0.2, u[i] - r.nextDouble() * length), from * 0.55, rgb, alpha * 3 / 4, depth - 1);
            }
        }
    }

    /** Miękka poświata w chmurach wokół początku pioruna. */
    private static void cloud(VertexConsumer out, Matrix4f m, double radius, double around, double up,
                              double size, int rgb, int alpha) {
        Vec3d center = dome(radius * 1.02, around, up);
        int parts = 20;
        for (int i = 0; i < parts; i++) {
            double a = i * Math.PI * 2 / parts, b = (i + 1) * Math.PI * 2 / parts;
            Glow.vertex(out, m, center, alpha << 24 | rgb);
            Glow.vertex(out, m, center, alpha << 24 | rgb);
            Glow.vertex(out, m, dome(radius * 1.02, around + Math.cos(b) * size * 1.6, up + Math.sin(b) * size * 0.7), rgb);
            Glow.vertex(out, m, dome(radius * 1.02, around + Math.cos(a) * size * 1.6, up + Math.sin(a) * size * 0.7), rgb);
        }
    }

    /** Delikatne obłoki od horyzontu po zenit, żeby żadna część nieba nie była pusta. */
    private static void haze(VertexConsumer out, Matrix4f m, double radius, long now, int rgb) {
        Random r = new Random(23);
        double drift = now % 900_000 / 900_000.0 * Math.PI * 2;
        for (int i = 0; i < 70; i++) {
            double around = r.nextDouble() * Math.PI * 2 + drift;
            double up = Math.asin(-0.15 + r.nextDouble() * 1.13);
            cloud(out, m, radius * (1.03 - i * 0.0001), around, up, 0.2 + r.nextDouble() * 0.2, rgb, 32);
        }
    }

    private static void stars(VertexConsumer out, Matrix4f m, double radius, long now, int rgb, int count) {
        Random r = new Random(7);
        for (int i = 0; i < amount("skystars", count); i++) {
            double around = r.nextDouble() * Math.PI * 2, up = Math.asin(-0.25 + r.nextDouble() * 1.25);
            double size = 0.002 + r.nextDouble() * 0.003;
            int alpha = (int) (170 + 80 * Math.sin(now / 400.0 + i));
            Vec3d a = dome(radius, around, up);
            Vec3d b = dome(radius, around, up + size * 2);
            Glow.line(out, m, a, b, radius * size * 2, radius * size * 2, rgb, alpha);
        }
    }

    /** Jasne i ciemne chmury płynące pasem przez niebo, do tego migoczące gwiazdki. */
    private static void snowNebula(VertexConsumer out, Matrix4f m, double radius, long now) {
        double drift = now % 600_000 / 600_000.0 * Math.PI * 2;
        Random r = new Random(11);
        for (int i = 0; i < 110; i++) {
            boolean dark = i >= 60;
            double around = r.nextDouble() * Math.PI * 2 + drift;
            double up = 0.55 + 0.3 * Math.sin(around - drift) + (r.nextDouble() - 0.5) * (dark ? 0.16 : 0.45)
                    + 0.02 * Math.sin(now / 3000.0 + i);
            double size = (dark ? 0.07 : 0.13) + r.nextDouble() * 0.1;
            cloud(out, m, radius * (1.01 - i * 0.0001), around, up, size,
                    dark ? 0x505055 : 0xE8E8EC, dark ? 150 : 100);
        }
        stars(out, m, radius * 0.98, now, 0xFFFFFF, 220);
        // duże czteroramienne błyski
        for (int i = 0; i < 14; i++) {
            double around = r.nextDouble() * Math.PI * 2, up = 0.15 + r.nextDouble();
            double light = Math.max(0, Math.sin(now / 700.0 + i * 1.7));
            double len = 0.035 * light, w = radius * 0.004;
            int alpha = (int) (255 * light);
            if (alpha < 8) continue;
            Vec3d c = dome(radius * 0.97, around, up);
            for (Vec3d end : new Vec3d[]{dome(radius * 0.97, around, up + len), dome(radius * 0.97, around, up - len),
                    dome(radius * 0.97, around + len / Math.cos(up), up), dome(radius * 0.97, around - len / Math.cos(up), up)}) {
                Glow.line(out, m, c, end, w, 0, 0xFFFFFF, alpha);
            }
        }
    }

    private static void aurora(VertexConsumer out, Matrix4f m, double radius, long now) {
        double time = now % 1_000_000 / 2500.0;
        int[] colors = {0x40FFA0, 0x40D0FF, 0xA060FF};
        for (int band = 0; band < 5; band++) {
            int parts = 90;
            for (int i = 0; i < parts; i++) {
                double a = i * Math.PI * 2 / parts, b = (i + 1) * Math.PI * 2 / parts;
                double ya = -0.05 + band * 0.27 + 0.09 * Math.sin(a * 5 + time + band);
                double yb = -0.05 + band * 0.27 + 0.09 * Math.sin(b * 5 + time + band);
                int low = 0x80000000 | colors[band % 3], high = colors[band % 3];
                Glow.vertex(out, m, dome(radius, a, ya), low);
                Glow.vertex(out, m, dome(radius, b, yb), low);
                Glow.vertex(out, m, dome(radius, b, yb + 0.22), high);
                Glow.vertex(out, m, dome(radius, a, ya + 0.22), high);
            }
        }
    }
}
