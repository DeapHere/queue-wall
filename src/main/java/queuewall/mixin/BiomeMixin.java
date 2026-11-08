package queuewall.mixin;

import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.feature.decorator.FeatureDecorator;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import queuewall.ThreadSafety;

/** Generator threads decorate with their own copy of the biome's decorator, so they can populate in parallel. */
@Mixin(Biome.class)
public abstract class BiomeMixin {
    @Redirect(method = "decorate", at = @At(value = "FIELD", target = "Lnet/minecraft/world/biome/Biome;decorator:Lnet/minecraft/world/gen/feature/decorator/FeatureDecorator;", opcode = Opcodes.GETFIELD))
    private FeatureDecorator queuewall$threadsDecorator(Biome biome) {
        return ThreadSafety.decorator(biome.decorator);
    }
}
