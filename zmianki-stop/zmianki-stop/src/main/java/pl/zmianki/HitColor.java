package pl.zmianki;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import pl.zmianki.mixin.OverlayAccessor;

/** Kolor, którym podświetla się uderzona postać. Zmienia górną połowę tekstury nakładki. */
final class HitColor {
    private static final int VANILLA = 0xB2FF0000;
    private static int applied = VANILLA;

    private HitColor() {}

    static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(HitColor::tick);
    }

    private static void tick(MinecraftClient client) {
        int wanted = VANILLA;
        if (Visuals.on("hitcolor")) {
            // im mniejsza alfa, tym mocniejszy kolor
            float power = Visuals.scale("hitcolorpower") - 0.5f; // suwak: 0 słabo, 1 mocno
            int alpha = Math.round(0xC8 - power * (0xC8 - 0x18));
            wanted = alpha << 24 | Visuals.color("hitcolor.color", 0);
        }
        if (wanted == applied) return;
        NativeImageBackedTexture texture = ((OverlayAccessor) client.gameRenderer.getOverlayTexture()).zmianki$texture();
        NativeImage image = texture.getImage();
        if (image == null) return;
        for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 16; x++) image.setColorArgb(x, y, wanted);
        }
        texture.upload();
        applied = wanted;
    }
}
