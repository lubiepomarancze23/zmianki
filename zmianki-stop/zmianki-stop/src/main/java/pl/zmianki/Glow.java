package pl.zmianki;

import net.minecraft.client.render.VertexConsumer;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/** Świecące linie zwrócone przodem do kamery. Punkty są podane względem kamery. */
final class Glow {
    private Glow() {}

    static void line(VertexConsumer out, Matrix4f m, Vec3d a, Vec3d b, double wa, double wb, int rgb, int alpha) {
        Vec3d side = b.subtract(a).crossProduct(a.add(b)).normalize();
        // szeroka aureola, miękka poświata gasnąca ku brzegom i cienki, jasny rdzeń
        soft(out, m, a, b, side.multiply(wa * 2.4), side.multiply(wb * 2.4), alpha / 7 << 24 | rgb, rgb);
        soft(out, m, a, b, side.multiply(wa), side.multiply(wb), alpha * 2 / 5 << 24 | rgb, rgb);
        soft(out, m, a, b, side.multiply(wa * 0.22), side.multiply(wb * 0.22), alpha << 24 | white(rgb), alpha << 24 | rgb);
    }

    /** Dwie połówki wstęgi: pełny kolor na środku, kolor brzegu na zewnątrz. */
    private static void soft(VertexConsumer out, Matrix4f m, Vec3d a, Vec3d b, Vec3d sa, Vec3d sb,
                             int middle, int edge) {
        for (int sign = -1; sign <= 1; sign += 2) {
            vertex(out, m, a, middle);
            vertex(out, m, b, middle);
            vertex(out, m, b.add(sb.multiply(sign)), edge);
            vertex(out, m, a.add(sa.multiply(sign)), edge);
        }
    }

    private static int white(int rgb) {
        int r = (rgb >> 16 & 255) / 4 + 191, g = (rgb >> 8 & 255) / 4 + 191, b = (rgb & 255) / 4 + 191;
        return r << 16 | g << 8 | b;
    }

    static void vertex(VertexConsumer out, Matrix4f m, Vec3d p, int color) {
        out.vertex(m, (float) p.x, (float) p.y, (float) p.z).color(color);
    }
}
