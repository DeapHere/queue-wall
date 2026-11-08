package queuewall.mixin;

import net.minecraft.world.chunk.ChunkCache;
import net.minecraft.world.chunk.ChunkSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import queuewall.ThreadSafety;

@Mixin(ChunkCache.class)
public abstract class ChunkCacheMixin {
    // generator threads populate in parallel, each with its own copies of the shared state (ThreadSafety). Only if
    // those copies can't be made does population go one chunk at a time, the main thread included
    @Redirect(method = "populateChunk", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/chunk/ChunkSource;populateChunk(Lnet/minecraft/world/chunk/ChunkSource;II)V"))
    private void queuewall$populateOneAtATime(ChunkSource generator, ChunkSource source, int chunkX, int chunkZ) {
        if (ThreadSafety.parallelPopulate()) {
            generator.populateChunk(source, chunkX, chunkZ);
            return;
        }
        ThreadSafety.POPULATE.lock();
        try {
            generator.populateChunk(source, chunkX, chunkZ);
        } finally {
            ThreadSafety.POPULATE.unlock();
        }
    }
}
