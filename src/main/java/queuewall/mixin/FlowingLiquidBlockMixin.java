package queuewall.mixin;

import net.minecraft.block.FlowingLiquidBlock;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import queuewall.ThreadSafety;

/**
 * Water and lava work out where to flow in fields of the block itself, which all worlds share. Lakes and springs flow
 * while a chunk is populated, so generator threads use their own copy of those fields (ThreadSafety.liquid).
 */
@Mixin(FlowingLiquidBlock.class)
public abstract class FlowingLiquidBlockMixin {
    @Shadow int adjacentSources;
    @Shadow boolean[] spread;
    @Shadow int[] distanceToGap;

    @Redirect(method = {"tick", "getLowestDepth"}, at = @At(value = "FIELD", target = "Lnet/minecraft/block/FlowingLiquidBlock;adjacentSources:I", opcode = Opcodes.GETFIELD))
    private int queuewall$getAdjacentSources(FlowingLiquidBlock block) {
        ThreadSafety.LiquidState s = ThreadSafety.liquid(this);
        return s != null ? s.adjacentSources : this.adjacentSources;
    }

    @Redirect(method = {"tick", "getLowestDepth"}, at = @At(value = "FIELD", target = "Lnet/minecraft/block/FlowingLiquidBlock;adjacentSources:I", opcode = Opcodes.PUTFIELD))
    private void queuewall$setAdjacentSources(FlowingLiquidBlock block, int value) {
        ThreadSafety.LiquidState s = ThreadSafety.liquid(this);
        if (s != null) s.adjacentSources = value;
        else this.adjacentSources = value;
    }

    @Redirect(method = "getSpread", at = @At(value = "FIELD", target = "Lnet/minecraft/block/FlowingLiquidBlock;spread:[Z", opcode = Opcodes.GETFIELD))
    private boolean[] queuewall$spread(FlowingLiquidBlock block) {
        ThreadSafety.LiquidState s = ThreadSafety.liquid(this);
        return s != null ? s.spread : this.spread;
    }

    @Redirect(method = "getSpread", at = @At(value = "FIELD", target = "Lnet/minecraft/block/FlowingLiquidBlock;distanceToGap:[I", opcode = Opcodes.GETFIELD))
    private int[] queuewall$distanceToGap(FlowingLiquidBlock block) {
        ThreadSafety.LiquidState s = ThreadSafety.liquid(this);
        return s != null ? s.distanceToGap : this.distanceToGap;
    }
}
