package com.timelapsedeon.boreholes.mixin;

import com.timelapsedeon.boreholes.worldgen.SurfaceCleanup;
import com.timelapsedeon.boreholes.worldgen.terrain.DeformationAccess;
import com.timelapsedeon.boreholes.worldgen.geology.OreReconstruction;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChunkGenerator.class)
public abstract class SurfaceCleanupMixin {
    @Inject(method="applyBiomeDecoration",at=@At("RETURN"))
    private void boreholes$clean(WorldGenLevel level,ChunkAccess chunk,StructureManager structures,CallbackInfo ci) {
        if((Object)this instanceof NoiseBasedChunkGenerator generator) {
            var access=(DeformationAccess)chunk;
            try {
                OreReconstruction.reconstruct(chunk,access.boreholes$deformation());
                SurfaceCleanup.clean(level,chunk,generator);
            } finally {
                access.boreholes$deformation(null);
            }
        }
    }
}
