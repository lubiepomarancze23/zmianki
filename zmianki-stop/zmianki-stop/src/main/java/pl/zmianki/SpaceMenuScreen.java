package pl.zmianki;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/** Główne menu z zakładkami Visuals i Cheaty. */
public class SpaceMenuScreen extends Screen {
    private static final int PANEL_W = 320, PANEL_H = 200;
    /** Ostatnio otwarta zakładka: false = Visuals, true = Cheaty. */
    private static boolean cheats = true;

    public SpaceMenuScreen() {
        super(Text.literal("★ KOSMICZNE MENU ★"));
    }

    @Override
    protected void init() {
        int left = (width - PANEL_W) / 2, top = (height - PANEL_H) / 2;
        addDrawableChild(new SpaceUi.Button(left + 20, top + 38, 135, 22, Text.literal("✦ Visuals"),
                () -> !cheats, () -> { cheats = false; clearAndInit(); }));
        addDrawableChild(new SpaceUi.Button(left + 165, top + 38, 135, 22, Text.literal("☄ Cheaty"),
                () -> cheats, () -> { cheats = true; clearAndInit(); }));
        if (cheats) {
            addDrawableChild(new SpaceUi.Button(left + 20, top + 78, PANEL_W - 40, 26, Text.literal("Zmianki Stop"),
                    () -> false, () -> client.setScreen(new ConfigScreen(this))));
        }
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        SpaceUi.background(ctx, width, height, PANEL_W, PANEL_H);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        int top = (height - PANEL_H) / 2;
        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, top + 16, 0xFFC4B5FD);
        if (!cheats) {
            ctx.drawCenteredTextWithShadow(textRenderer, "Na razie pusto", width / 2, top + 100, 0xFF8B8BB5);
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
