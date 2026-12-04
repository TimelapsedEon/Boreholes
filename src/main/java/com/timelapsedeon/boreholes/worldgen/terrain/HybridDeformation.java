package com.timelapsedeon.boreholes.worldgen.terrain;

import com.timelapsedeon.boreholes.worldgen.SurfaceFormation;
import com.timelapsedeon.boreholes.worldgen.geology.Strata;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;

/** Performs bounded vertical displacement and excavation without changing the target silhouette. */
public final class HybridDeformation {
    private HybridDeformation() {}
    public static void replace(ChunkAccess chunk,BlockPos pos,BlockState next) {
        BlockState old=chunk.getBlockState(pos);
        if(old.is(Blocks.BEDROCK)||old==next) return;
        if(old.hasBlockEntity()) chunk.removeBlockEntity(pos);
        chunk.setBlockState(pos,next,false);
    }
    public static int window(SurfaceFormation.Kind kind) {
        return switch(kind) { case IMPACT -> 16; case CALDERA -> 32; case TEPUI -> 26; };
    }
    public static void transform(ChunkAccess chunk,SurfaceFormation plan,DeformationRecord record,
            int x,int z,int original,int target,int min,boolean gentle,boolean molten) {
        var pos=new BlockPos.MutableBlockPos();
        int count=DeformationRecord.capDepth(window(plan.kind()),original,min);
        BlockState[] cap=new BlockState[count];
        for(int i=0;i<count;i++) {
            pos.set(x,original-count+i,z); cap[i]=chunk.getBlockState(pos);
        }
        var host=Strata.host(cap);
        int shift=target-original;
        if(shift>0) {
            int lower=original-count;
            // Move the existing upper geological section. Fill the space it vacates.
            // Air/fluid/unsupported surface decorations are not copied into the uplift.
            for(int y=lower;y<target;y++) {
                int below=target-1-y;
                BlockState moved=below<count?cap[count-1-below]:null;
                boolean soil=moved!=null && Strata.soil(moved);
                boolean preserve=moved!=null && Strata.natural(moved)
                    && (!soil || (gentle && !molten && below<3))
                    && !(moved.is(Blocks.STONE) && !gentle);
                BlockState next=preserve?moved:Strata.material(plan,host,cap,x,y,z,shift);
                pos.set(x,y,z); replace(chunk,pos,next);
            }
            record.add(new DeformationRecord.Column(x,z,original,target,lower));
        } else if(shift<0) {
            // Excavation reveals the real substrate, not a completely repainted floor.
            for(int y=target;y<original;y++) {
                pos.set(x,y,z); replace(chunk,pos,Blocks.AIR.defaultBlockState());
            }
            // Stabilize the shallow cap only, preserving deeper caves and exposed host geology.
            for(int y=target-3;y<target;y++) {
                pos.set(x,y,z); BlockState old=chunk.getBlockState(pos);
                if(old.isAir()||!old.getFluidState().isEmpty()
                    || (Strata.soil(old) && (!gentle||molten)))
                    replace(chunk,pos,Strata.material(plan,host,cap,x,y,z,shift));
            }
        }
    }
}
