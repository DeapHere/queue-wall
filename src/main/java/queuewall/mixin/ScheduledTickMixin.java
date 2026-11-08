package queuewall.mixin;

import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.world.ScheduledTick;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Every scheduled block update (water flowing, sand falling...) takes the next number from one counter all worlds
 * share, and a world keeps its pending updates sorted by time and then that number. Generator threads schedule updates
 * at the same time as each other and the main thread, so a plain counter could hand two updates the same number and
 * the world's two lists of them would disagree ("TickNextTick list out of synch"). This takes the numbers from an
 * atomic counter instead (vanilla still writes the next number back to its own counter, which nothing then reads): still one counter counting up, so the order stays vanilla's, but never the same number twice.
 */
@Mixin(ScheduledTick.class)
public abstract class ScheduledTickMixin {
    @Unique
    private static final AtomicLong queuewall$ids = new AtomicLong();

    @Redirect(method = "<init>", at = @At(value = "FIELD", target = "Lnet/minecraft/world/ScheduledTick;idCounter:J", opcode = Opcodes.GETSTATIC))
    private static long queuewall$nextId() {
        return queuewall$ids.getAndIncrement();
    }
}
