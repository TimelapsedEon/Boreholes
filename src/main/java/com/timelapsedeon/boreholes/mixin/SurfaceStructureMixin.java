package com.timelapsedeon.boreholes.mixin;

import com.timelapsedeon.boreholes.worldgen.SurfaceFormation;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Reject a conflicting surface structure start before it is registered or placed.
 * Underground structures are deliberately unaffected.
 */
@Mixin(Structure.class)
public abstract class SurfaceStructureMixin {
    @Inject(method="generate",at=@At("RETURN"),cancellable=true)
    private void boreholes$excludeSurfaceStarts(RegistryAccess registries,ChunkGenerator generator,
            BiomeSource biomeSource,RandomState noise,StructureTemplateManager templates,
            long seed,ChunkPos pos,int references,LevelHeightAccessor world,
            Predicate<Holder<Biome>> validBiomes,CallbackInfoReturnable<StructureStart> cir) {
        Structure self=(Structure)(Object)this;
        StructureStart start=cir.getReturnValue();
        if(self.step()!=GenerationStep.Decoration.SURFACE_STRUCTURES || !start.isValid()
            || !(generator instanceof NoiseBasedChunkGenerator noiseGenerator)) return;
        var box=start.getBoundingBox();
        int cell=SurfaceFormation.CELL;
        var featureKey=ResourceKey.create(Registries.PLACED_FEATURE,
            ResourceLocation.fromNamespaceAndPath("boreholes","surface_formation"));
        for(int cx=Math.floorDiv(box.minX(),cell);cx<=Math.floorDiv(box.maxX(),cell);cx++)
            for(int cz=Math.floorDiv(box.minZ(),cell);cz<=Math.floorDiv(box.maxZ(),cell);cz++) {
                SurfaceFormation plan=SurfaceFormation.candidate(seed,cx,cz);
                if(plan==null || !plan.overlaps(box.minX(),box.minZ(),box.maxX(),box.maxZ())) continue;
                var terrain=plan.terrain((x,z)->noiseGenerator.getBaseHeight(x,z,Heightmap.Types.OCEAN_FLOOR_WG,world,noise));
                if(!plan.eligible(terrain,noiseGenerator.getSeaLevel(),world.getMinBuildHeight(),world.getMaxBuildHeight())) continue;
                int base=terrain.center();
                Holder<Biome> biome=biomeSource.getNoiseBiome(QuartPos.fromBlock(plan.x()),
                    QuartPos.fromBlock(base),QuartPos.fromBlock(plan.z()),noise.sampler());
                var features=generator.getBiomeGenerationSettings(biome).features();
                int raw=GenerationStep.Decoration.RAW_GENERATION.ordinal();
                if(features.size()<=raw || features.get(raw).stream().noneMatch(h->h.is(featureKey))) continue;
                cir.setReturnValue(StructureStart.INVALID_START);
                return;
            }
    }
}
