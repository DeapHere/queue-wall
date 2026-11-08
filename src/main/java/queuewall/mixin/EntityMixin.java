package queuewall.mixin;

import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.entity.Entity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Every entity takes its id from one counter all worlds share, and two entities with the same id count as the same
 * entity (equals and hashCode use it). Generator threads place a new world's animals at the same time as each other
 * and the main thread, so a plain counter could give two animals the same id. This takes ids from an atomic counter
 * instead (vanilla still writes the next id back to its own counter, which nothing then reads): still one counter
 * counting up, but never the same id twice.
 */
@Mixin(Entity.class)
public abstract class EntityMixin {
    @Unique
    private static final AtomicInteger queuewall$ids = new AtomicInteger();

    @Redirect(method = "<init>", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;nextNetworkId:I", opcode = Opcodes.GETSTATIC))
    private static int queuewall$nextId() {
        return queuewall$ids.getAndIncrement();
    }
}
