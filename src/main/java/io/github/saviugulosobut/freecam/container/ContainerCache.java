package io.github.saviugulosobut.freecam.container;

import io.github.saviugulosobut.freecam.FreecamClient;
import io.github.saviugulosobut.freecam.config.FreecamConfig;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Rastreia chunks carregados e refaz a lista de containers em intervalos (nunca por quadro). */
public final class ContainerCache {
    private static final int MAX_RAYCASTS = 128;
    /** Mínimo de containers desenhados; com limite baixo os mais distantes somem. */
    private static final int MIN_CONTAINER_LIMIT = 2048;
    /** Chunks em que um bloco escolhido mudou e que precisam ser varridos de novo. */
    private static final Set<Long> CHANGED = new HashSet<>();

    private final Map<Long, LevelChunk> chunks = new HashMap<>();
    /** Último estado visto de cada chunk; continua valendo depois que ele descarrega. */
    private final Map<Long, List<ContainerEntry>> memory = new HashMap<>();
    private final BlockScanner blocks = new BlockScanner();
    private List<ContainerEntry> entries = List.of();
    private ClientLevel memoryLevel;
    private int ticks;

    public static void blockChanged(long chunkKey, Block before, Block after) {
        List<String> selected = FreecamClient.config().customBlocks;
        if (selected.contains(BuiltInRegistries.BLOCK.getKey(before).toString())
                || selected.contains(BuiltInRegistries.BLOCK.getKey(after).toString())) {
            CHANGED.add(chunkKey);
        }
    }

    public void register() {
        ClientChunkEvents.CHUNK_LOAD.register((level, chunk) -> {
            long key = chunk.getPos().toLong();
            chunks.put(key, chunk);
            blocks.chunkLoaded(key);
        });
        ClientChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> chunks.remove(chunk.getPos().toLong(), chunk));
    }

    /** Lista imutável, ordenada da mais próxima à mais distante no momento da varredura. */
    public List<ContainerEntry> entries() {
        return entries;
    }

    public void clear() {
        CHANGED.clear();
        chunks.clear();
        memory.clear();
        memoryLevel = null;
        blocks.clear();
        entries = List.of();
    }

    public void tick(Minecraft client) {
        FreecamConfig config = FreecamClient.config();
        ClientLevel level = client.level;
        if (level == null || client.player == null || !(config.espEnabled || config.radarEnabled)) {
            // A memória fica: desligar e ligar o ESP não apaga o que já foi visto.
            entries = List.of();
            ticks = 0;
            return;
        }
        if (level != memoryLevel) {
            memory.clear();
            memoryLevel = level;
        }
        Vec3 eye = client.gameRenderer.getMainCamera().getPosition();
        int range = Math.max(config.espEnabled ? config.espMaxDistance : 0,
                config.radarEnabled ? config.radarMaxDistance : 0);
        double rangeSq = (double) range * range;

        int blockIndex = ContainerType.BLOCK.ordinal();
        boolean wantsBlocks = (config.espEnabled && config.espCategories[blockIndex])
                || (config.radarEnabled && config.radarCategories[blockIndex]);
        if (wantsBlocks) {
            CHANGED.forEach(blocks::chunkLoaded);
            CHANGED.clear();
            blocks.tick(level, chunks, config, eye, range);
        }
        // A primeira varredura acontece logo após ligar; depois, a cada intervalo.
        if (ticks++ % config.scanInterval != 0) {
            return;
        }
        chunks.values().removeIf(chunk -> chunk.getLevel() != level);
        memory.keySet().removeIf(key -> BlockScanner.tooFar(key, eye));

        for (Map.Entry<Long, LevelChunk> loaded : chunks.entrySet()) {
            List<ContainerEntry> seen = new ArrayList<>();
            for (BlockEntity blockEntity : loaded.getValue().getBlockEntities().values()) {
                if (!blockEntity.isRemoved()) {
                    ContainerEntry entry = ContainerDetector.detect(level, blockEntity);
                    if (entry != null) {
                        seen.add(entry);
                    }
                }
            }
            memory.put(loaded.getKey(), seen);
        }

        List<ContainerEntry> found = new ArrayList<>();
        for (List<ContainerEntry> chunkEntries : memory.values()) {
            for (ContainerEntry entry : chunkEntries) {
                if (entry.box().getCenter().distanceToSqr(eye) <= rangeSq) {
                    add(found, entry, config);
                }
            }
        }
        // Entidades se movem, então não entram na memória.
        for (Entity entity : level.entitiesForRendering()) {
            if (entity.distanceToSqr(eye) <= rangeSq) {
                add(found, ContainerDetector.detect(entity), config);
            }
        }
        Comparator<ContainerEntry> byDistance = Comparator.comparingDouble(e -> e.box().getCenter().distanceToSqr(eye));
        found.sort(byDistance);
        int limit = Math.max(config.maxContainers, MIN_CONTAINER_LIMIT);
        if (found.size() > limit) {
            found.subList(limit, found.size()).clear();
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
