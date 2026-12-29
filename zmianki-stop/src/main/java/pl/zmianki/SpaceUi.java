package pl.zmianki;

import java.util.Random;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.widget.PressableWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;

import java.util.HashMap;
import java.util.Map;

/** Wspólny wygląd: tło, panel, animacje, przyciski i suwaki. */
final class SpaceUi {
    private static final float[][] STARS = new float[90][4];
    /** Drugi kolor gradientu dla każdego koloru z listy (poza tęczą). */
    private static final int[] SECOND = {0x22D3EE, 0x6366F1, 0xA855F7, 0x22D3EE, 0xFF9F43, 0xFF6B6B, 0x94A3B8};
    private static final Map<String, float[]> ANIM = new HashMap<>();

    static {
        Random r = new Random(1337);
        for (float[] s : STARS) {
            s[0] = r.nextFloat();               // x
            s[1] = r.nextFloat();               // y
            s[2] = 0.3f + r.nextFloat() * 1.7f; // szybkość
            s[3] = r.nextFloat() * 6.28f;       // faza migotania
        }
    }

    static int accent() {
        return Visuals.color("gui.color", 0);
    }

    static int accent2() {
        // przy własnym kolorze drugi kolor to jego jaśniejsza wersja
        if (Visuals.S.get("gui.color.rgb", -1) >= 0) return mix(0xFF000000 | accent(), 0xFFFFFFFF, 0.3f) & 0xFFFFFF;
        int i = Visuals.opt("gui.color", 0, Visuals.COLOR_NAMES.length);
        if (i < SECOND.length) return SECOND[i];
        float hue = ((System.currentTimeMillis() + 900) % 3000) / 3000f;
        return MathHelper.hsvToRgb(hue, 0.8f, 1f) & 0xFFFFFF;
    }

    static int alpha(int rgb, int a) {
        return (MathHelper.clamp(a, 0, 255) << 24) | (rgb & 0xFFFFFF);
    }

