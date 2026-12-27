package pl.zmianki;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

public class ConfigScreen extends Screen {
    private TextFieldWidget min, max, filter;
    private boolean enabled = Config.INSTANCE.enabled;
    private String error = "";

    public ConfigScreen() {
        super(Text.literal("Zmianki Stop"));
    }

    @Override
    protected void init() {
        int x = width / 2 - 75, y = height / 2 - 80;
        min = field(x, y, String.valueOf(Config.INSTANCE.min));
        max = field(x, y + 35, String.valueOf(Config.INSTANCE.max));
        filter = field(x, y + 70, Config.INSTANCE.title);
        addDrawableChild(ButtonWidget.builder(label(), b -> {
            enabled = !enabled;
            b.setMessage(label());
        }).dimensions(x, y + 95, 150, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Zapisz"), b -> save())
                .dimensions(x, y + 120, 150, 20).build());
    }

    private Text label() {
        return Text.literal(enabled ? "Blokada: WŁĄCZONA" : "Blokada: WYŁĄCZONA");
    }

    private TextFieldWidget field(int x, int y, String value) {
        TextFieldWidget f = new TextFieldWidget(textRenderer, x, y, 150, 20, Text.empty());
        f.setText(value);
        return addDrawableChild(f);
    }

    private void save() {
        try {
            double lo = Double.parseDouble(min.getText().trim().replace(',', '.'));
            double hi = Double.parseDouble(max.getText().trim().replace(',', '.'));
            if (lo > hi) {
                error = "Minimum nie może być większe niż maksimum";
                return;
            }
            Config c = Config.INSTANCE;
            c.min = lo;
            c.max = hi;
            c.title = filter.getText().trim();
            c.enabled = enabled;
            c.save();
            close();
        } catch (NumberFormatException e) {
            error = "Wpisz liczby";
        }
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        int c = width / 2, y = height / 2 - 80;
        ctx.drawCenteredTextWithShadow(textRenderer, "Minimalny %", c, y - 11, 0xFFFFFF);
        ctx.drawCenteredTextWithShadow(textRenderer, "Maksymalny %", c, y + 24, 0xFFFFFF);
        ctx.drawCenteredTextWithShadow(textRenderer, "Nazwa okna zmianek (fragment)", c, y + 59, 0xFFFFFF);
        ctx.drawCenteredTextWithShadow(textRenderer, "Ostatnie okno: " + Guard.lastTitle, c, y + 146, 0xAAAAAA);
        ctx.drawCenteredTextWithShadow(textRenderer, "Ostatni odczyt: " + Guard.lastPercent, c, y + 158, 0xAAAAAA);
        ctx.drawCenteredTextWithShadow(textRenderer, error, c, y + 172, 0xFF5555);
    }
}
