package com.timelapsedeon.boreholes.mixin;

import com.timelapsedeon.boreholes.worldgen.terrain.ExcavationStructureCleanup;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ChunkGenerator.class)
public abstract class StructurePlacementMixin {
    @Redirect(method="applyBiomeDecoration",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/level/levelgen/structure/StructureStart;placeInChunk(Lnet/minecraft/world/level/WorldGenLevel;Lnet/minecraft/world/level/StructureManager;Lnet/minecraft/world/level/chunk/ChunkGenerator;Lnet/minecraft/util/RandomSource;Lnet/minecraft/world/level/levelgen/structure/BoundingBox;Lnet/minecraft/world/level/ChunkPos;)V"))
    private void boreholes$protectExcavations(StructureStart start,WorldGenLevel level,
            StructureManager structures,ChunkGenerator generator,RandomSource random,
            BoundingBox box,ChunkPos pos) {
        if(start.getStructure().step()!=GenerationStep.Decoration.SURFACE_STRUCTURES
            ||!(generator instanceof NoiseBasedChunkGenerator noise)) {
            start.placeInChunk(level,structures,generator,random,box,pos); return;
        }
        var saved=ExcavationStructureCleanup.snapshot(level,noise,pos,start.getBoundingBox());
        start.placeInChunk(level,structures,generator,random,box,pos);
        if(!saved.isEmpty()) ExcavationStructureCleanup.restore(level.getChunk(pos.x,pos.z),saved);
    }
}
