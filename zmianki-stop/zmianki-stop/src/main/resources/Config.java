package pl.zmianki;

import com.google.gson.Gson;
import net.fabricmc.loader.api.FabricLoader;
import java.nio.file.Files;
import java.nio.file.Path;

public class Config {
    public double min = 20;
    public double max = 100;
    public String title = "";
    public int slot = -1;
    public boolean enabled = true;
    public boolean hud = true;
    public boolean stars = true;
    public boolean sounds = true;

    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("zmianki.json");
    public static Config INSTANCE = load();

    private static Config load() {
        try {
            Config c = new Gson().fromJson(Files.readString(FILE), Config.class);
            return c != null ? c : new Config();
        } catch (Exception e) {
            return new Config();
        }
    }

    public void save() {
        try {
            Files.writeString(FILE, new Gson().toJson(this));
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
