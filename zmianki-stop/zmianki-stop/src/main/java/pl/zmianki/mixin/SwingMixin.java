package pl.zmianki.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import pl.zmianki.Extras;

@Mixin(LivingEntity.class)
public class SwingMixin {
    @Inject(method = "getHandSwingDuration", at = @At("HEAD"), cancellable = true, require = 0)
    private void zmianki$swing(CallbackInfoReturnable<Integer> cir) {
        int duration = Extras.swingDuration();
        if (duration > 0 && (Object) this == MinecraftClient.getInstance().player) cir.setReturnValue(duration);
    }
}
