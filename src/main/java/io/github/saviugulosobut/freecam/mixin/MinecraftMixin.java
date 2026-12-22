package io.github.saviugulosobut.freecam.mixin;

import io.github.saviugulosobut.freecam.FreecamClient;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Impede o personagem de atacar/usar blocos enquanto a câmera está livre. */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void freecampro$attack(CallbackInfoReturnable<Boolean> cir) {
        if (freecampro$blocked()) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void freecampro$continueAttack(CallbackInfo ci) {
        if (freecampro$blocked()) {
            ci.cancel();
        }
    }

    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void freecampro$use(CallbackInfo ci) {
        if (freecampro$blocked()) {
            ci.cancel();
        }
    }

    @Inject(method = "pickBlock", at = @At("HEAD"), cancellable = true)
    private void freecampro$pick(CallbackInfo ci) {
        if (freecampro$blocked()) {
            ci.cancel();
        }
    }

    private static boolean freecampro$blocked() {
        return FreecamClient.freecam().isActive() && !FreecamClient.freecam().isControllingPlayer();
    }
}
