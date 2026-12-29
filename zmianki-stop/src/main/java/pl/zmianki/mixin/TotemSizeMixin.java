package pl.zmianki.mixin;

import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import pl.zmianki.Extras;

/** Rozmiar animacji totemu na środku ekranu. */
@Mixin(GameRenderer.class)
public class TotemSizeMixin {
    @ModifyArg(method = "renderFloatingItem", index = 0, require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack;scale(FFF)V"))
    private float zmianki$totemX(float x) {
        return x * Extras.totemScale();
    }

    @ModifyArg(method = "renderFloatingItem", index = 1, require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack;scale(FFF)V"))
    private float zmianki$totemY(float y) {
        return y * Extras.totemScale();
    }

    @ModifyArg(method = "renderFloatingItem", index = 2, require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack;scale(FFF)V"))
    private float zmianki$totemZ(float z) {
        return z * Extras.totemScale();
    }

    @ModifyArg(method = "renderFloatingItem", index = 0, require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack;translate(FFF)V"))
    private float zmianki$enterX(float v) {
        return v + Extras.totemX();
    }

    @ModifyArg(method = "renderFloatingItem", index = 1, require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack;translate(FFF)V"))
    private float zmianki$enterY(float v) {
        return v + Extras.totemY();
    }
}
