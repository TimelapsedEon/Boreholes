package com.timelapsedeon.boreholes.worldgen.terrain;

import com.timelapsedeon.boreholes.worldgen.BoreholeCarver;
import com.timelapsedeon.boreholes.worldgen.Formation;
import com.timelapsedeon.boreholes.worldgen.FormationPlanner;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Protects actual excavation voids from later surface structure placement, not entire villages. */
public final class ExcavationStructureCleanup {
    private ExcavationStructureCleanup() {}
    public record Saved(BlockPos pos,BlockState state) {}
    private record Entry(int index,net.minecraft.world.level.levelgen.carver.ConfiguredWorldCarver<?> carver) {}
    public static List<Saved> snapshot(WorldGenLevel level,NoiseBasedChunkGenerator generator,
            ChunkPos chunkPos,BoundingBox structure) {
        if(!level.getLevel().dimension().equals(Level.OVERWORLD)) return List.of();
        var noise=level.getLevel().getChunkSource().randomState();
        var random=new WorldgenRandom(new LegacyRandomSource(0L));
        var cache=new HashMap<Holder<Biome>,List<Entry>>();
        var shapes=new ArrayList<Formation>();
        int min=Math.max(level.getMinBuildHeight(),generator.getMinY());
        int max=Math.min(level.getMaxBuildHeight(),generator.getMinY()+generator.getGenDepth());
        int x0=chunkPos.getMinBlockX(),z0=chunkPos.getMinBlockZ();
        int x1=chunkPos.getMaxBlockX(),z1=chunkPos.getMaxBlockZ();
        // Use the same source-chunk neighborhood and RNG rules as the existing locator.
        for(int dx=-8;dx<=8;dx++) for(int dz=-8;dz<=8;dz++) {
            var cp=new ChunkPos(chunkPos.x+dx,chunkPos.z+dz);
            var biome=generator.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(cp.getMinBlockX()),0,
                QuartPos.fromBlock(cp.getMinBlockZ()),noise.sampler());
            var entries=cache.computeIfAbsent(biome,b->{
                var list=new ArrayList<Entry>(); int i=0;
                for(var holder:generator.getBiomeGenerationSettings(b).getCarvers(GenerationStep.Carving.AIR)) {
                    var carver=holder.value();
                    if(carver.worldCarver() instanceof BoreholeCarver) list.add(new Entry(i,carver));
                    i++;
                }
                return list;
            });
            for(var entry:entries) {
                random.setLargeFeatureSeed(level.getSeed()+entry.index(),cp.x,cp.z);
                if(!entry.carver().isStartChunk(random)) continue;
                var planned=FormationPlanner.plan(cp.getMiddleBlockX(),cp.getMiddleBlockZ(),min,
                    generator.getSeaLevel(),random.nextLong(),
                    (x,z)->generator.getBaseHeight(x,z,Heightmap.Types.OCEAN_FLOOR_WG,level,noise),
                    (x,z)->{var column=generator.getBaseColumn(x,z,level,noise);
                        return y->y>=min&&y<max&&column.getBlock(y).isAir();});
                for(var shape:planned) if(shape.minX()<=x1&&shape.maxX()>=x0
                    &&shape.minZ()<=z1&&shape.maxZ()>=z0) shapes.add(shape);
            }
        }
        if(shapes.isEmpty()) return List.of();
        ChunkAccess chunk=level.getChunk(chunkPos.x,chunkPos.z);
        Map<BlockPos,BlockState> saved=new HashMap<>();
        var pos=new BlockPos.MutableBlockPos();
        for(var shape:shapes) {
            int sx=Math.max(x0,Math.max(structure.minX(),(int)Math.floor(shape.minX())));
            int ex=Math.min(x1,Math.min(structure.maxX(),(int)Math.ceil(shape.maxX())));
            int sz=Math.max(z0,Math.max(structure.minZ(),(int)Math.floor(shape.minZ())));
            int ez=Math.min(z1,Math.min(structure.maxZ(),(int)Math.ceil(shape.maxZ())));
            for(int x=sx;x<=ex;x++) for(int z=sz;z<=ez;z++) {
                int surface=generator.getBaseHeight(x,z,Heightmap.Types.OCEAN_FLOOR_WG,level,noise);
                // Only extend upward above a real opening at the original surface.
                pos.set(x,surface-1,z);
                BlockState mouth=chunk.getBlockState(pos);
                boolean opening=shape.contains(x+0.5,surface-0.5,z+0.5)
                    &&(mouth.isAir()||!mouth.getFluidState().isEmpty());
                int bottom=Math.max(min+1,(int)Math.floor(shape.minY()));
                int top=Math.min(max-1,opening?Math.max(structure.maxY(),(int)Math.ceil(shape.maxY()))
                    :(int)Math.ceil(shape.maxY()));
                for(int y=bottom;y<=top;y++) {
                    if(!(opening&&y>=surface)||y<surface) {
                        if(!shape.contains(x+0.5,y+0.5,z+0.5)) continue;
                    }
                    pos.set(x,y,z); BlockState old=chunk.getBlockState(pos);
                    if(old.isAir()||!old.getFluidState().isEmpty())
                        saved.putIfAbsent(pos.immutable(),old);
                }
            }
        }
        return saved.entrySet().stream().map(e->new Saved(e.getKey(),e.getValue())).toList();
    }
    public static void restore(ChunkAccess chunk,List<Saved> saved) {
        for(var s:saved) {
            if(chunk.getBlockState(s.pos())==s.state()) continue;
            HybridDeformation.replace(chunk,s.pos(),s.state());
            if(!s.state().getFluidState().isEmpty()) chunk.markPosForPostprocessing(s.pos());
        }
    }
}
