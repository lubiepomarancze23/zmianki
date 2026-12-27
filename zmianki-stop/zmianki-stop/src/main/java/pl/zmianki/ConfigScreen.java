package pl.zmianki;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

public class ConfigScreen extends Screen {
    private final long opened = System.currentTimeMillis();
    private int min = (int) Config.INSTANCE.min;
    private int max = (int) Config.INSTANCE.max;
    private boolean enabled = Config.INSTANCE.enabled;

    public ConfigScreen() {
        super(Text.literal("ZMIANKI STOP"));
    }

    @Override
    protected void init() {
        int x = width / 2 - 90, y = height / 2 - 55;
        addDrawableChild(new Percent(x, y, "Minimum", min, v -> min = v));
        addDrawableChild(new Percent(x, y + 28, "Maksimum", max, v -> max = v));
        addDrawableChild(ButtonWidget.builder(label(), b -> {
            enabled = !enabled;
            b.setMessage(label());
        }).dimensions(x, y + 56, 180, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("§a§lZAPISZ"), b -> {
            Config c = Config.INSTANCE;
            c.min = Math.min(min, max);
            c.max = Math.max(min, max);
            c.enabled = enabled;
            c.save();
            close();
        }).dimensions(x, y + 84, 180, 20).build());
    }

    private Text label() {
        return Text.literal(enabled ? "§a● Blokada włączona" : "§c● Blokada wyłączona");
    }

    private static int rainbow(float offset) {
        float hue = (System.currentTimeMillis() % 3000) / 3000f + offset;
        return 0xFF000000 | MathHelper.hsvToRgb(hue % 1f, 0.8f, 1f);
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        float t = Math.min(1f, (System.currentTimeMillis() - opened) / 350f);
        float ease = 1 - (1 - t) * (1 - t) * (1 - t);
        ctx.fill(0, 0, width, height, (int) (170 * ease) << 24);
        // lecące w górę cząsteczki
        for (int i = 0; i < 40; i++) {
            int px = (i * 97) % Math.max(1, width);
            int py = height - (int) ((System.currentTimeMillis() / (12 + i % 7) + i * 53) % Math.max(1, height));
            ctx.fill(px, py, px + 2, py + 2, rainbow(i / 40f) & 0x99FFFFFF);
        }
        // panel rozszerza się od środka
        int w = (int) (110 * ease), h = (int) (95 * ease), cx = width / 2, cy = height / 2;
        ctx.fillGradient(cx - w, cy - h, cx + w, cy + h, 0xF0181830, 0xF0080810);
        for (int i = -w; i < w; i += 4) {
            float o = (i + w) / 440f;
            ctx.fill(cx + i, cy - h - 2, cx + Math.min(i + 4, w), cy - h, rainbow(o));
            ctx.fill(cx - i - 4, cy + h, cx - i, cy + h + 2, rainbow(o));
        }
        if (t >= 1) ctx.drawCenteredTextWithShadow(textRenderer, title, cx, cy - 80, rainbow(0));
    }

    private static class Percent extends SliderWidget {
        private final String name;
        private final java.util.function.IntConsumer out;

        Percent(int x, int y, String name, int start, java.util.function.IntConsumer out) {
            super(x, y, 180, 20, Text.empty(), MathHelper.clamp(start, 0, 100) / 100.0);
            this.name = name;
            this.out = out;
            updateMessage();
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
