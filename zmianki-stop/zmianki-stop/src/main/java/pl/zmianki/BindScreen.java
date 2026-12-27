package pl.zmianki;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** Ustawianie klawisza, który otwiera główne menu (/sharkvisualsbind). */
public class BindScreen extends Screen {
    private static final int PANEL_W = 220, PANEL_H = 110;

    private final KeyBinding key;

    BindScreen(KeyBinding key) {
        super(Text.literal("Klawisz menu"));
        this.key = key;
    }

    @Override
    protected void init() {
        addDrawableChild(new SpaceUi.Button(width / 2 - 96, height / 2 + 22, 192, 20, Text.literal("Anuluj"),
                () -> false, this::close));
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        // ESC zamyka bez zmiany
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) return super.keyPressed(keyCode, scanCode, modifiers);
        key.setBoundKey(InputUtil.fromKeyCode(keyCode, scanCode));
        KeyBinding.updateKeysByCode();
        client.options.write();
        if (client.player != null) {
            client.player.sendMessage(Text.literal("§bMenu otwiera się teraz klawiszem: §f"
                    + key.getBoundKeyLocalizedText().getString()), false);
        }
        close();
        return true;
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        applyBlur();
        SpaceUi.background(ctx, width, height, PANEL_W, PANEL_H);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        int top = (height - PANEL_H) / 2;
        ctx.drawCenteredTextWithShadow(textRenderer, "Naciśnij klawisz, np. P", width / 2, top + 16, 0xFFFFFFFF);
        ctx.drawCenteredTextWithShadow(textRenderer, "Teraz: " + key.getBoundKeyLocalizedText().getString(),
                width / 2, top + 38, 0xFF000000 | SpaceUi.accent2());
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
