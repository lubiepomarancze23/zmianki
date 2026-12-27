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

/** Wspólny kosmiczny wygląd: tło, gwiazdy, panel, przyciski i suwaki. */
final class SpaceUi {
    private static final float[][] STARS = new float[180][4];

    static {
        Random r = new Random(1337);
        for (float[] s : STARS) {
            s[0] = r.nextFloat();               // x
            s[1] = r.nextFloat();               // y
            s[2] = 0.3f + r.nextFloat() * 1.7f; // szybkość
            s[3] = r.nextFloat() * 6.28f;       // faza migotania
        }
    }

    static void background(DrawContext ctx, int width, int height, int panelW, int panelH) {
        ctx.fillGradient(0, 0, width, height, 0xF0050414, 0xF01A0B33);

        double time = Util.getMeasuringTimeMs() / 1000.0;
        for (float[] s : STARS) {
            int x = (int) (s[0] * width);
            int y = (int) ((s[1] * height + time * s[2] * 6) % height);
            int alpha = 80 + (int) (175 * (0.5 + 0.5 * Math.sin(time * 2 * s[2] + s[3])));
            int size = s[2] > 1.7f ? 2 : 1;
            ctx.fill(x, y, x + size, y + size, (alpha << 24) | 0xFFFFFF);
        }

        // spadająca gwiazda co 4 sekundy
        double phase = time % 4.0;
        if (phase < 0.8) {
            int x = (int) (width * (0.1 + phase * 0.6));
            int y = (int) (height * (0.05 + phase * 0.3));
            for (int i = 0; i < 20; i++) {
                ctx.fill(x - i * 3, y - i, x - i * 3 + 2, y - i + 1, ((255 - i * 12) << 24) | 0xBFE9FF);
            }
        }

        int left = (width - panelW) / 2, top = (height - panelH) / 2;
        int right = left + panelW, bottom = top + panelH;
        ctx.fillGradient(left, top, right, bottom, 0xC0120B2E, 0xC0061A33);
        ctx.fillGradient(left, top + panelH / 2, right, bottom, 0x00000000, 0x405B2A86);
        for (int x = 0; x < panelW; x++) {
            float t = x / (float) panelW;
            ctx.fill(left + x, top, left + x + 1, top + 2, mix(0xFF7B2FF7, 0xFF22D3EE, t));
            ctx.fill(left + x, bottom - 2, left + x + 1, bottom, mix(0xFF22D3EE, 0xFF7B2FF7, t));
        }
    }

    private static int mix(int a, int b, float t) {
        int r = (int) (((a >> 16) & 0xFF) * (1 - t) + ((b >> 16) & 0xFF) * t);
        int g = (int) (((a >> 8) & 0xFF) * (1 - t) + ((b >> 8) & 0xFF) * t);
        int bl = (int) ((a & 0xFF) * (1 - t) + (b & 0xFF) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    private static void box(DrawContext ctx, int x, int y, int w, int h, boolean lit) {
        ctx.fill(x, y, x + w, y + h, lit ? 0xFF7B2FF7 : 0xFF3B2F6B);
        ctx.fillGradient(x + 1, y + 1, x + w - 1, y + h - 1,
                lit ? 0xFF2E1A66 : 0xFF140F2E, lit ? 0xFF123A5C : 0xFF0B1026);
    }

    private static void label(DrawContext ctx, Text text, int x, int y, int w, int h, boolean lit) {
        ctx.drawCenteredTextWithShadow(MinecraftClient.getInstance().textRenderer, text,
                x + w / 2, y + (h - 8) / 2, lit ? 0xFF7DF9FF : 0xFFCFCFF5);
    }

    static final class Button extends PressableWidget {
        private final BooleanSupplier selected;
        private final Runnable action;

        Button(int x, int y, int w, int h, Text text, BooleanSupplier selected, Runnable action) {
            super(x, y, w, h, text);
            this.selected = selected;
            this.action = action;
        }

        private Runnable rightAction;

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
            boolean lit = selected.getAsBoolean() || isSelected();
            box(ctx, getX(), getY(), getWidth(), getHeight(), lit);
            label(ctx, getMessage(), getX(), getY(), getWidth(), getHeight(), lit);
        }

        @Override
        protected void appendClickableNarrations(NarrationMessageBuilder builder) {
            appendDefaultNarrations(builder);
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
            box(ctx, x, y, w, h, isSelected());
            int knob = x + 2 + (int) (value * (w - 10));
            ctx.fillGradient(x + 2, y + 2, knob, y + h - 2, 0x807B2FF7, 0x8022D3EE);
            ctx.fill(knob, y + 1, knob + 6, y + h - 1, 0xFF7DF9FF);
            label(ctx, getMessage(), x, y, w, h, isSelected());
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
