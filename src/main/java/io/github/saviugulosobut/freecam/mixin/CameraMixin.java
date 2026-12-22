package io.github.saviugulosobut.freecam.mixin;

import io.github.saviugulosobut.freecam.FreecamClient;
import io.github.saviugulosobut.freecam.freecam.FreecamController;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    private boolean detached;

    @Shadow
    protected abstract void setPosition(Vec3 position);

    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Inject(method = "setup", at = @At("TAIL"))
    private void freecampro$apply(CallbackInfo ci) {
        FreecamController freecam = FreecamClient.freecam();
        if (!freecam.isActive()) {
            return;
        }
        freecam.updateMovement(Minecraft.getInstance());
        setRotation(freecam.yaw(), freecam.pitch());
        setPosition(freecam.position());
        // "detached" faz o próprio personagem ser renderizado.
        detached = true;
    }
}
