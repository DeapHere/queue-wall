package queuewall.mixin;

import net.minecraft.block.FallingBlock;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import queuewall.ThreadSafety;

/** Sand and gravel read the generator thread's own fallImmediately flag there (see ChunkGeneratorMixin). */
@Mixin(FallingBlock.class)
public abstract class FallingBlockMixin {
    @Redirect(method = "tryFall", at = @At(value = "FIELD", target = "Lnet/minecraft/block/FallingBlock;fallImmediately:Z", opcode = Opcodes.GETSTATIC))
    private boolean queuewall$fallImmediately() {
        boolean[] f = ThreadSafety.fallImmediately();
        return f != null ? f[0] : FallingBlock.fallImmediately;
    }
}
