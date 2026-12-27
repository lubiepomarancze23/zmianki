package pl.zmianki;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import pl.zmianki.mixin.SlotAccessor;

public class ZmiankiMod implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        Visuals.init();
        KeyBinding key = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.zmianki.open", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_J, "category.zmianki"));
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registry) -> {
            var root = ClientCommandManager.literal("sharkvisuals");
            for (String name : new String[]{"goast", "ghost"}) {
                root.then(ClientCommandManager.literal(name).executes(context -> {
                    Effects.fakeOn = !Effects.fakeOn; // drugie wpisanie usuwa FakePlayera
                    context.getSource().sendFeedback(Text.literal(
                            Effects.fakeOn ? "§bFakePlayer włączony" : "§7FakePlayer wyłączony"));
                    return 1;
                }));
            }
            dispatcher.register(root);
        });
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (!(screen instanceof HandledScreen<?> hs)) return;
            ScreenEvents.afterRender(screen).register((s, ctx, mx, my, delta) -> {
                if (client.player == null) return;
                var sword = Guard.findSword(client.player);
                Double p = sword.isIn(net.minecraft.registry.tag.ItemTags.SWORDS) ? Guard.percent(sword) : null;
                String button = Config.INSTANCE.slot < 0 ? "§cnie wybrany (K)"
                        : Guard.isZmianki(hs) ? "§aOK" : "§cinne okno (K)";
                String state = !Config.INSTANCE.enabled ? "§cWYŁĄCZONA" : Guard.inRange(p) ? "§a§lSTOP" : "§elosuj";
                ctx.fill(4, 4, 190, 40, 0xC0000000);
                ctx.drawTextWithShadow(client.textRenderer, "Przycisk: " + button, 8, 8, 0xFFFFFF);
                ctx.drawTextWithShadow(client.textRenderer, "Odczyt: " + (p == null ? "brak" : p + "%")
                        + "  Zakres: " + (int) Config.INSTANCE.min + "-" + (int) Config.INSTANCE.max, 8, 18, 0xFFFFFF);
                ctx.drawTextWithShadow(client.textRenderer, "Blokada: " + state, 8, 28, 0xFFFFFF);
            });
            ScreenKeyboardEvents.afterKeyPress(screen).register((s, code, scan, mods) -> {
                if (code == GLFW.GLFW_KEY_K && client.player != null)
                    Guard.mark(hs, ((SlotAccessor) hs).zmianki$focused(), client.player);
            });
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (key.wasPressed()) client.setScreen(new SpaceMenuScreen());
        });
    }
}
