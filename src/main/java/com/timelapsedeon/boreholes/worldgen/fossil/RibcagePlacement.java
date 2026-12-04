package com.timelapsedeon.boreholes.worldgen.fossil;

import com.timelapsedeon.boreholes.worldgen.Formation;
import com.timelapsedeon.boreholes.worldgen.SurfaceFormation;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;

public final class RibcagePlacement {
    private RibcagePlacement() {}
    public static int base(RibcagePlan plan,long seed,NoiseBasedChunkGenerator generator,
            LevelHeightAccessor level,RandomState noise) {
        int base=plan.base((x,z)->generator.getBaseHeight(x,z,Heightmap.Types.OCEAN_FLOOR_WG,level,noise),
            generator.getSeaLevel(),level.getMinBuildHeight(),level.getMaxBuildHeight());
        if(base==Integer.MIN_VALUE) return base;
        var biome=generator.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(plan.x()),QuartPos.fromBlock(base),
            QuartPos.fromBlock(plan.z()),noise.sampler());
        var key=ResourceKey.create(Registries.PLACED_FEATURE,ResourceLocation.fromNamespaceAndPath("boreholes","ribcage"));
        var features=generator.getBiomeGenerationSettings(biome).features();
        int raw=GenerationStep.Decoration.RAW_GENERATION.ordinal();
        if(features.size()<=raw||features.get(raw).stream().noneMatch(h->h.is(key))) return Integer.MIN_VALUE;
        boolean arid=biome.is(Biomes.DESERT)||biome.is(BiomeTags.IS_BADLANDS);
        if(!arid&&Formation.hash01(plan.x(),0,plan.z(),plan.salt()^0xF22L)>=0.48) return Integer.MIN_VALUE;
        // Leave accepted large landform geometry alone. Fossil candidates near it are skipped.
        int cell=SurfaceFormation.CELL,b=RibcagePlan.BOUND;
        for(int cx=Math.floorDiv(plan.x()-b,cell);cx<=Math.floorDiv(plan.x()+b,cell);cx++)
            for(int cz=Math.floorDiv(plan.z()-b,cell);cz<=Math.floorDiv(plan.z()+b,cell);cz++) {
                var other=SurfaceFormation.candidate(seed,cx,cz);
                if(other==null||!other.overlaps(plan.x()-b,plan.z()-b,plan.x()+b,plan.z()+b)) continue;
                var terrain=other.terrain((x,z)->generator.getBaseHeight(x,z,Heightmap.Types.OCEAN_FLOOR_WG,level,noise));
                if(other.eligible(terrain,generator.getSeaLevel(),level.getMinBuildHeight(),level.getMaxBuildHeight()))
                    return Integer.MIN_VALUE;
            }
        return base;
    }
}
