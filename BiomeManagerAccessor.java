package com.lettuce.basefinder.mixin;

// if ur reading this go outside
import net.minecraft.world.level.biome.BiomeManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(BiomeManager.class)
// my sock is wet and idk why
public interface BiomeManagerAccessor {
    @Accessor("biomeZoomSeed")
    long lbf$hashedSeed();
}
