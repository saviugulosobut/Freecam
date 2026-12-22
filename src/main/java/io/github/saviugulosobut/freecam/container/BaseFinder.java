package io.github.saviugulosobut.freecam.container;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.*;

import java.util.HashSet;
import java.util.Set;

/** Avisa no chat quando um chunk carregado tem muitos blocos típicos de base. */
public final class BaseFinder {
    private static final int INTERVAL_TICKS = 100;
    private static final int MIN_SCORE = 8;

    private final Set<ChunkPos> reported = new HashSet<>();
    private ClientLevel level;
    private int ticks;

    public void tick(Minecraft client) {
        if (client.level == null || client.player == null) {
            level = null;
            reported.clear();
            return;
        }
        if (client.level != level) {
            level = client.level;
            reported.clear();
        }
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
        client.player.displayClientMessage(Component.literal(String.format(
                "§6[Base?] §fX %d  Y %d  Z %d §7(pontos: %d)",
                best.getX(), best.getY(), best.getZ(), score)), false);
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
