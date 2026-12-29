package pl.zmianki;

import com.google.gson.Gson;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** Zapisane configi: wszystkie visualsy i ustawienia zmianek, jeden plik na config. */
public class ProfileScreen extends Screen {
    private static final int PANEL_W = 300, PANEL_H = 230, ROWS = 5;
    private static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("zmianki-configs");

    private static final class Profile {
        Visuals.Settings visuals;
        double min, max;
        boolean enabled;
    }

    private final Screen parent;
    private TextFieldWidget name;
    private String status = "";
    private String toDelete;
    private int scroll;

    public ProfileScreen(Screen parent) {
        super(Text.literal("CONFIGI"));
        this.parent = parent;
    }

    private static Path file(String config) {
        return DIR.resolve(config + ".json");
    }

    private static List<String> list() {
        if (!Files.isDirectory(DIR)) return new ArrayList<>();
        try (Stream<Path> files = Files.list(DIR)) {
            return files.map(p -> p.getFileName().toString())
                    .filter(n -> n.endsWith(".json"))
                    .map(n -> n.substring(0, n.length() - 5))
                    .sorted(String.CASE_INSENSITIVE_ORDER)
                    .toList();
        } catch (IOException e) {
            return new ArrayList<>();
        }
    }

    private void save(String config) {
        Profile p = new Profile();
        p.visuals = Visuals.S;
        p.min = Config.INSTANCE.min;
        p.max = Config.INSTANCE.max;
        p.enabled = Config.INSTANCE.enabled;
        try {
            Files.createDirectories(DIR);
            Files.writeString(file(config), new Gson().toJson(p));
            status = "§aZapisano: " + config;
        } catch (IOException e) {
            status = "§cNie udało się zapisać";
        }
    }

    private void load(String config) {
        try {
            Profile p = new Gson().fromJson(Files.readString(file(config)), Profile.class);
            Visuals.S.percent = p.visuals.percent;
            Visuals.S.opt = new java.util.HashMap<>(p.visuals.opt);
            Visuals.S.save();
            Config.INSTANCE.min = p.min;
            Config.INSTANCE.max = p.max;
            Config.INSTANCE.enabled = p.enabled;
            Config.INSTANCE.save();
            status = "§aWczytano: " + config;
        } catch (Exception e) {
            status = "§cTen config jest uszkodzony";
        }
    }

    private void create() {
        String config = name.getText().replaceAll("[^\\p{L}\\p{N} _-]", "").trim();
        if (config.isEmpty()) {
            status = "§cWpisz nazwę";
        } else if (Files.exists(file(config))) {
            status = "§cTaki config już jest";
        } else {
            save(config);
            name.setText("");
        }
        clearAndInit();
    }

    private int left() {
        return (width - PANEL_W) / 2;
    }

    private int top() {
        return (height - PANEL_H) / 2;
    }

    private void button(int x, int y, int w, String label, Runnable action) {
        addDrawableChild(new SpaceUi.Button(x, y, w, 20, Text.literal(label), () -> false, action));
    }

    @Override
    protected void init() {
        int x = left() + 10, y = top() + 34;
        String typed = name == null ? "" : name.getText();
        name = new TextFieldWidget(textRenderer, x, y, 200, 20, Text.literal("Nazwa"));
        name.setMaxLength(24);
        name.setPlaceholder(Text.literal("§8Nazwa nowego configu"));
        name.setText(typed);
        addDrawableChild(name);
        button(x + 206, y, 74, "§aStwórz", this::create);

        List<String> configs = list();
        scroll = Math.max(0, Math.min(scroll, configs.size() - ROWS));
        for (int i = 0; i < ROWS && scroll + i < configs.size(); i++) {
            String config = configs.get(scroll + i);
            int row = y + 30 + i * 24;
            button(x + 112, row, 58, "Wczytaj", () -> {
                load(config);
                clearAndInit();
            });
            button(x + 174, row, 52, "Zapisz", () -> {
                save(config);
                clearAndInit();
            });
            button(x + 230, row, 50, config.equals(toDelete) ? "§cNa pewno?" : "§cUsuń", () -> {
                if (config.equals(toDelete)) {
                    try {
                        Files.deleteIfExists(file(config));
                        status = "§7Usunięto: " + config;
                    } catch (IOException e) {
                        status = "§cNie udało się usunąć";
                    }
                    toDelete = null;
                } else {
                    toDelete = config;
                }
                clearAndInit();
            });
        }
        button(left() + 100, top() + PANEL_H - 28, 100, "« Wróć", this::close);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        scroll -= (int) Math.signum(vertical);
        clearAndInit();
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
        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, top() + 14, 0xFFC4B5FD);
        List<String> configs = list();
        for (int i = 0; i < ROWS && scroll + i < configs.size(); i++) {
            ctx.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(configs.get(scroll + i), 106),
                    left() + 10, top() + 70 + i * 24, 0xFFFFFFFF);
        }
        ctx.drawCenteredTextWithShadow(textRenderer, status, width / 2, top() + PANEL_H - 42, 0xFFFFFFFF);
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
