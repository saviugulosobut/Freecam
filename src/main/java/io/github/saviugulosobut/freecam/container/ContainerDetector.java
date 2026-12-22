package io.github.saviugulosobut.freecam.container;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.entity.TrappedChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.AABB;

/** Classifica apenas o que o cliente já conhece: blocos, BlockEntities e entidades carregadas. */
public final class ContainerDetector {
    private ContainerDetector() {
    }

    /** Retorna null se não for container ou se for a segunda metade de um baú grande. */
    public static ContainerEntry detect(Level level, BlockEntity blockEntity) {
        ContainerType type = classify(blockEntity);
        if (type == null) {
            return null;
        }
        BlockPos pos = blockEntity.getBlockPos();
        BlockState state = blockEntity.getBlockState();
        String name = state.getBlock().getName().getString();
        boolean chestShape = blockEntity instanceof ChestBlockEntity || blockEntity instanceof EnderChestBlockEntity;
        AABB box = chestShape ? chestBox(pos) : new AABB(pos);

        if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            Direction direction = ChestBlock.getConnectedDirection(state);
            BlockPos otherPos = pos.relative(direction);
            BlockState other = level.getBlockState(otherPos);
            if (other.is(state.getBlock()) && other.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
                if (state.getValue(ChestBlock.TYPE) == ChestType.RIGHT) {
                    return null;
                }
                box = box.minmax(chestBox(otherPos));
                if (type == ContainerType.CHEST) {
                    type = ContainerType.DOUBLE_CHEST;
                    name = type.label();
                } else {
                    name = name + " (grande)";
                }
            }
        }
        return new ContainerEntry(type, name, box, true);
    }

    public static ContainerEntry detect(Entity entity) {
        if (entity instanceof ContainerEntity && !entity.isRemoved()) {
            return new ContainerEntry(ContainerType.OTHER, entity.getName().getString(), entity.getBoundingBox(), true);
        }
        return null;
    }

    private static AABB chestBox(BlockPos pos) {
        return new AABB(pos.getX() + 0.0625, pos.getY(), pos.getZ() + 0.0625,
                pos.getX() + 0.9375, pos.getY() + 0.875, pos.getZ() + 0.9375);
    }

    private static ContainerType classify(BlockEntity be) {
        // TrappedChestBlockEntity estende ChestBlockEntity: precisa vir antes.
        if (be instanceof TrappedChestBlockEntity) {
            return ContainerType.TRAPPED_CHEST;
        }
        if (be instanceof ChestBlockEntity) {
            return ContainerType.CHEST;
        }
        if (be instanceof EnderChestBlockEntity) {
            return ContainerType.ENDER_CHEST;
        }
        if (be instanceof ShulkerBoxBlockEntity) {
            return ContainerType.SHULKER;
        }
        if (be instanceof BarrelBlockEntity) {
            return ContainerType.BARREL;
        }
        if (be instanceof AbstractFurnaceBlockEntity || be instanceof HopperBlockEntity
                || be instanceof DispenserBlockEntity || be instanceof BrewingStandBlockEntity
                || be instanceof CrafterBlockEntity) {
            return ContainerType.OTHER;
        }
        return null;
    }
}
