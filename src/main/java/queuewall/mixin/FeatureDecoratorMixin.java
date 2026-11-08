package queuewall.mixin;

import java.util.Random;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.decorator.FeatureDecorator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import queuewall.ThreadSafety;

/** The tree a biome picks may be one object shared by every world: generator threads plant with their own copy. */
@Mixin(FeatureDecorator.class)
public abstract class FeatureDecoratorMixin {
    @Redirect(method = "decorate()V", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/biome/Biome;pickTree(Ljava/util/Random;)Lnet/minecraft/world/gen/feature/Feature;"))
    private Feature queuewall$threadsTree(Biome biome, Random random) {
        return ThreadSafety.feature(biome.pickTree(random));
    }
}
