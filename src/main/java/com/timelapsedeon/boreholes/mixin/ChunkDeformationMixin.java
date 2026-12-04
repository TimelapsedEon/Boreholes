package com.timelapsedeon.boreholes.mixin;

import com.timelapsedeon.boreholes.worldgen.terrain.DeformationAccess;
import com.timelapsedeon.boreholes.worldgen.terrain.DeformationRecord;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ChunkAccess.class)
public abstract class ChunkDeformationMixin implements DeformationAccess {
    @Unique private DeformationRecord boreholes$record;
    @Override public DeformationRecord boreholes$deformation() { return boreholes$record; }
    @Override public void boreholes$deformation(DeformationRecord record) { boreholes$record=record; }
}
