package queuewall.mixin;

import java.util.Random;
import net.minecraft.block.FallingBlock;
import net.minecraft.world.NaturalSpawner;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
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

    // the animals placed in a new chunk check their spot against block shapes, which blocks change in place as they're
    // asked, so this part still goes one chunk at a time. It's a small part of populating a chunk
    @Redirect(method = "populateChunk", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/NaturalSpawner;populateChunk(Lnet/minecraft/world/World;Lnet/minecraft/world/biome/Biome;IIIILjava/util/Random;)V"))
    private void queuewall$spawnAnimalsOneAtATime(World world, Biome biome, int x, int z, int rangeX, int rangeZ, Random random) {
        ThreadSafety.POPULATE.lock();
        try {
            NaturalSpawner.populateChunk(world, biome, x, z, rangeX, rangeZ, random);
        } finally {
            ThreadSafety.POPULATE.unlock();
        }
    }
}
