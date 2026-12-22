package io.github.saviugulosobut.freecam.mixin;

import io.github.saviugulosobut.freecam.FreecamClient;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    /** Oculta a mão e as sobreposições do personagem (fogo, água, bloco). */
    @Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
    private void freecampro$hideHand(CallbackInfo ci) {
        if (FreecamClient.freecam().isActive()) {
            ci.cancel();
        }
    }
}
