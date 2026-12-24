package io.github.saviugulosobut.freecam.mixin;

import io.github.saviugulosobut.freecam.container.ContainerCache;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelChunk.class)
public abstract class LevelChunkMixin {
    /** Avisa o ESP quando um bloco muda no cliente (minerado, colocado, explodido). */
    @Inject(method = "setBlockState", at = @At("RETURN"))
    private void freecampro$blockChanged(BlockPos pos, BlockState state, boolean moved,
                                         CallbackInfoReturnable<BlockState> cir) {
        BlockState old = cir.getReturnValue();
        LevelChunk chunk = (LevelChunk) (Object) this;
        // Retorno nulo significa que nada mudou.
        if (old != null && chunk.getLevel().isClientSide()) {
            ContainerCache.blockChanged(ChunkPos.asLong(pos), old.getBlock(), state.getBlock());
        }
    }
}
