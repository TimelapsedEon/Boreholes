package com.timelapsedeon.boreholes.worldgen;

import com.timelapsedeon.boreholes.worldgen.terrain.TerrainQueries;

import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;

/** End-of-decoration validation: normal vegetation has now been placed.
 * Only checks support-dependent plants in the surface formation footprint.
 */
public final class SurfaceCleanup {
    private SurfaceCleanup() {}
    public static void clean(WorldGenLevel level,ChunkAccess chunk,NoiseBasedChunkGenerator generator) {
        if(!level.getLevel().dimension().equals(Level.OVERWORLD)) return;
        var cp=chunk.getPos();
        int x0=cp.getMinBlockX(),z0=cp.getMinBlockZ();
        var plan=SurfaceFormation.candidate(level.getSeed(),Math.floorDiv(x0,SurfaceFormation.CELL),
            Math.floorDiv(z0,SurfaceFormation.CELL));
        if(plan==null || !plan.intersects(x0,z0)) return;
        var noise=level.getLevel().getChunkSource().randomState();
        var terrain=plan.terrain((x,z)->TerrainQueries.height(generator,x,z,level,noise));
        int min=level.getMinBuildHeight(),max=level.getMaxBuildHeight();
        if(!plan.eligible(terrain,generator.getSeaLevel(),min,max)) return;
        var featureKey=ResourceKey.create(Registries.PLACED_FEATURE,
            ResourceLocation.fromNamespaceAndPath("boreholes","surface_formation"));
        var biome=generator.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(plan.x()),
            QuartPos.fromBlock(terrain.center()),QuartPos.fromBlock(plan.z()),noise.sampler());
        var features=generator.getBiomeGenerationSettings(biome).features();
        int raw=GenerationStep.Decoration.RAW_GENERATION.ordinal();
        if(features.size()<=raw || features.get(raw).stream().noneMatch(h->h.is(featureKey))) return;
        var pos=new BlockPos.MutableBlockPos();
        int lower=Math.max(min+1,terrain.low()-plan.depth()-18);
        for(int x=x0;x<x0+16;x++) for(int z=z0;z<z0+16;z++) {
            if(plan.radial(x,z)>=1) continue;
            int top=Math.min(max-1,Math.max(level.getHeight(Heightmap.Types.WORLD_SURFACE,x,z),
                terrain.high()+plan.rise()+8));
            // Bottom-up: double plants and stacked decorations lose unsupported lower halves first.
            for(int y=lower;y<=top;y++) {
                pos.set(x,y,z);
                BlockState state=chunk.getBlockState(pos);
                if(!(state.getBlock() instanceof BushBlock || state.getBlock() instanceof SnowLayerBlock
                    || state.getBlock() instanceof VineBlock)) continue;
                if(!state.canSurvive(level,pos)) {
                    BlockState replacement=state.getFluidState().isEmpty() ? Blocks.AIR.defaultBlockState()
                        : state.getFluidState().createLegacyBlock();
                    chunk.setBlockState(pos,replacement,false);
                } else {
                    // Revalidate surviving decorations during vanilla chunk postprocessing too.
                    chunk.markPosForPostprocessing(pos);
                }
            }
        }
    }
}
