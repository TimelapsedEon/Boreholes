package com.timelapsedeon.boreholes.mixin;

import com.timelapsedeon.boreholes.worldgen.terrain.ExcavationStructureCleanup;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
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

/** Wrap the structure placement method itself, avoiding dependence on its caller's bytecode. */
@Mixin(StructureStart.class)
public abstract class StructurePlacementMixin {
    @WrapMethod(method="placeInChunk")
    private void boreholes$protectExcavations(WorldGenLevel level,StructureManager structures,
            ChunkGenerator generator,RandomSource random,BoundingBox box,ChunkPos pos,
            Operation<Void> original) {
        StructureStart start=(StructureStart)(Object)this;
        if(start.getStructure().step()!=GenerationStep.Decoration.SURFACE_STRUCTURES
            ||!(generator instanceof NoiseBasedChunkGenerator noise)) {
            original.call(level,structures,generator,random,box,pos); return;
        }
        var saved=ExcavationStructureCleanup.snapshot(level,noise,pos,start.getBoundingBox());
        original.call(level,structures,generator,random,box,pos);
        if(!saved.isEmpty()) ExcavationStructureCleanup.restore(level.getChunk(pos.x,pos.z),saved);
    }
}
