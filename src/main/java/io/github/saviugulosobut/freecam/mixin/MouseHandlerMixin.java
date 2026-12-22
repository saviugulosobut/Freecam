package io.github.saviugulosobut.freecam.mixin;

import io.github.saviugulosobut.freecam.FreecamClient;
import io.github.saviugulosobut.freecam.freecam.FreecamController;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
    @Redirect(method = "turnPlayer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"))
    private void freecampro$turn(LocalPlayer player, double yaw, double pitch) {
        FreecamController freecam = FreecamClient.freecam();
        if (freecam.isActive() && !freecam.isControllingPlayer()) {
            freecam.look(yaw, pitch);
        } else {
            player.turn(yaw, pitch);
        }
    }

    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void freecampro$scroll(long window, double xOffset, double yOffset, CallbackInfo ci) {
        Minecraft client = Minecraft.getInstance();
        FreecamController freecam = FreecamClient.freecam();
        if (window == client.getWindow().getWindow() && client.screen == null && client.getOverlay() == null
                && freecam.isActive() && !freecam.isControllingPlayer()
                && FreecamClient.config().scrollChangesSpeed && yOffset != 0) {
            freecam.adjustSpeed(client, Math.signum(yOffset));
            ci.cancel();
        }
    }
}
