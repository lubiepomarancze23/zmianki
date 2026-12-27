package pl.zmianki.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import pl.zmianki.Extras;

@Mixin(ClientPlayNetworkHandler.class)
public class TotemMixin {
    @Inject(method = "onEntityStatus", at = @At("TAIL"), require = 0)
    private void zmianki$totem(EntityStatusS2CPacket packet, CallbackInfo ci) {
        var world = MinecraftClient.getInstance().world;
        if (packet.getStatus() != 35 || world == null) return;
        var entity = packet.getEntity(world);
        if (entity != null) Extras.totem(entity);
    }
}