    static int mix(int a, int b, float t) {
        int r = (int) (((a >> 16) & 0xFF) * (1 - t) + ((b >> 16) & 0xFF) * t);
        int g = (int) (((a >> 8) & 0xFF) * (1 - t) + ((b >> 8) & 0xFF) * t);
        int bl = (int) ((a & 0xFF) * (1 - t) + (b & 0xFF) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    /** Wartość płynnie dążąca do celu; przeżywa przebudowę ekranu. */
    static float anim(String key, float target) {
        long now = Util.getMeasuringTimeMs();
        float[] v = ANIM.computeIfAbsent(key, k -> new float[]{target, now % 1_000_000});
        float dt = MathHelper.clamp((now % 1_000_000) - v[1], 0, 100);
        v[1] = now % 1_000_000;
        v[0] += (target - v[0]) * (float) (1 - Math.exp(-dt / 60.0));
        return v[0];
    }

    /** Prostokąt z zaokrąglonymi rogami. */
    static void round(DrawContext ctx, int x, int y, int w, int h, int r, int color) {
        r = Math.min(r, Math.min(w, h) / 2);
        // rysowanie w 4x większej siatce daje gładsze rogi
        ctx.getMatrices().push();
        ctx.getMatrices().scale(0.25f, 0.25f, 1);
        x *= 4;
        y *= 4;
        w *= 4;
        h *= 4;
        r *= 4;
        for (int i = 0; i < r; i++) {
            double d = r - i - 0.5;
            int in = r - (int) Math.round(Math.sqrt(r * r - d * d));
            ctx.fill(x + in, y + i, x + w - in, y + i + 1, color);
            ctx.fill(x + in, y + h - i - 1, x + w - in, y + h - i, color);
        }
        ctx.fill(x, y + r, x + w, y + h - r, color);
        ctx.getMatrices().pop();
    }

    /** Zaokrąglone pole z cienką ramką. */
    static void box(DrawContext ctx, int x, int y, int w, int h, int r, int border, int fill) {
        // ramka jako sam obrys, żeby nie prześwitywała pod półprzezroczystym wnętrzem
        outline(ctx, x, y, w, h, r, border);
        int a = Math.min(fill >>> 24, 0xA8);
        round(ctx, x + 1, y + 1, w - 2, h - 2, r - 1, alpha(fill, a));
    }

    private static void outline(DrawContext ctx, int x, int y, int w, int h, int r, int color) {
        r = Math.max(1, Math.min(r, Math.min(w, h) / 2));
        int previous = r;
        for (int i = 0; i < r; i++) {
            double d = r - i - 0.5;
            int in = r - (int) Math.round(Math.sqrt(r * r - d * d));
            int end = i == 0 ? w - in : Math.max(previous, in + 1);
            for (int row : new int[]{y + i, y + h - i - 1}) {
                ctx.fill(x + in, row, x + end, row + 1, color);
                if (i > 0) ctx.fill(x + w - end, row, x + w - in, row + 1, color);
            }
            previous = in;
        }
        ctx.fill(x, y + r, x + 1, y + h - r, color);
        ctx.fill(x + w - 1, y + r, x + w, y + h - r, color);
    }

    static void text(DrawContext ctx, String text, int x, int y, float scale, int color) {
        ctx.getMatrices().push();
        ctx.getMatrices().translate(x, y, 0);
        ctx.getMatrices().scale(scale, scale, 1);
        ctx.drawTextWithShadow(MinecraftClient.getInstance().textRenderer, text, 0, 0, color);
        ctx.getMatrices().pop();
    }

    /** Przełącznik; t od 0 (wyłączony) do 1 (włączony). */
    static void toggle(DrawContext ctx, int x, int y, float t) {
        round(ctx, x, y, 20, 10, 5, mix(0xFF2A2A40, 0xFF000000 | accent(), t));
        round(ctx, x + 1 + Math.round(t * 10), y + 1, 8, 8, 4, 0xFFFFFFFF);
    }

    static void background(DrawContext ctx, int width, int height, int panelW, int panelH) {
        // z zapasem, żeby animacja otwierania nie odsłaniała brzegów
        ctx.fillGradient(-width, -height, width * 2, height * 2, 0x38070710, 0x580C0A1C);

        double time = Util.getMeasuringTimeMs() / 1000.0;
        for (float[] s : STARS) {
            int x = (int) (s[0] * width + Math.sin(time * 0.4 + s[3]) * 12);
            int y = (int) (height - ((s[1] * height + time * s[2] * 7) % height));
            int a = 30 + (int) (90 * (0.5 + 0.5 * Math.sin(time * s[2] + s[3])));
            int size = s[2] > 1.5f ? 2 : 1;
            ctx.fill(x, y, x + size, y + size, alpha(s[2] > 1 ? accent() : accent2(), a));
        }

        int left = (width - panelW) / 2, top = (height - panelH) / 2;
        // poświata wokół panelu
        for (int i = 6; i >= 1; i--) {
            round(ctx, left - i, top - i, panelW + i * 2, panelH + i * 2, 8 + i, alpha(accent(), 9));
        }
        box(ctx, left, top, panelW, panelH, 8, 0xB04A4770, 0x900E0D18);
        // płynący gradient na górze
        for (int x = 8; x < panelW - 8; x++) {
            float t = (float) (0.5 + 0.5 * Math.sin(x / 55.0 - time * 2));
            ctx.fill(left + x, top, left + x + 1, top + 2, mix(0xFF000000 | accent(), 0xFF000000 | accent2(), t));
        }
    }

    static final class Button extends PressableWidget {
        private final BooleanSupplier selected;
        private final Runnable action;
        private final String key;

        Button(int x, int y, int w, int h, Text text, BooleanSupplier selected, Runnable action) {
            super(x, y, w, h, text);
            this.selected = selected;
            this.action = action;
            this.key = "button." + x + "." + y;
        }

        private Runnable rightAction;
        private boolean faded;

        /** Bardziej przezroczysty wygląd. */
        Button faded() {
            faded = true;
            return this;
        }

        /** Akcja pod prawym przyciskiem myszy. */
        Button onRight(Runnable rightAction) {
            this.rightAction = rightAction;
            return this;
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (button == 1 && rightAction != null && active && visible && isMouseOver(mouseX, mouseY)) {
                rightAction.run();
                return true;
            }
            return super.mouseClicked(mouseX, mouseY, button);
        }

        @Override
        public void onPress() {
            action.run();
        }

        @Override
        public void renderWidget(DrawContext ctx, int mouseX, int mouseY, float delta) {
            float h = anim(key, isHovered() || selected.getAsBoolean() ? 1 : 0);
            int border = mix(0xFF26243F, 0xFF000000 | accent(), h);
            int fill = mix(0xFF15141F, 0xFF201D33, h);
            box(ctx, getX(), getY(), getWidth(), getHeight(), 6,
                    faded ? alpha(border, 0x80) : border, faded ? alpha(fill, 0x60) : fill);
            var font = MinecraftClient.getInstance().textRenderer;
            int ty = getY() + (getHeight() - 8) / 2;
            String raw = getMessage().getString();
            int split = raw.indexOf(": §e");
            if (split >= 0) { // nazwa po lewej, wartość po prawej
                String value = "‹ " + raw.substring(split + 4) + " ›";
                ctx.drawTextWithShadow(font, raw.substring(0, split), getX() + 9, ty, 0xFFCFCFE8);
                ctx.drawTextWithShadow(font, value, getX() + getWidth() - 9 - font.getWidth(value), ty,
                        0xFF000000 | accent2());
            } else {
                ctx.drawCenteredTextWithShadow(font, getMessage(), getX() + getWidth() / 2, ty,
                        mix(0xFFCFCFE8, 0xFFFFFFFF, h) & (faded ? 0xB0FFFFFF : 0xFFFFFFFF));
            }
        }

        @Override
        protected void appendClickableNarrations(NarrationMessageBuilder builder) {
            appendDefaultNarrations(builder);
        }
    }

    /** Suwak skali od 0.50 do 1.50 (co 0.05). */
    static final class Scale extends SliderWidget {
        private final String name, key;

        Scale(int x, int y, int w, String name, String key) {
            super(x, y, w, 22, Text.literal(name), Visuals.scale(key.substring(0, key.length() - 6)) - 0.5);
            this.name = name;
            this.key = key;
        }

        private int percent() {
            return 50 + (int) Math.round(value * 20) * 5;
        }

        @Override
        public void renderWidget(DrawContext ctx, int mouseX, int mouseY, float delta) {
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            box(ctx, x, y, w, h, 6, isHovered() ? alpha(accent(), 0xC0) : 0x8026243F, 0x9015141F);
            var font = MinecraftClient.getInstance().textRenderer;
            String shown = String.format(java.util.Locale.ROOT, "%.2f", percent() / 100.0);
            ctx.drawTextWithShadow(font, name, x + 9, y + 4, 0xFFCFCFE8);
            ctx.drawTextWithShadow(font, shown, x + w - 9 - font.getWidth(shown), y + 4, 0xFF000000 | accent2());
            int fill = (int) Math.round(value * (w - 18));
            round(ctx, x + 9, y + h - 7, w - 18, 3, 1, 0xFF2A2A40);
            round(ctx, x + 9, y + h - 7, Math.max(2, fill), 3, 1, 0xFF000000 | accent());
            round(ctx, x + 6 + fill, y + h - 9, 7, 7, 3, 0xFFFFFFFF);
        }

        @Override
        protected void updateMessage() {
            setMessage(Text.literal(name));
        }

        @Override
        protected void applyValue() {
            Visuals.S.set(key, percent());
        }

        @Override
        public void onRelease(double mouseX, double mouseY) {
            super.onRelease(mouseX, mouseY);
            Visuals.S.save();
            // po puszczeniu suwaka tonu od razu słychać, jak brzmi
            if (key.equals("hit.scale")) Effects.bell(MinecraftClient.getInstance(), 1f);
        }
    }

    static final class Percent extends SliderWidget {
        private final String name;
        private final IntConsumer out;

        Percent(int x, int y, int w, String name, int start, IntConsumer out) {
            super(x, y, w, 22, Text.empty(), MathHelper.clamp(start, 0, 100) / 100.0);
            this.name = name;
            this.out = out;
            updateMessage();
        }

        @Override
        public void renderWidget(DrawContext ctx, int mouseX, int mouseY, float delta) {
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            box(ctx, x, y, w, h, 6, isHovered() ? 0xFF000000 | accent() : 0xFF26243F, 0xFF15141F);
            ctx.drawCenteredTextWithShadow(MinecraftClient.getInstance().textRenderer, getMessage(),
                    x + w / 2, y + 4, 0xFFFFFFFF);
            int fill = (int) (value * (w - 16));
            round(ctx, x + 8, y + h - 7, w - 16, 3, 1, 0xFF2A2A40);
            round(ctx, x + 8, y + h - 7, Math.max(2, fill), 3, 1, 0xFF000000 | accent());
            round(ctx, x + 5 + fill, y + h - 9, 7, 7, 3, 0xFFFFFFFF);
        }

        @Override
        protected void updateMessage() {
            setMessage(Text.literal(name + ": §e" + Math.round(value * 100) + "%"));
        }

        @Override
        protected void applyValue() {
            out.accept((int) Math.round(value * 100));
        }
    }
}
