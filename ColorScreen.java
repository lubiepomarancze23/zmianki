package pl.zmianki;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

/** Paleta: gotowe kolory, tęcza albo własny kolor wybrany na planszy. */
public class ColorScreen extends Screen {
    private static final int PANEL_W = 240, PANEL_H = 220, SQ_W = 168, SQ_H = 96;

    private final Screen parent;
    private final String key;
    private final boolean sky;
    private float hue, sat, val;
    /** 0 = nic, 1 = plansza, 2 = pasek barw. */
    private int drag;

    ColorScreen(Screen parent, String key, int def, boolean sky) {
        super(Text.literal("Kolor"));
        this.parent = parent;
        this.key = key;
        this.sky = sky;
        read(Visuals.color(key, def));
    }

    private void read(int rgb) {
        float[] hsb = java.awt.Color.RGBtoHSB((rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF, null);
        hue = hsb[0];
        sat = hsb[1];
        val = hsb[2];
    }

    private int sqX() {
        return width / 2 - 96;
    }

    private int top() {
        return (height - PANEL_H) / 2;
    }

    private int sqY() {
        return top() + 28;
    }

    private static int rgb(float h, float s, float v) {
        return MathHelper.hsvToRgb(Math.min(h, 0.999f), s, v) & 0xFFFFFF;
    }

    private void choose(int index) {
        Visuals.S.set(key + ".rgb", -1);
        Visuals.S.set(key, index);
        Visuals.S.save();
    }

    @Override
    protected void init() {
        int y = top() + 164;
        int w = sky ? 94 : 192;
        addDrawableChild(new SpaceUi.Button(width / 2 - 96, y, w, 20, Text.literal("Tęcza"), () -> false,
                () -> choose(Visuals.COLOR_NAMES.length - 1)));
        if (sky) {
            addDrawableChild(new SpaceUi.Button(width / 2 + 2, y, w, 20, Text.literal("Zwykły"), () -> false,
                    () -> choose(Visuals.COLOR_NAMES.length)));
        }
        addDrawableChild(new SpaceUi.Button(width / 2 - 96, y + 26, 192, 20, Text.literal("« Wróć"), () -> false,
                this::close));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int x = sqX(), y = sqY();
        if (button == 0) {
            if (mouseY >= y && mouseY < y + SQ_H && mouseX >= x && mouseX < x + SQ_W) {
                drag = 1;
                pick(mouseX, mouseY);
                return true;
            }
            if (mouseY >= y && mouseY < y + SQ_H && mouseX >= x + SQ_W + 8 && mouseX < x + SQ_W + 24) {
                drag = 2;
                pick(mouseX, mouseY);
                return true;
            }
            // gotowe kolory
            for (int i = 0; i < Visuals.COLORS.length; i++) {
                int px = x + i * 28;
                if (mouseX >= px && mouseX < px + 24 && mouseY >= y + SQ_H + 10 && mouseY < y + SQ_H + 30) {
                    choose(i);
                    read(Visuals.COLORS[i]);
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (drag != 0) {
            pick(mouseX, mouseY);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (drag != 0) {
            drag = 0;
            Visuals.S.save();
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private void pick(double mouseX, double mouseY) {
        float fy = MathHelper.clamp((float) (mouseY - sqY()) / (SQ_H - 1), 0, 1);
        if (drag == 1) {
            sat = MathHelper.clamp((float) (mouseX - sqX()) / (SQ_W - 1), 0, 1);
            val = 1 - fy;
        } else {
            hue = fy * 0.999f;
        }
        Visuals.S.set(key, 0);
        Visuals.S.set(key + ".rgb", rgb(hue, sat, val));
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        applyBlur();
        SpaceUi.background(ctx, width, height, PANEL_W, PANEL_H);
        int x = sqX(), y = sqY();
        for (int i = 0; i < SQ_W; i++) {
            ctx.fillGradient(x + i, y, x + i + 1, y + SQ_H,
                    0xFF000000 | rgb(hue, i / (float) (SQ_W - 1), 1), 0xFF000000);
        }
        for (int i = 0; i < SQ_H; i++) {
            ctx.fill(x + SQ_W + 8, y + i, x + SQ_W + 24, y + i + 1, 0xFF000000 | rgb(i / (float) SQ_H, 1, 1));
        }
        // znaczniki wybranego miejsca
        int mx = x + Math.round(sat * (SQ_W - 1)), my = y + Math.round((1 - val) * (SQ_H - 1));
        SpaceUi.round(ctx, mx - 4, my - 4, 9, 9, 4, 0xFFFFFFFF);
        SpaceUi.round(ctx, mx - 3, my - 3, 7, 7, 3, 0xFF000000 | rgb(hue, sat, val));
        int hy = y + Math.round(hue * (SQ_H - 1));
        ctx.fill(x + SQ_W + 6, hy - 1, x + SQ_W + 26, hy + 2, 0xFFFFFFFF);

        for (int i = 0; i < Visuals.COLORS.length; i++) {
            SpaceUi.round(ctx, x + i * 28, y + SQ_H + 10, 24, 20, 6, 0xFF000000 | Visuals.COLORS[i]);
        }
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, top() + 12, 0xFFFFFFFF);
        // podgląd aktualnego koloru obok tytułu
        SpaceUi.round(ctx, width / 2 + 24, top() + 9, 28, 13, 5, 0xFF000000 | Visuals.color(key, 0));
    }

    @Override
    public void close() {
        Visuals.S.save();
        client.setScreen(parent);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
