package io.github.saviugulosobut.freecam.container;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Notifica na tela quando acha uma possível base e guia o jogador até ela. */
public final class BaseFinder {
    private static final int INTERVAL_TICKS = 100;
    private static final int MIN_SCORE = 8;
    private static final double REACHED = 8;

    private final Set<ChunkPos> reported = new HashSet<>();
    private final List<BlockPos> targets = new ArrayList<>();
    private ClientLevel level;
    private int ticks;

    public void tick(Minecraft client) {
        if (client.level == null || client.player == null) {
            level = null;
            reported.clear();
            targets.clear();
            return;
        }
        if (client.level != level) {
            level = client.level;
            reported.clear();
            targets.clear();
        }
        // Remove as bases que o jogador já alcançou.
        targets.removeIf(t -> Vec3.atCenterOf(t).distanceTo(client.player.position()) < REACHED);
        if (++ticks < INTERVAL_TICKS) {
            return;
        }
        ticks = 0;

        ChunkPos center = client.player.chunkPosition();
        int radius = client.options.getEffectiveRenderDistance();
        for (int x = center.x - radius; x <= center.x + radius; x++) {
            for (int z = center.z - radius; z <= center.z + radius; z++) {
                if (level.hasChunk(x, z)) {
                    check(client, x, z);
                }
            }
        }
    }

    /** Guia no topo da tela para a base mais próxima. */
    public void render(Minecraft client, GuiGraphics graphics) {
        if (targets.isEmpty() || client.level != level) {
            return;
        }
        Camera camera = client.gameRenderer.getMainCamera();
        Vec3 eye = camera.getPosition();
        Vec3 target = targets.stream()
                .map(Vec3::atCenterOf)
                .min(Comparator.comparingDouble(t -> t.distanceToSqr(eye)))
                .get();

        double dx = target.x - eye.x;
        double dz = target.z - eye.z;
        int distance = (int) Math.round(Math.sqrt(dx * dx + dz * dz));
        int height = (int) Math.round(target.y - eye.y);
        float angle = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-dx, dz)) - camera.getYRot());

        String direction;
        if (distance < 4) {
            direction = "AQUI";
        } else if (Math.abs(angle) <= 20) {
            direction = "SIGA EM FRENTE";
        } else if (Math.abs(angle) >= 150) {
            direction = "ATRÁS DE VOCÊ";
        } else {
            direction = angle > 0 ? "VIRE À DIREITA >>" : "<< VIRE À ESQUERDA";
        }
        String vertical = height < -3 ? "  (desça " + -height + ")"
                : height > 3 ? "  (suba " + height + ")" : "";

        graphics.drawCenteredString(client.font,
                "Base? " + direction + "  " + distance + "m" + vertical,
                graphics.guiWidth() / 2, 16, 0xFFFFAA00);
    }

    private void check(Minecraft client, int x, int z) {
        int score = 0;
        BlockPos best = null;
        int bestWeight = 0;
        for (BlockEntity be : level.getChunk(x, z).getBlockEntities().values()) {
            int weight = weight(be);
            score += weight;
            if (weight > bestWeight) {
                bestWeight = weight;
                best = be.getBlockPos();
            }
        }
        if (score < MIN_SCORE || best == null) {
            return;
        }
        ChunkPos pos = new ChunkPos(x, z);
        // Evita vários avisos para a mesma base.
        for (ChunkPos old : reported) {
            if (old.getChessboardDistance(pos) <= 3) {
                return;
            }
        }
        reported.add(pos);
        targets.add(best.immutable());
        SystemToast.add(client.getToasts(), SystemToast.SystemToastId.PERIODIC_NOTIFICATION,
                Component.literal("Possível base!"),
                Component.literal("Siga o guia no topo da tela"));
    }

    private static int weight(BlockEntity be) {
        if (be instanceof ShulkerBoxBlockEntity || be instanceof BeaconBlockEntity) {
            return 5;
        }
        if (be instanceof EnderChestBlockEntity || be instanceof EnchantingTableBlockEntity) {
            return 4;
        }
        if (be instanceof HopperBlockEntity || be instanceof BrewingStandBlockEntity) {
            return 2;
        }
        if (be instanceof BedBlockEntity || be instanceof SignBlockEntity
                || be instanceof AbstractFurnaceBlockEntity) {
            return 2;
        }
        if (be instanceof ChestBlockEntity || be instanceof BarrelBlockEntity) {
            return 1;
        }
        return 0;
    }
}
