package pl.zmianki;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundManager;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import java.util.function.DoubleConsumer;
import java.util.function.Supplier;

public class ConfigScreen extends Screen {
    private final long opened = System.currentTimeMillis();
    private boolean cheats = true;

    public ConfigScreen() {
        super(Text.literal("✦ GALAXY CLIENT ✦"));
    }

    static void sound(SoundEvent s, float pitch) {
        if (Config.INSTANCE.sounds)
            MinecraftClient.getInstance().getSoundManager().play(PositionedSoundInstance.master(s, pitch));
    }

    @Override
    protected void init() {
        Config c = Config.INSTANCE;
        int left = width / 2 - 140, x = width / 2 - 48, y = height / 2 - 55;
        tile(left + 10, y, 75, () -> "Visuals", () -> !cheats, v -> tab(false));
        tile(left + 10, y + 26, 75, () -> "Cheaty", () -> cheats, v -> tab(true));
        if (cheats) {
            tile(x, y, 176, () -> "Zmianka Mod: " + (c.enabled ? "ON" : "OFF"), () -> c.enabled, v -> {
                c.enabled = !c.enabled;
                sound(c.enabled ? SoundEvents.BLOCK_BEACON_ACTIVATE : SoundEvents.BLOCK_BEACON_DEACTIVATE, 1.6f);
            });
            slider(x, y + 30, "Minimum", () -> c.min, v -> c.min = v);
            slider(x, y + 56, "Maksimum", () -> c.max, v -> c.max = v);
        } else {
            tile(x, y, 176, () -> "Podgląd w oknie: " + (c.hud ? "ON" : "OFF"), () -> c.hud, v -> flip(c.hud = !c.hud));
            tile(x, y + 26, 176, () -> "Gwiazdy: " + (c.stars ? "ON" : "OFF"), () -> c.stars, v -> flip(c.stars = !c.stars));
            tile(x, y + 52, 176, () -> "Dźwięki: " + (c.sounds ? "ON" : "OFF"), () -> c.sounds, v -> flip(c.sounds = !c.sounds));
        }
        tile(x, y + 90, 176, () -> "ZAPISZ", () -> true, v -> {
            sound(SoundEvents.ENTITY_PLAYER_LEVELUP, 1.4f);
            close();
        });
    }

    private void flip(boolean on) {
        sound(SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, on ? 1.5f : 0.7f);
    }

    private void tab(boolean toCheats) {
        cheats = toCheats;
        sound(SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, 1.2f);
        clearAndInit();
    }

    @Override
    public void removed() {
        Config c = Config.INSTANCE;
        if (c.min > c.max) {
            double t = c.min;
            c.min = c.max;
            c.max = t;
        }
        c.save();
    }

    private void tile(int x, int y, int w, Supplier<String> label, Supplier<Boolean> on, DoubleConsumer click) {
        addDrawableChild(new Tile(x, y, w, label, on, null, click));
    }

    private void slider(int x, int y, String name, Supplier<Double> get, DoubleConsumer set) {
        addDrawableChild(new Tile(x, y, 176, () -> name + ": " + Math.round(get.get()) + "%", () -> false,
                () -> get.get() / 100, v -> set.accept((double) Math.round(v * 100))));
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        long now = System.currentTimeMillis();
        float t = Math.min(1f, (now - opened) / 400f);
        float ease = 1 - (1 - t) * (1 - t) * (1 - t);
        ctx.fillGradient(0, 0, width, height, 0xE0050018, 0xE01A0033);
        if (Config.INSTANCE.stars) {
            for (int i = 0; i < 160; i++) {
                int sx = (i * 7919) % Math.max(1, width), sy = (i * 3571) % Math.max(1, height);
                int a = 80 + (int) (175 * Math.abs(Math.sin(now / 500.0 + i)));
                int size = i % 13 == 0 ? 2 : 1;
                ctx.fill(sx, sy, sx + size, sy + size, a << 24 | (i % 5 == 0 ? 0x88CCFF : 0xFFFFFF));
            }
            for (int i = 0; i < 3; i++) { // spadające gwiazdy
                int p = (int) ((now / 3 + i * 431) % (width + 500));
                int sy = (i * 67 + 10) % Math.max(1, height);
                for (int k = 0; k < 20; k++)
                    ctx.fill(p - k * 3, sy + p / 4 - k, p - k * 3 + 3, sy + p / 4 - k + 1, (220 - k * 11) << 24 | 0xCCEEFF);
            }
        }
        int w = (int) (140 * ease), h = (int) (95 * ease), cx = width / 2, cy = height / 2;
        ctx.fillGradient(cx - w, cy - h, cx + w, cy + h, 0xD0220A4A, 0xD0071A3D);
        for (int i = -w; i < w; i += 4) {
            float hue = 0.5f + 0.35f * (float) Math.abs(Math.sin(now / 900.0 + i / 80.0));
            int color = 0xFF000000 | MathHelper.hsvToRgb(hue, 0.75f, 1f);
            ctx.fill(cx + i, cy - h - 2, cx + Math.min(i + 4, w), cy - h, color);
            ctx.fill(cx + i, cy + h, cx + Math.min(i + 4, w), cy + h + 2, color);
        }
        if (t >= 1) ctx.drawCenteredTextWithShadow(textRenderer, title, cx, cy - 80, 0xD9A6FF);
    }

    private class Tile extends ClickableWidget {
        private final Supplier<String> label;
        private final Supplier<Boolean> on;
        private final Supplier<Double> level;
        private final DoubleConsumer action;

        Tile(int x, int y, int w, Supplier<String> label, Supplier<Boolean> on, Supplier<Double> level, DoubleConsumer action) {
            super(x, y, w, 20, Text.empty());
            this.label = label;
            this.on = on;
            this.level = level;
            this.action = action;
        }

        @Override
        protected void renderWidget(DrawContext ctx, int mouseX, int mouseY, float delta) {
            int x = getX(), y = getY(), r = x + getWidth();
            ctx.fillGradient(x, y, r, y + 20, on.get() ? 0xF07B2FF7 : 0xB0241548, on.get() ? 0xF02F6BF7 : 0xB0140C30);
            if (level != null)
                ctx.fillGradient(x, y, x + (int) (getWidth() * MathHelper.clamp(level.get(), 0, 1)), y + 20, 0xFFB03AF0, 0xFF3A7BF0);
            if (isHovered()) ctx.drawBorder(x, y, getWidth(), 20, 0xFF9FF3FF);
            ctx.drawCenteredTextWithShadow(textRenderer, label.get(), x + getWidth() / 2, y + 6, 0xFFFFFF);
        }

        private void slide(double mouseX) {
            action.accept(MathHelper.clamp((mouseX - getX()) / getWidth(), 0, 1));
        }

        @Override
        public void onClick(double mouseX, double mouseY) {
            if (level != null) slide(mouseX);
            else action.accept(0);
        }

        @Override
        protected void onDrag(double mouseX, double mouseY, double dx, double dy) {
            if (level != null) slide(mouseX);
        }

        @Override
        public void playDownSound(SoundManager manager) {
        }

        @Override
        protected void appendClickableNarrations(NarrationMessageBuilder builder) {
        }
    }
}
