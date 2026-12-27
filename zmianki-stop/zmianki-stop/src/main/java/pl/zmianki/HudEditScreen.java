package pl.zmianki;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.util.Map;

/** Przeciąganie elementów HUD-u myszką. */
public class HudEditScreen extends Screen {
    private final Screen parent;
    private String dragged;
    private int grabX, grabY;

    HudEditScreen(Screen parent) {
        super(Text.literal("Edytuj HUD"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        Hud.editing = true;
        Hud.BOXES.clear();
        addDrawableChild(new SpaceUi.Button(width / 2 - 102, height / 2 + 30, 100, 20, Text.literal("Resetuj"),
                () -> false, Hud::reset));
        addDrawableChild(new SpaceUi.Button(width / 2 + 2, height / 2 + 30, 100, 20, Text.literal("Gotowe"),
                () -> false, this::close));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        if (button != 0) return false;
        for (Map.Entry<String, int[]> e : Hud.BOXES.entrySet()) {
            int[] b = e.getValue();
            if (mouseX >= b[0] && mouseX < b[0] + b[2] && mouseY >= b[1] && mouseY < b[1] + b[3]) {
                dragged = e.getKey();
                grabX = (int) mouseX - b[0];
                grabY = (int) mouseY - b[1];
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (dragged == null) return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
        Hud.move(dragged, (int) mouseX - grabX, (int) mouseY - grabY, width, height);
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (dragged != null) {
            dragged = null;
            Visuals.S.save();
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    /** Kółko myszy nad elementem zmienia jego wielkość. */
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        for (Map.Entry<String, int[]> e : Hud.BOXES.entrySet()) {
            int[] b = e.getValue();
            if (vertical != 0 && mouseX >= b[0] && mouseX < b[0] + b[2] && mouseY >= b[1] && mouseY < b[1] + b[3]) {
                String key = e.getKey() + ".scale";
                int size = Visuals.S.get(key, 100) + (vertical > 0 ? 5 : -5);
                Visuals.S.set(key, Math.max(50, Math.min(150, size)));
                Visuals.S.save();
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        // bez rozmycia, żeby było widać HUD pod spodem
        ctx.fill(0, 0, width, height, 0x30000000);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        for (int[] b : Hud.BOXES.values()) {
            int c = 0xFF000000 | SpaceUi.accent();
            ctx.fill(b[0] - 1, b[1] - 1, b[0] + b[2] + 1, b[1], c);
            ctx.fill(b[0] - 1, b[1] + b[3], b[0] + b[2] + 1, b[1] + b[3] + 1, c);
            ctx.fill(b[0] - 1, b[1], b[0], b[1] + b[3], c);
            ctx.fill(b[0] + b[2], b[1], b[0] + b[2] + 1, b[1] + b[3], c);
        }
    }

    @Override
    public void removed() {
        Hud.editing = false;
        Visuals.S.save();
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
