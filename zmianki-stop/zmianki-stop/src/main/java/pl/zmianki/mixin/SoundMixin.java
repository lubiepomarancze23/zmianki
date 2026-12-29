package pl.zmianki.mixin;

import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.SoundManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.zmianki.Effects;

@Mixin(SoundManager.class)
public class SoundMixin {
    @Inject(method = "play(Lnet/minecraft/client/sound/SoundInstance;)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void zmianki$mute(SoundInstance sound, CallbackInfo ci) {
        if (Effects.muted(sound.getId())) ci.cancel();
    }
}
