package io.github.saviugulosobut.freecam.mixin;

import io.github.saviugulosobut.freecam.skin.SkinChanger;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayer.class)
public abstract class PlayerSkinMixin {
    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void freecampro$localSkin(CallbackInfoReturnable<PlayerSkin> cir) {
        if ((Object) this instanceof LocalPlayer) {
            cir.setReturnValue(SkinChanger.replace(cir.getReturnValue()));
        }
    }
}
