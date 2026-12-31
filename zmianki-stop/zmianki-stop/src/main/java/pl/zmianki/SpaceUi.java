package pl.zmianki;

import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.widget.PressableWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;

import java.util.HashMap;
import java.util.Map;

/** Wspólny wygląd: tło, panel, animacje, przyciski i suwaki. */
final class SpaceUi {
    /** Drugi kolor gradientu dla każdego koloru z listy (poza tęczą). */
    private static final int[] SECOND = {0x22D3EE, 0x6366F1, 0xA855F7, 0x22D3EE, 0xFF9F43, 0xFF6B6B, 0x94A3B8};
    private static final Map<String, float[]> ANIM = new HashMap<>();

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
        int a = fill >>> 24;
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

    private static final Style FONT = Style.EMPTY.withFont(Identifier.of("zmianki", "ui"));

    /** Tekst gładką czcionką zamiast pikselowej. */
    static Text font(String text) {
        return Text.literal(text).setStyle(FONT);
    }

    static int width(String text) {
        return MinecraftClient.getInstance().textRenderer.getWidth(font(text));
    }

    static void draw(DrawContext ctx, String text, int x, int y, int color) {
        ctx.drawText(MinecraftClient.getInstance().textRenderer, font(text), x, y, color, false);
    }

    static void centered(DrawContext ctx, String text, int x, int y, int color) {
        draw(ctx, text, x - width(text) / 2, y, color);
    }

    static void text(DrawContext ctx, String text, int x, int y, float scale, int color) {
        ctx.getMatrices().push();
        ctx.getMatrices().translate(x, y, 0);
        ctx.getMatrices().scale(scale, scale, 1);
        draw(ctx, text, 0, 0, color);
        ctx.getMatrices().pop();
    }

    /** Zawinięty, wyśrodkowany opis mniejszą czcionką. */
    static void description(DrawContext ctx, String text, int centerX, int y, int width) {
        var renderer = MinecraftClient.getInstance().textRenderer;
        ctx.getMatrices().push();
        ctx.getMatrices().translate(centerX, y, 0);
        ctx.getMatrices().scale(0.7f, 0.7f, 1);
        int line = 0;
        for (var part : renderer.wrapLines(font(text), (int) (width / 0.7f))) {
            ctx.drawText(renderer, part, -renderer.getWidth(part) / 2, line++ * 11, 0xFFC4C4CE, false);
        }
        ctx.getMatrices().pop();
    }

    /** Przełącznik; t od 0 (wyłączony) do 1 (włączony). */
    static void toggle(DrawContext ctx, int x, int y, float t) {
        round(ctx, x, y, 20, 10, 5, mix(0xFF34343C, 0xFF000000 | accent(), t));
        round(ctx, x + 1 + Math.round(t * 10), y + 1, 8, 8, 4, 0xFFFFFFFF);
    }

    static void background(DrawContext ctx, int width, int height, int panelW, int panelH) {
        ctx.fill(-width, -height, width * 2, height * 2, 0x20050508);
        int left = (width - panelW) / 2, top = (height - panelH) / 2;
        round(ctx, left, top, panelW, panelH, 12, 0x8C111114);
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
            int fill = alpha(mix(0xFF1A1A1F, 0xFF2C2C35, h), 0xA8);
            round(ctx, getX(), getY(), getWidth(), getHeight(), 7, faded ? alpha(fill, 0x80) : fill);
            int ty = getY() + (getHeight() - 8) / 2;
            String raw = getMessage().getString();
            int split = raw.indexOf(": §e");
            if (split >= 0) { // nazwa po lewej, wartość po prawej
                String value = raw.substring(split + 4);
                draw(ctx, raw.substring(0, split), getX() + 10, ty, 0xFF9A9AA5);
                draw(ctx, value, getX() + getWidth() - 10 - SpaceUi.width(value), ty, 0xFFFFFFFF);
            } else {
                centered(ctx, raw, getX() + getWidth() / 2, ty, mix(0xFFC8C8D0, 0xFFFFFFFF, h));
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
            round(ctx, x, y, w, h, 7, isHovered() ? 0xB82C2C35 : 0xA81A1A1F);
            String shown = String.format(java.util.Locale.ROOT, "%.2f", percent() / 100.0);
            draw(ctx, name, x + 10, y + 4, 0xFF9A9AA5);
            draw(ctx, shown, x + w - 10 - SpaceUi.width(shown), y + 4, 0xFFFFFFFF);
            int fill = (int) Math.round(value * (w - 18));
            round(ctx, x + 9, y + h - 7, w - 18, 3, 1, 0xFF34343C);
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
            round(ctx, x, y, w, h, 7, isHovered() ? 0xB82C2C35 : 0xA81A1A1F);
            centered(ctx, getMessage().getString(), x + w / 2, y + 4, 0xFFFFFFFF);
            int fill = (int) (value * (w - 16));
            round(ctx, x + 8, y + h - 7, w - 16, 3, 1, 0xFF34343C);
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
