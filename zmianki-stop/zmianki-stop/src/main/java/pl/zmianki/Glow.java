package pl.zmianki;

import net.minecraft.client.render.VertexConsumer;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/** Świecące linie zwrócone przodem do kamery. Punkty są podane względem kamery. */
final class Glow {
    private Glow() {}

    static void line(VertexConsumer out, Matrix4f m, Vec3d a, Vec3d b, double wa, double wb, int rgb, int alpha) {
        Vec3d side = b.subtract(a).crossProduct(a.add(b)).normalize();
        // szeroka poświata, węższa i jasny środek
        layer(out, m, a, b, side.multiply(wa), side.multiply(wb), alpha / 4 << 24 | rgb);
        layer(out, m, a, b, side.multiply(wa * 0.45), side.multiply(wb * 0.45), alpha / 2 << 24 | rgb);
        layer(out, m, a, b, side.multiply(wa * 0.16), side.multiply(wb * 0.16), alpha << 24 | white(rgb));
    }

    private static int white(int rgb) {
        int r = (rgb >> 16 & 255) / 4 + 191, g = (rgb >> 8 & 255) / 4 + 191, b = (rgb & 255) / 4 + 191;
        return r << 16 | g << 8 | b;
    }

    private static void layer(VertexConsumer out, Matrix4f m, Vec3d a, Vec3d b, Vec3d sa, Vec3d sb, int color) {
        vertex(out, m, a.add(sa), color);
        vertex(out, m, b.add(sb), color);
        vertex(out, m, b.subtract(sb), color);
        vertex(out, m, a.subtract(sa), color);
    }

    static void vertex(VertexConsumer out, Matrix4f m, Vec3d p, int color) {
        out.vertex(m, (float) p.x, (float) p.y, (float) p.z).color(color);
    }
}
