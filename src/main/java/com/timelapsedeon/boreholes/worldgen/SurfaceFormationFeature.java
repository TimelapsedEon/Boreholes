package com.timelapsedeon.boreholes.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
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
        int base=generator.getBaseHeight(plan.x(),plan.z(),Heightmap.Types.OCEAN_FLOOR_WG,
            level,level.getLevel().getChunkSource().randomState());
        if(!plan.eligible(base,generator.getSeaLevel(),min,max)) return false;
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

            // Protect non-terrain materials and block entities. Avoid cutting built structures
            // or replacing unusual blocks in a modded terrain column.
            int low=Math.min(target,original);
            int high=Math.min(max-1,Math.max(Math.max(target,original),pool));
            boolean safe=true;
            for(int y=low-1;y<=high;y++) {
                pos.set(x,y,z);
                if(!natural(chunk.getBlockState(pos)) || chunk.getBlockEntity(pos)!=null) {
                    safe=false; break;
                }
            }
            if(!safe) continue;

            if(target<original) {
                for(int y=target;y<original;y++) {
                    pos.set(x,y,z);
                    chunk.setBlockState(pos,Blocks.AIR.defaultBlockState(),false);
                }
            } else if(target>original) {
                // Fill from the current surface upward, preserving underlying cave volumes.
                for(int y=original;y<target;y++) {
                    pos.set(x,y,z);
                    chunk.setBlockState(pos,material(plan,x,y,z,target,r),false);
                }
            }
            // Dress cut surfaces and the old ground under new rims.
            pos.set(x,target-1,z);
            if(natural(chunk.getBlockState(pos)) && !chunk.getBlockState(pos).isAir()
                && chunk.getBlockState(pos).getFluidState().isEmpty()) {
                chunk.setBlockState(pos,material(plan,x,target-1,z,target,r),false);
            }
            // A contained central lava pool only on selected calderas; no lava in dry variants.
            if(pool>=target) {
                for(int y=target;y<=pool;y++) {
                    pos.set(x,y,z);
                    if(!chunk.getBlockState(pos).isAir()) continue;
                    chunk.setBlockState(pos,Blocks.LAVA.defaultBlockState(),false);
                    if(y==pool || (x&15)==0 || (x&15)==15 || (z&15)==0 || (z&15)==15)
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

    private static boolean natural(BlockState s) {
        return s.isAir() || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.DIRT)
            || s.is(BlockTags.SAND) || s.is(Blocks.GRAVEL) || s.is(Blocks.CLAY)
            || s.is(Blocks.SNOW) || s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.ICE)
            || s.is(Blocks.WATER) || s.is(Blocks.LAVA) || s.is(Blocks.COBBLESTONE)
            || s.is(Blocks.MOSS_BLOCK) || s.is(Blocks.MOSSY_COBBLESTONE) || s.is(Blocks.VINE);
    }

    private static BlockState material(SurfaceFormation plan,int x,int y,int z,int target,double r) {
        int below=target-1-y;
        double roll=Formation.hash01(x,y,z,plan.salt());
        if(plan.kind()==SurfaceFormation.Kind.TEPUI) {
            if(r<0.75 && below==0) return Blocks.GRASS_BLOCK.defaultBlockState();
            if(r<0.75 && below<3) return Blocks.DIRT.defaultBlockState();
            return (roll<0.08?Blocks.ANDESITE:Blocks.STONE).defaultBlockState();
        }
        if(plan.kind()==SurfaceFormation.Kind.CALDERA) {
            if(below<3 && r<0.8 && roll<0.24) return Blocks.BASALT.defaultBlockState();
            if(below<3 && r<0.8 && roll<0.36) return Blocks.TUFF.defaultBlockState();
            return (y<0?Blocks.DEEPSLATE:Blocks.STONE).defaultBlockState();
        }
        if(below<2 && roll<0.20) return Blocks.GRAVEL.defaultBlockState();
        return (y<0?Blocks.DEEPSLATE:Blocks.STONE).defaultBlockState();
    }
}
