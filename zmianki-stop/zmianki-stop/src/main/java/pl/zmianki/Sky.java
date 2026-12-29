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
            "Galaktyka", "Zorza", "Różowy zachód", "Nocne niebo"};
    private static final int[] SKY = {0, 0x1A0626, 0x200406, 0x050B22, 0x070514, 0x041018, 0xE8739F, 0x03061A};
    private static final long[] HOUR = {0, 18000, 18000, 18000, 18000, 18000, 12500, 18000};
    private static final int[] GLOW = {0, 0xC040FF, 0xFF3040, 0x40A0FF, 0xB8A0FF, 0x40FFA0, 0xFFC0E0, 0xFFFFFF};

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
        if (p <= 3) storm(out, m, radius, now, rgb);
        if (p == 4) stars(out, m, radius, now, rgb, 450);
        if (p == 5) {
            stars(out, m, radius, now, 0xFFFFFF, 150);
            aurora(out, m, radius, now);
        }
        if (p == 6) stars(out, m, radius, now, rgb, 60);
        if (p == 7) stars(out, m, radius, now, rgb, 700);
    }

    /** Punkt na kopule: kąt dookoła i wysokość nad horyzontem (radiany). */
    private static Vec3d dome(double radius, double around, double up) {
        return new Vec3d(Math.cos(up) * Math.cos(around), Math.sin(up), Math.cos(up) * Math.sin(around))
                .multiply(radius);
    }

    private static void storm(VertexConsumer out, Matrix4f m, double radius, long now, int rgb) {
        for (int i = 0; i < 26; i++) {
            long life = 900 + i % 9 * 170;
            long shifted = now + i * 431L;
            Random r = new Random(shifted / life * 31 + i);
            float t = (shifted % life) / (float) life;
            int alpha = (int) (255 * (1 - t));
            if (alpha < 8) continue;
            double around = r.nextDouble() * Math.PI * 2, up = 0.45 + r.nextDouble() * 0.8;
            double dir = r.nextDouble() * Math.PI * 2;
            Vec3d last = dome(radius, around, up);
            for (int step = 0; step < 20; step++) {
                dir += (r.nextDouble() - 0.5) * 1.6;
                around += Math.cos(dir) * 0.095;
                up = Math.max(0.12, Math.min(1.45, up + Math.sin(dir) * 0.095));
                Vec3d next = dome(radius, around, up);
                double width = radius * 0.045 * (1 - step / 24.0);
                Glow.line(out, m, last, next, width, width, rgb, alpha);
                if (step % 3 == 2) { // boczna odnoga
                    Vec3d branch = dome(radius, around + (r.nextDouble() - 0.5) * 0.45,
                            Math.max(0.1, up - r.nextDouble() * 0.3));
                    Glow.line(out, m, next, branch, width * 0.6, 0, rgb, alpha);
                }
                last = next;
            }
        }
    }

    private static void stars(VertexConsumer out, Matrix4f m, double radius, long now, int rgb, int count) {
        Random r = new Random(7);
        for (int i = 0; i < count; i++) {
            double around = r.nextDouble() * Math.PI * 2, up = 0.1 + r.nextDouble() * 1.4;
            double size = 0.002 + r.nextDouble() * 0.003;
            int alpha = (int) (170 + 80 * Math.sin(now / 400.0 + i));
            Vec3d a = dome(radius, around, up);
            Vec3d b = dome(radius, around, up + size * 2);
            Glow.line(out, m, a, b, radius * size * 2, radius * size * 2, rgb, alpha);
        }
    }

    private static void aurora(VertexConsumer out, Matrix4f m, double radius, long now) {
        double time = now % 1_000_000 / 2500.0;
        int[] colors = {0x40FFA0, 0x40D0FF, 0xA060FF};
        for (int band = 0; band < 3; band++) {
            int parts = 90;
            for (int i = 0; i < parts; i++) {
                double a = i * Math.PI * 2 / parts, b = (i + 1) * Math.PI * 2 / parts;
                double ya = 0.3 + band * 0.22 + 0.09 * Math.sin(a * 5 + time + band);
                double yb = 0.3 + band * 0.22 + 0.09 * Math.sin(b * 5 + time + band);
                int low = 0x80000000 | colors[band], high = colors[band];
                Glow.vertex(out, m, dome(radius, a, ya), low);
                Glow.vertex(out, m, dome(radius, b, yb), low);
                Glow.vertex(out, m, dome(radius, b, yb + 0.22), high);
                Glow.vertex(out, m, dome(radius, a, ya + 0.22), high);
            }
        }
    }
}
