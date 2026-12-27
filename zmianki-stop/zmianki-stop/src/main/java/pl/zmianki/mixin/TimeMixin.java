package pl.zmianki.mixin;

import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.zmianki.Visuals;

@Mixin(ClientWorld.Properties.class)
public class TimeMixin {
    @Inject(method = "getTimeOfDay", at = @At("HEAD"), cancellable = true, require = 0)
    private void zmianki$time(CallbackInfoReturnable<Long> cir) {
        Long time = Visuals.time();
        if (time != null) cir.setReturnValue(time);
    }
}
