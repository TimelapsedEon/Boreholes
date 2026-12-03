package com.timelapsedeon.boreholes.mixin;

import net.minecraft.core.RegistryAccess;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.SurfaceRules;
import net.minecraft.world.level.levelgen.carver.CarvingContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.timelapsedeon.boreholes.worldgen.GeneratorAccess;

/** Retains the generator already passed to vanilla's context constructor. */
@Mixin(CarvingContext.class)
public abstract class CarvingContextMixin implements GeneratorAccess {
    @Unique private NoiseBasedChunkGenerator boreholes$generator;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void boreholes$capture(NoiseBasedChunkGenerator generator, RegistryAccess registries,
            LevelHeightAccessor heights, NoiseChunk noise, RandomState random,
            SurfaceRules.RuleSource surface, CallbackInfo ci) {
        boreholes$generator = generator;
    }

    @Override public NoiseBasedChunkGenerator boreholes$generator() { return boreholes$generator; }
}
