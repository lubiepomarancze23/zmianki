package pl.zmianki.mixin;

import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.zmianki.Visuals;

@Mixin(ClientWorld.class)
public class SkyMixin {
    @Inject(method = "getSkyColor", at = @At("HEAD"), cancellable = true, require = 0)
    private void zmianki$sky(Vec3d camera, float tickDelta, CallbackInfoReturnable<Integer> cir) {
        Integer color = Visuals.skyColor();
        if (color != null) cir.setReturnValue(color);
    }
}
