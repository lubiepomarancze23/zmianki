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
        String code; // 10 cyfr, gdy config został już udostępniony
    }

    private final Screen parent;
    private TextFieldWidget name;
    private String status = "";
    private String toDelete;
    private int scroll;
    private TextFieldWidget codeField;
    private boolean adding; // tryb „Dodaj config”
    private boolean busy;   // trwa wysyłanie albo pobieranie
    private String shownCode;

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

    private static Profile read(String config) throws IOException {
        return new Gson().fromJson(Files.readString(file(config)), Profile.class);
    }

    private static void write(String config, Profile p) throws IOException {
        Files.createDirectories(DIR);
        Files.writeString(file(config), new Gson().toJson(p));
    }

    private void save(String config) {
        // nowy zapis nie ma kodu: stary kod dalej wskazuje na starą wersję
        Profile p = new Profile();
        p.visuals = Visuals.S;
        p.min = Config.INSTANCE.min;
        p.max = Config.INSTANCE.max;
        p.enabled = Config.INSTANCE.enabled;
        shownCode = null;
        try {
            write(config, p);
            status = "§aZapisano: " + config;
        } catch (IOException e) {
            status = "§cNie udało się zapisać";
        }
    }

    private void load(String config) {
        try {
            Profile p = read(config);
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

    /** Kliknięcie w config: pokazuje jego kod, a za pierwszym razem go tworzy. */
    private void share(String config) {
        shownCode = null;
        try {
            Profile p = read(config);
            if (!ConfigShare.ready()) { // bez bazy: cały config idzie do schowka
                p.code = null;
                client.keyboard.setClipboard(ConfigShare.pack(new Gson().toJson(p)));
                status = "§aSkopiowano! Wyślij kod znajomemu (Ctrl+V)";
                return;
            }
            if (p.code != null) {
                showCode(p.code);
                return;
            }
            String json = new Gson().toJson(p);
            String code = ConfigShare.randomCode();
            busy = true;
            status = "§7Tworzę kod...";
            ConfigShare.upload(code, json).whenComplete((ok, error) -> client.execute(() -> {
                busy = false;
                if (error != null) {
                    status = "§cNie udało się utworzyć kodu";
                } else {
                    try {
                        Profile now = read(config);
                        // config mógł się w międzyczasie zmienić
                        if (json.equals(new Gson().toJson(now))) {
                            now.code = code;
                            write(config, now);
                            showCode(code);
                        } else {
                            status = "§cConfig się zmienił, kliknij jeszcze raz";
                        }
                    } catch (Exception e) {
                        status = "§cNie udało się zapisać kodu";
                    }
                }
                refresh();
            }));
        } catch (Exception e) {
            status = "§cTen config jest uszkodzony";
        }
    }

    private void showCode(String code) {
        shownCode = code;
        status = "§fKod: §e§l" + code;
    }

    /** Pobiera cudzy config po kodzie i dopisuje go do listy. */
    private void addByCode() {
        String code = codeField.getText().trim();
        shownCode = null;
        if (!ConfigShare.ready()) {
            // puste pole: bierzemy kod prosto ze schowka
            importText(code.isEmpty() ? client.keyboard.getClipboard() : code);
            return;
        }
        if (!code.matches("[0-9]{10}")) {
            status = "§cKod to dokładnie 10 cyfr";
        } else if (!ConfigShare.ready()) {
            status = "§cUdostępnianie nie jest skonfigurowane";
        } else if (Files.exists(file("Kod " + code))) {
            status = "§cMasz już ten config";
        } else {
            busy = true;
            status = "§7Pobieram...";
            ConfigShare.download(code).whenComplete((json, error) -> client.execute(() -> {
                busy = false;
                if (error != null) {
                    status = "§cBrak połączenia z bazą";
                } else if (json == null) {
                    status = "§cNie ma takiego kodu";
                } else {
                    importProfile("Kod " + code, code, json);
                }
                refresh();
            }));
        }
        clearAndInit();
    }

    /** Kod skopiowany od znajomego trafia na listę jako nowy config. */
    private void importText(String text) {
        try {
            String json = ConfigShare.unpack(text);
            int number = 1;
            while (Files.exists(file("Import " + number))) number++;
            importProfile("Import " + number, null, json);
        } catch (Exception e) {
            status = "§cZły kod. Musi być cały i zaczynać się od SHARK:";
        }
        clearAndInit();
    }

    private void importProfile(String title, String code, String json) {
        try {
            // dane są od innego gracza, więc sprawdzamy je przed zapisem
            Profile p = new Gson().fromJson(json, Profile.class);
            if (p.visuals.opt == null) p.visuals.opt = new java.util.HashMap<>();
            p.visuals.opt.values().removeIf(v -> v == null);
            p.min = Math.max(0, Math.min(100, p.min));
            p.max = Math.max(p.min, Math.min(100, p.max));
            p.code = code;
            write(title, p);
            status = "§aDodano: " + title + " (kliknij Wczytaj)";
            adding = false;
            codeField.setText("");
        } catch (Exception e) {
            status = "§cTen config jest uszkodzony";
        }
    }

    /** Przebudowuje ekran po odpowiedzi z sieci, o ile nadal jest otwarty. */
    private void refresh() {
        if (client.currentScreen == this) clearAndInit();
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
        String typedCode = codeField == null ? "" : codeField.getText();
        codeField = new TextFieldWidget(textRenderer, x, y, 200, 20, Text.literal("Kod"));
        if (ConfigShare.ready()) {
            codeField.setMaxLength(10);
            codeField.setTextPredicate(t -> t.matches("[0-9]*"));
            codeField.setPlaceholder(Text.literal("§8Wpisz 10-cyfrowy kod"));
        } else {
            codeField.setMaxLength(32500); // tyle mieści schowek gry
            codeField.setPlaceholder(Text.literal("§8Wklej tu kod (Ctrl+V)"));
        }
        codeField.setText(typedCode);
        if (adding) {
            addDrawableChild(codeField);
            button(x + 206, y, 74, "§aDodaj", () -> {
                if (!busy) addByCode();
            });
        } else {
            addDrawableChild(name);
            button(x + 206, y, 74, "§aStwórz", this::create);
        }

        List<String> configs = list();
        scroll = Math.max(0, Math.min(scroll, configs.size() - ROWS));
        for (int i = 0; i < ROWS && scroll + i < configs.size(); i++) {
            String config = configs.get(scroll + i);
            int row = y + 30 + i * 24;
            button(x, row, 108, textRenderer.trimToWidth(config, 100), () -> {
                if (!busy) share(config);
                clearAndInit();
            });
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
        int bottom = top() + PANEL_H - 28;
        button(x, bottom, 90, adding ? "Anuluj" : "§bDodaj config", () -> {
            adding = !adding;
            status = "";
            shownCode = null;
            clearAndInit();
        });
        button(left() + 105, bottom, 90, "« Wróć", this::close);
        if (shownCode != null) {
            button(left() + 200, bottom, 90, "Kopiuj kod", () -> {
                client.keyboard.setClipboard(shownCode);
                status = "§aSkopiowano: " + shownCode;
            });
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        scroll -= (int) Math.signum(vertical);
        clearAndInit();
        return true;
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        SpaceUi.background(ctx, width, height, PANEL_W, PANEL_H);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, top() + 14, 0xFFC4B5FD);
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
