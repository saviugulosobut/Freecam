package io.github.saviugulosobut.freecam.container;

import io.github.saviugulosobut.freecam.FreecamClient;
import io.github.saviugulosobut.freecam.config.FreecamConfig;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Rastreia chunks carregados e refaz a lista de containers em intervalos (nunca por quadro). */
public final class ContainerCache {
    private static final int MAX_RAYCASTS = 128;

    private final Map<Long, LevelChunk> chunks = new HashMap<>();
    private final BlockScanner blocks = new BlockScanner();
    private List<ContainerEntry> entries = List.of();
    private int ticks;

    public void register() {
        ClientChunkEvents.CHUNK_LOAD.register((level, chunk) -> chunks.put(chunk.getPos().toLong(), chunk));
        ClientChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> chunks.remove(chunk.getPos().toLong(), chunk));
    }

    /** Lista imutável, ordenada da mais próxima à mais distante no momento da varredura. */
    public List<ContainerEntry> entries() {
        return entries;
    }

    public void clear() {
        chunks.clear();
        blocks.clear();
        entries = List.of();
    }

    public void tick(Minecraft client) {
        FreecamConfig config = FreecamClient.config();
        ClientLevel level = client.level;
        if (level == null || client.player == null || !(config.espEnabled || config.radarEnabled)) {
            entries = List.of();
            blocks.clear();
            ticks = 0;
            return;
        }
        Vec3 eye = client.gameRenderer.getMainCamera().getPosition();
        int range = Math.max(config.espEnabled ? config.espMaxDistance : 0,
                config.radarEnabled ? config.radarMaxDistance : 0);
        double rangeSq = (double) range * range;

        int blockIndex = ContainerType.BLOCK.ordinal();
        boolean wantsBlocks = (config.espEnabled && config.espCategories[blockIndex])
                || (config.radarEnabled && config.radarCategories[blockIndex]);
        if (wantsBlocks) {
            blocks.tick(level, chunks, config, eye, range);
        } else {
            blocks.clear();
        }
        // A primeira varredura acontece logo após ligar; depois, a cada intervalo.
        if (ticks++ % config.scanInterval != 0) {
            return;
        }
        chunks.values().removeIf(chunk -> chunk.getLevel() != level);

        List<ContainerEntry> found = new ArrayList<>();
        for (LevelChunk chunk : chunks.values()) {
            double dx = Math.max(0, Math.max(chunk.getPos().getMinBlockX() - eye.x, eye.x - chunk.getPos().getMaxBlockX() - 1));
            double dz = Math.max(0, Math.max(chunk.getPos().getMinBlockZ() - eye.z, eye.z - chunk.getPos().getMaxBlockZ() - 1));
            if (dx * dx + dz * dz > rangeSq) {
                continue;
            }
            for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
                if (!blockEntity.isRemoved() && blockEntity.getBlockPos().distToCenterSqr(eye) <= rangeSq) {
                    add(found, ContainerDetector.detect(level, blockEntity), config);
                }
            }
        }
        for (Entity entity : level.entitiesForRendering()) {
            if (entity.distanceToSqr(eye) <= rangeSq) {
                add(found, ContainerDetector.detect(entity), config);
            }
        }
        Comparator<ContainerEntry> byDistance = Comparator.comparingDouble(e -> e.box().getCenter().distanceToSqr(eye));
        found.sort(byDistance);
        if (found.size() > config.maxContainers) {
            found.subList(config.maxContainers, found.size()).clear();
        }
        // Blocos têm limite próprio, para não esconder os containers.
        if (wantsBlocks) {
            found.addAll(blocks.nearest(eye, range, config.maxContainers));
            found.sort(byDistance);
        }
        if (config.espEnabled && !config.throughWalls) {
            updateVisibility(client, level, eye, found);
        }
        entries = List.copyOf(found);
    }

    private static void add(List<ContainerEntry> list, ContainerEntry entry, FreecamConfig config) {
        if (entry == null) {
            return;
        }
        int i = entry.type().ordinal();
        if (config.espCategories[i] || config.radarCategories[i]) {
            list.add(entry);
        }
    }

    private static void updateVisibility(Minecraft client, ClientLevel level, Vec3 eye, List<ContainerEntry> list) {
        for (int i = 0; i < list.size(); i++) {
            ContainerEntry e = list.get(i);
            boolean visible = false;
            if (i < MAX_RAYCASTS) {
                BlockHitResult hit = level.clip(new ClipContext(eye, e.box().getCenter(),
                        ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, client.player));
                visible = hit.getType() == HitResult.Type.MISS || e.box().inflate(0.1).contains(hit.getLocation());
            }
            list.set(i, new ContainerEntry(e.type(), e.name(), e.box(), visible));
        }
    }
}
