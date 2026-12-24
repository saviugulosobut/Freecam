package io.github.saviugulosobut.freecam.container;

import io.github.saviugulosobut.freecam.config.FreecamConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;

/** Procura os blocos escolhidos aos poucos, com orçamento por tick para não travar o jogo. */
final class BlockScanner {
    private static final int SECTIONS_PER_TICK = 64;
    private static final int CHUNKS_PER_TICK = 128;
    private static final long NANOS_PER_TICK = 3_000_000L;
    private static final int MAX_PER_CHUNK = 4096;
    /** Mínimo de caixas desenhadas; com limite baixo as mais distantes ficam piscando. */
    private static final int MIN_BLOCK_LIMIT = 4096;
    /** Evita uma caixa gigante quando o bloco escolhido é muito comum. */
    private static final int MAX_VEIN = 64;
    /** Chunks além desta distância são esquecidos, para a memória não crescer sem fim. */
    private static final double FORGET_DISTANCE = 1024;

    private final Map<Long, List<ContainerEntry>> results = new HashMap<>();
    private final ArrayDeque<Long> queue = new ArrayDeque<>();
    /** Chunks recém-carregados, varridos antes dos outros. */
    private final Set<Long> fresh = new LinkedHashSet<>();
    private final Set<Block> targets = new HashSet<>();
    private List<String> selected = List.of();
    private Level lastLevel;

    static boolean tooFar(long key, Vec3 eye) {
        double dx = ChunkPos.getX(key) * 16 + 8 - eye.x;
        double dz = ChunkPos.getZ(key) * 16 + 8 - eye.z;
        return dx * dx + dz * dz > FORGET_DISTANCE * FORGET_DISTANCE;
    }

    void chunkLoaded(long key) {
        fresh.add(key);
    }

    void clear() {
        results.clear();
        queue.clear();
        fresh.clear();
        targets.clear();
        selected = List.of();
        lastLevel = null;
    }

    void tick(Level level, Map<Long, LevelChunk> chunks, FreecamConfig config, Vec3 eye, double range) {
        if (level != lastLevel || !selected.equals(config.customBlocks)) {
            clear();
            lastLevel = level;
            selected = List.copyOf(config.customBlocks);
            for (String id : selected) {
                ResourceLocation key = ResourceLocation.tryParse(id);
                if (key != null) {
                    BuiltInRegistries.BLOCK.getOptional(key).ifPresent(targets::add);
                }
            }
        }
        if (targets.isEmpty()) {
            fresh.clear();
            return;
        }
        if (queue.isEmpty()) {
            results.keySet().removeIf(key -> tooFar(key, eye));
            chunks.values().stream()
                    .filter(chunk -> distanceSq(chunk, eye) <= range * range)
                    .sorted(Comparator.comparingDouble(chunk -> distanceSq(chunk, eye)))
                    .forEach(chunk -> queue.add(chunk.getPos().toLong()));
        }
        long deadline = System.nanoTime() + NANOS_PER_TICK;
        int sections = 0;
        for (int i = 0; i < CHUNKS_PER_TICK && sections < SECTIONS_PER_TICK && System.nanoTime() < deadline; i++) {
            Long key = nextKey();
            if (key == null) {
                break;
            }
            LevelChunk chunk = chunks.get(key);
            if (chunk != null && chunk.getLevel() == level) {
                sections += scan(level, chunk, config, eye.y);
            }
        }
    }

    private Long nextKey() {
        Iterator<Long> iterator = fresh.iterator();
        if (iterator.hasNext()) {
            Long key = iterator.next();
            iterator.remove();
            return key;
        }
        return queue.poll();
    }

