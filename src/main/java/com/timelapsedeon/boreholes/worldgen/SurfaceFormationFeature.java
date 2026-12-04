package com.timelapsedeon.boreholes.worldgen;

import net.minecraft.core.BlockPos;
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
        var terrain=plan.terrain((x,z)->generator.getBaseHeight(x,z,Heightmap.Types.OCEAN_FLOOR_WG,level,noise));
        if(!plan.eligible(terrain,generator.getSeaLevel(),min,max)) return false;
        int base=plan.reference(terrain);
        ChunkAccess chunk=level.getChunk(minX>>4,minZ>>4);
        BlockPos.MutableBlockPos pos=new BlockPos.MutableBlockPos();
        boolean changed=false;
        for(int x=minX;x<=minX+15;x++) for(int z=minZ;z<=minZ+15;z++) {
            double r=plan.radial(x,z);
            if(r>=1) continue;
            // First free block above the solid terrain, including waterlogged coastlines.
            int original=level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG,x,z);
            int target=Math.max(min+8,Math.min(max-2,plan.target(x,z,base,original)));
            int pool=plan.lavaColumn(x,z)?Math.min(max-2,plan.poolLevel(base)):Integer.MIN_VALUE;
            if(target==original && pool<target) continue;

            // New terrain only. Never let an ore, vegetation or other isolated block veto
            // the entire column. Rebuild the desired surface, leaving deeper caves intact.
            if(target<original) {
                for(int y=target;y<original;y++) {
                    pos.set(x,y,z);
                    replace(chunk,pos,Blocks.AIR.defaultBlockState());
                }
            } else if(target>original) {
                for(int y=original;y<target;y++) {
                    pos.set(x,y,z);
                    replace(chunk,pos,material(plan,x,y,z,target,r));
                }
            }
            // Clear old non-fluid protrusions above the remodeled surface; keep adjacent
            // water and lava able to flow. WORLD_SURFACE_WG includes non-solid blocks.
            int top=level.getHeight(Heightmap.Types.WORLD_SURFACE_WG,x,z);
            for(int y=Math.max(target,original);y<Math.min(max,top);y++) {
                pos.set(x,y,z);
                BlockState old=chunk.getBlockState(pos);
                if(!old.isAir() && old.getFluidState().isEmpty())
                    replace(chunk,pos,Blocks.AIR.defaultBlockState());
            }
            // Stabilize only the top of a cut column if the target intersects a cave.
            // Underlying cave volume is not filled wholesale.
            for(int y=target-3;y<target;y++) {
                pos.set(x,y,z);
                BlockState old=chunk.getBlockState(pos);
                if(y==target-1 || old.isAir() || !old.getFluidState().isEmpty())
                    replace(chunk,pos,material(plan,x,y,z,target,r));
            }
            // A contained central lava pool only on selected calderas; no lava in dry variants.
            if(pool>=target) {
                for(int y=target;y<=pool;y++) {
                    pos.set(x,y,z);
                    // The lake fills the excavated basin to a common level, including
                    // old water pockets and plants. Never place a raised cylinder of fluid.
                    replace(chunk,pos,Blocks.LAVA.defaultBlockState());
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
        return changed;
    }

    private static void replace(ChunkAccess chunk,BlockPos pos,BlockState next) {
        BlockState old=chunk.getBlockState(pos);
        if(old.is(Blocks.BEDROCK) || old==next) return;
        if(old.hasBlockEntity()) chunk.removeBlockEntity(pos);
        chunk.setBlockState(pos,next,false);
    }

    private static BlockState material(SurfaceFormation plan,int x,int y,int z,int target,double r) {
        int below=target-1-y;
        double roll=Formation.hash01(x,y,z,plan.salt());
        double patch=0.5+0.5*SurfaceFormation.noise(x/13.0+y/27.0,z/13.0+y/35.0,plan.salt());
        if(plan.kind()==SurfaceFormation.Kind.TEPUI) {
            if(r<0.75 && below==0) return Blocks.GRASS_BLOCK.defaultBlockState();
            if(r<0.75 && below<3) return Blocks.DIRT.defaultBlockState();
            return (patch<0.21?Blocks.ANDESITE:Blocks.STONE).defaultBlockState();
        }
        if(plan.kind()==SurfaceFormation.Kind.CALDERA) {
            if(below<5 && r<0.85 && patch<0.27) return Blocks.BASALT.defaultBlockState();
            if(below<5 && r<0.85 && patch<0.42) return Blocks.TUFF.defaultBlockState();
            return (y<0?Blocks.DEEPSLATE:Blocks.STONE).defaultBlockState();
        }
        if(below<2 && roll<0.20) return Blocks.GRAVEL.defaultBlockState();
        return (y<0?Blocks.DEEPSLATE:Blocks.STONE).defaultBlockState();
    }
}
