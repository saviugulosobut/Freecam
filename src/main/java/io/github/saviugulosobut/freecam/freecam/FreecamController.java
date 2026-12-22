package io.github.saviugulosobut.freecam.freecam;

import io.github.saviugulosobut.freecam.FreecamClient;
import io.github.saviugulosobut.freecam.config.FreecamConfig;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Estado da câmera livre. O personagem nunca é movido nem substituído: apenas a câmera
 * é reposicionada, então desativar restaura a visão original imediatamente.
 */
public final class FreecamController {
    private boolean active;
    private boolean controllingPlayer;
    private boolean holdSneak;
    private Vec3 position = Vec3.ZERO;
    private Vec3 velocity = Vec3.ZERO;
    private float yaw;
    private float pitch;
    private long lastFrame;
    private ClientLevel level;
    private LocalPlayer player;
    private CameraType previousCameraType;
    private boolean previousSmartCull;

    public boolean isActive() {
        return active;
    }

    public boolean isControllingPlayer() {
        return controllingPlayer;
    }

    public boolean holdSneak() {
        return holdSneak;
    }

    public Vec3 position() {
        return position;
    }

    public float yaw() {
        return yaw;
    }

    public float pitch() {
        return pitch;
    }

    public void toggle(Minecraft client) {
        if (active) {
            disable(client);
        } else {
            enable(client);
        }
    }

    public void enable(Minecraft client) {
        if (active || client.player == null || client.level == null || !client.player.isAlive()) {
            return;
        }
        player = client.player;
        level = client.level;
        position = player.getEyePosition();
        velocity = Vec3.ZERO;
        yaw = player.getYRot();
        pitch = player.getXRot();
        holdSneak = player.isShiftKeyDown();
        controllingPlayer = false;
        lastFrame = System.nanoTime();
        previousCameraType = client.options.getCameraType();
        client.options.setCameraType(CameraType.FIRST_PERSON);
        previousSmartCull = client.smartCull;
        client.smartCull = false;
        // Mudar smartCull não recalcula o que já foi descartado; redesenha tudo.
        client.levelRenderer.allChanged();
        active = true;
        message(client, "Freecam ativado");
    }

    public void disable(Minecraft client) {
        if (!active) {
            return;
        }
        active = false;
        controllingPlayer = false;
        velocity = Vec3.ZERO;
        client.options.setCameraType(previousCameraType);
        client.smartCull = previousSmartCull;
        // Na troca de mundo o próprio jogo já redesenha.
        if (client.level != null && client.level == level) {
            client.levelRenderer.allChanged();
        }
        level = null;
        player = null;
        message(client, "Freecam desativado");
    }

    public void toggleControlPlayer(Minecraft client) {
        if (!active) {
            return;
        }
        controllingPlayer = !controllingPlayer;
        velocity = Vec3.ZERO;
        message(client, controllingPlayer ? "Controlando o personagem" : "Controlando a câmera");
    }

    /** Desativa em morte, respawn, troca de mundo/dimensão, desconexão ou dano. */
    public void tick(Minecraft client) {
        if (!active) {
            return;
        }
        boolean invalid = client.level != level || client.player != player
                || player == null || !player.isAlive();
        boolean damaged = !invalid && FreecamClient.config().disableOnDamage && player.hurtTime > 0;
        if (invalid || damaged) {
            disable(client);
        }
    }

    public void look(double deltaYaw, double deltaPitch) {
        double sensitivity = FreecamClient.config().sensitivity * 0.15;
        yaw += (float) (deltaYaw * sensitivity);
        pitch = Mth.clamp(pitch + (float) (deltaPitch * sensitivity), -90f, 90f);
    }

    public void adjustSpeed(Minecraft client, double scroll) {
        FreecamConfig config = FreecamClient.config();
        config.speed = Mth.clamp(config.speed * Math.pow(1.15, scroll), 1.0, 100.0);
        message(client, String.format("Velocidade: %.1f blocos/s", config.speed));
        FreecamClient.saveConfig();
    }

    /** Chamado uma vez por quadro, antes de posicionar a câmera. */
    public void updateMovement(Minecraft client) {
        long now = System.nanoTime();
        double seconds = Math.min((now - lastFrame) / 1.0e9, 0.1);
        lastFrame = now;
        if (!active || client.isPaused()) {
            return;
        }
        if (client.screen != null || controllingPlayer) {
            velocity = Vec3.ZERO;
            return;
        }
        FreecamConfig config = FreecamClient.config();
        Options o = client.options;
        double forward = axis(o.keyUp.isDown(), o.keyDown.isDown());
        double left = axis(o.keyLeft.isDown(), o.keyRight.isDown());
        double up = axis(o.keyJump.isDown(), o.keyShift.isDown());
        double[] d = MovementMath.direction(forward, left, up, yaw);

        double speed = config.speed;
        if (o.keySprint.isDown()) {
            speed *= config.boostMultiplier;
        }
        if (FreecamClient.keys().slow.isDown()) {
            speed *= config.slowMultiplier;
        }
        Vec3 target = new Vec3(d[0] * speed, d[1] * speed * config.verticalSpeed, d[2] * speed);
        velocity = config.acceleration
                ? velocity.lerp(target, MovementMath.smoothing(config.accelerationRate, seconds))
                : target;
        position = position.add(velocity.scale(seconds));
    }

    private static double axis(boolean positive, boolean negative) {
        return (positive ? 1 : 0) - (negative ? 1 : 0);
    }

    private static void message(Minecraft client, String text) {
        if (client.player != null) {
            client.player.displayClientMessage(Component.literal(text), true);
        }
    }
}
