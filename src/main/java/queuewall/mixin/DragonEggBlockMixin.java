package queuewall.mixin;

import net.minecraft.block.DragonEggBlock;
import net.minecraft.block.FallingBlock;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import queuewall.ThreadSafety;

/** The dragon egg reads fallImmediately too: on a generator thread, that thread's own flag. */
@Mixin(DragonEggBlock.class)
public abstract class DragonEggBlockMixin {
    @Redirect(method = "tryFall", at = @At(value = "FIELD", target = "Lnet/minecraft/block/FallingBlock;fallImmediately:Z", opcode = Opcodes.GETSTATIC))
    private boolean queuewall$fallImmediately() {
        boolean[] f = ThreadSafety.fallImmediately();
        return f != null ? f[0] : FallingBlock.fallImmediately;
    }
}
