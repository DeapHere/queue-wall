package queuewall.mixin;

import net.minecraft.block.FallingBlock;
import net.minecraft.world.gen.chunk.OverworldChunkGenerator;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import queuewall.ThreadSafety;

/**
 * Population sets FallingBlock.fallImmediately while it runs so sand placed then falls straight away. That's one
 * static flag for every world, so on a generator thread it sets that thread's own flag instead.
 */
@Mixin(OverworldChunkGenerator.class)
public abstract class ChunkGeneratorMixin {
    @Redirect(method = "populateChunk", at = @At(value = "FIELD", target = "Lnet/minecraft/block/FallingBlock;fallImmediately:Z", opcode = Opcodes.PUTSTATIC))
    private void queuewall$setFallImmediately(boolean value) {
        boolean[] f = ThreadSafety.fallImmediately();
        if (f != null) f[0] = value;
        else FallingBlock.fallImmediately = value;
    }
}
