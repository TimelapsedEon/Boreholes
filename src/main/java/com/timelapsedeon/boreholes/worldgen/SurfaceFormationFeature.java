package com.timelapsedeon.boreholes.worldgen;

import com.timelapsedeon.boreholes.worldgen.terrain.TerrainQueries;

import net.minecraft.core.BlockPos;
import com.timelapsedeon.boreholes.worldgen.terrain.DeformationAccess;
import com.timelapsedeon.boreholes.worldgen.terrain.DeformationRecord;
import com.timelapsedeon.boreholes.worldgen.terrain.HybridDeformation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * EARLY decoration pass: shape one chunk at a time, after terrain/carvers and before ores/trees.
 * No neighbor writes, no forced chunk loads, and no shared mutable generator state.
 */
public final class SurfaceFormationFeature extends Feature<NoneFeatureConfiguration> {
    public SurfaceFormationFeature() { super(NoneFeatureConfiguration.CODEC); }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level=ctx.level();
        if(!level.getLevel().dimension().equals(Level.OVERWORLD)
            || !(ctx.chunkGenerator() instanceof NoiseBasedChunkGenerator generator)) return false;
        ChunkPos cp=new ChunkPos(ctx.origin());
        int minX=cp.getMinBlockX(), minZ=cp.getMinBlockZ();
        SurfaceFormation plan=SurfaceFormation.candidate(level.getSeed(),
            Math.floorDiv(minX,SurfaceFormation.CELL),Math.floorDiv(minZ,SurfaceFormation.CELL));
        if(plan==null || !plan.intersects(minX,minZ)) return false;
        int min=level.getMinBuildHeight(), max=level.getMaxBuildHeight();
        var noise=level.getLevel().getChunkSource().randomState();
        var terrain=plan.terrain((x,z)->TerrainQueries.height(generator,x,z,level,noise));
        if(!plan.eligible(terrain,generator.getSeaLevel(),min,max)) return false;
        int base=plan.reference(terrain);
        ChunkAccess chunk=level.getChunk(minX>>4,minZ>>4);
        BlockPos.MutableBlockPos pos=new BlockPos.MutableBlockPos();
        var record=new DeformationRecord();
        // Cache target heights before any column writes. A one-block border is predicted
        // from immutable base terrain; no neighbor chunk is read or generated.
        int[][] originalGrid=new int[18][18], targetGrid=new int[18][18];
        for(int i=0;i<18;i++) for(int j=0;j<18;j++) {
            int x=minX+i-1,z=minZ+j-1;
            int h=(i==0||j==0||i==17||j==17)
                ?TerrainQueries.height(generator,x,z,level,noise)
                :level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG,x,z);
            originalGrid[i][j]=h;
            targetGrid[i][j]=Math.max(min+8,Math.min(max-2,plan.target(x,z,base,h)));
        }
        boolean changed=false;
        for(int x=minX;x<=minX+15;x++) for(int z=minZ;z<=minZ+15;z++) {
            double r=plan.radial(x,z);
            if(r>=1) continue;
            // First free block above the solid terrain, including waterlogged coastlines.
            int i=x-minX+1,j=z-minZ+1;
            int original=originalGrid[i][j],target=targetGrid[i][j];
            int slope=Math.max(Math.max(Math.abs(target-targetGrid[i-1][j]),Math.abs(target-targetGrid[i+1][j])),
                Math.max(Math.abs(target-targetGrid[i][j-1]),Math.abs(target-targetGrid[i][j+1])));
            boolean gentle=slope<=1;
            int pool=plan.lavaColumn(x,z)?Math.min(max-2,plan.poolLevel(base)):Integer.MIN_VALUE;
            if(target==original && pool<target) continue;

            int top=level.getHeight(Heightmap.Types.WORLD_SURFACE_WG,x,z);
            HybridDeformation.transform(chunk,plan,record,x,z,original,target,min,gentle,pool>=target);
            // Clear obsolete protrusions from the old surface, preserving preexisting fluid.
            for(int y=Math.max(target,original);y<Math.min(max,top);y++) {
                pos.set(x,y,z);
                BlockState old=chunk.getBlockState(pos);
                if(!old.isAir() && old.getFluidState().isEmpty())
                    HybridDeformation.replace(chunk,pos,Blocks.AIR.defaultBlockState());
            }
            // A contained central lava pool only on selected calderas; no lava in dry variants.
            if(pool>=target) {
                for(int y=target;y<=pool;y++) {
                    pos.set(x,y,z);
                    // The lake fills the excavated basin to a common level, including
                    // old water pockets and plants. Never place a raised cylinder of fluid.
                    HybridDeformation.replace(chunk,pos,Blocks.LAVA.defaultBlockState());
                    chunk.markPosForPostprocessing(pos);
                }
            }
            // Notify exposed preexisting fluids near the excavation so they can settle.
            if(target<original) {
                for(int y=target;y<Math.min(max,original+2);y++) {
                    pos.set(x,y,z);
                    if(!chunk.getBlockState(pos).getFluidState().isEmpty()) chunk.markPosForPostprocessing(pos);
                }
            }
            changed=true;
        }
        if(!record.empty()) ((DeformationAccess)chunk).boreholes$deformation(record);
        return changed;
    }
}