    /** Retorna quantas seções precisaram ser percorridas bloco a bloco. */
    private int scan(Level level, LevelChunk chunk, FreecamConfig config, double eyeY) {
        Map<BlockPos, Block> hits = new LinkedHashMap<>();
        LevelChunkSection[] sections = chunk.getSections();
        // Da altura da câmera para fora, para o limite por chunk não esconder o que está perto.
        int[] order = IntStream.range(0, sections.length)
                .boxed()
                .sorted(Comparator.comparingDouble(s -> Math.abs(
                        SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(s)) + 8 - eyeY)))
                .mapToInt(Integer::intValue)
                .toArray();
        int scanned = 0;
        for (int n = 0; n < order.length && hits.size() < MAX_PER_CHUNK; n++) {
            int index = order[n];
            LevelChunkSection section = sections[index];
            // A paleta descarta rapidamente seções sem nenhum dos blocos escolhidos.
            if (section.hasOnlyAir() || !section.maybeHas(state -> targets.contains(state.getBlock()))) {
                continue;
            }
            scanned++;
            int baseY = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(index));
            for (int i = 0; i < 4096 && hits.size() < MAX_PER_CHUNK; i++) {
                int x = i & 15;
                int z = (i >> 4) & 15;
                int y = i >> 8;
                BlockState state = section.getBlockState(x, y, z);
                if (!targets.contains(state.getBlock())) {
                    continue;
                }
                BlockPos pos = new BlockPos(chunk.getPos().getMinBlockX() + x, baseY + y,
                        chunk.getPos().getMinBlockZ() + z);
                if (!alreadyContainer(level, chunk, pos, state, config)) {
                    hits.put(pos, state.getBlock());
                }
            }
        }
        results.put(chunk.getPos().toLong(), groupVeins(hits));
        return scanned;
    }

    /** Junta blocos iguais que se tocam (inclusive na diagonal) em uma caixa só. */
    private static List<ContainerEntry> groupVeins(Map<BlockPos, Block> hits) {
        List<ContainerEntry> veins = new ArrayList<>();
        while (!hits.isEmpty()) {
            BlockPos start = hits.keySet().iterator().next();
            Block block = hits.remove(start);
            ArrayDeque<BlockPos> open = new ArrayDeque<>();
            open.add(start);
            AABB box = new AABB(start);
            int count = 1;
            while (!open.isEmpty() && count < MAX_VEIN) {
                BlockPos current = open.poll();
                for (int i = 0; i < 27 && count < MAX_VEIN; i++) {
                    BlockPos next = current.offset(i % 3 - 1, i / 3 % 3 - 1, i / 9 - 1);
                    if (hits.get(next) == block) {
                        hits.remove(next);
                        open.add(next);
                        box = box.minmax(new AABB(next));
                        count++;
                    }
                }
            }
            String name = block.getName().getString();
            veins.add(new ContainerEntry(ContainerType.BLOCK, count > 1 ? name + " x" + count : name, box, true));
        }
        return veins;
    }

    private static boolean alreadyContainer(Level level, LevelChunk chunk, BlockPos pos, BlockState state,
                                            FreecamConfig config) {
        if (!state.hasBlockEntity()) {
            return false;
        }
        BlockEntity blockEntity = chunk.getBlockEntities().get(pos);
        ContainerEntry entry = blockEntity == null ? null : ContainerDetector.detect(level, blockEntity);
        return entry != null && (config.espCategories[entry.type().ordinal()]
                || config.radarCategories[entry.type().ordinal()]);
    }

    List<ContainerEntry> nearest(Vec3 eye, double range, int limit) {
        List<ContainerEntry> list = new ArrayList<>();
        for (List<ContainerEntry> chunkResults : results.values()) {
            for (ContainerEntry entry : chunkResults) {
                if (entry.box().getCenter().distanceToSqr(eye) <= range * range) {
                    list.add(entry);
                }
            }
        }
        list.sort(Comparator.comparingDouble(e -> e.box().getCenter().distanceToSqr(eye)));
        int max = Math.max(limit, MIN_BLOCK_LIMIT);
        return list.size() > max ? list.subList(0, max) : list;
    }

    private static double distanceSq(LevelChunk chunk, Vec3 eye) {
        double dx = chunk.getPos().getMiddleBlockX() - eye.x;
        double dz = chunk.getPos().getMiddleBlockZ() - eye.z;
        double d = Math.max(0, Math.sqrt(dx * dx + dz * dz) - 12);
        return d * d;
    }
}
