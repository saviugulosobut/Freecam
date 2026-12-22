package io.github.saviugulosobut.freecam.mixin;

import io.github.saviugulosobut.freecam.FreecamClient;
import io.github.saviugulosobut.freecam.freecam.FreecamController;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.KeyboardInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin {
    @Inject(method = "tick", at = @At("TAIL"))
    private void freecampro$freezePlayer(CallbackInfo ci) {
        FreecamController freecam = FreecamClient.freecam();
        if (!freecam.isActive() || freecam.isControllingPlayer()) {
            return;
        }
        Input input = (Input) (Object) this;
        input.up = false;
        input.down = false;
        input.left = false;
        input.right = false;
        input.jumping = false;
        input.forwardImpulse = 0;
        input.leftImpulse = 0;
        // Mantém o agachamento de quando o Freecam foi ligado (evita cair de bordas).
        input.shiftKeyDown = freecam.holdSneak();
    }
}
