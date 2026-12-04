package com.timelapsedeon.boreholes.worldgen.geology;

import com.timelapsedeon.boreholes.worldgen.terrain.DeformationRecord;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.neoforged.neoforge.common.Tags;

/** Secondary, deficit-limited ore pass. Uses actual post-decoration source voxels, not synthetic veins. */
public final class OreReconstruction {
    private OreReconstruction() {}
    private record Candidate(BlockPos pos,Block ore) {}
    public static int deficit(int referenceOre,int referenceRock,int targetRock,int existing) {
        if(referenceRock<=0||targetRock<=0) return 0;
        return Math.max(0,(int)Math.round((double)referenceOre*targetRock/referenceRock)-existing);
    }
    private static Block stoneVariant(BlockState s) {
        if(s.is(Blocks.DEEPSLATE_COAL_ORE)) return Blocks.COAL_ORE;
        if(s.is(Blocks.DEEPSLATE_COPPER_ORE)) return Blocks.COPPER_ORE;
        if(s.is(Blocks.DEEPSLATE_IRON_ORE)) return Blocks.IRON_ORE;
        if(s.is(Blocks.DEEPSLATE_GOLD_ORE)) return Blocks.GOLD_ORE;
        if(s.is(Blocks.DEEPSLATE_REDSTONE_ORE)) return Blocks.REDSTONE_ORE;
        if(s.is(Blocks.DEEPSLATE_LAPIS_ORE)) return Blocks.LAPIS_ORE;
        if(s.is(Blocks.DEEPSLATE_DIAMOND_ORE)) return Blocks.DIAMOND_ORE;
        if(s.is(Blocks.DEEPSLATE_EMERALD_ORE)) return Blocks.EMERALD_ORE;
        if(s.is(Tags.Blocks.ORES_IN_GROUND_STONE)) return s.getBlock();
        return null;
    }
    private static boolean ore(BlockState s) {
        return s.is(Tags.Blocks.ORES)||stoneVariant(s)!=null;
    }
    public static int reconstruct(ChunkAccess chunk,DeformationRecord record) {
        if(record==null||record.empty()) return 0;
        Map<Block,Integer> reference=new HashMap<>(),existing=new HashMap<>(),quota=new HashMap<>();
        List<Candidate> candidates=new ArrayList<>();
        int referenceRock=0,targetRock=0;
        var source=new BlockPos.MutableBlockPos();
        var dest=new BlockPos.MutableBlockPos();
        for(var c:record.uplifted()) {
            int depth=c.referenceDepth(chunk.getMinBuildHeight());
            for(int y=c.lower();y<c.target();y++) {
                dest.set(c.x(),y,c.z()); BlockState current=chunk.getBlockState(dest);
                boolean replaceable=current.is(BlockTags.STONE_ORE_REPLACEABLES) && !ore(current);
                Block already=stoneVariant(current);
                if(replaceable||already!=null) targetRock++;
                if(already!=null) existing.merge(already,1,Integer::sum);
                int sy=c.referenceY(y);
                if(sy<c.lower()-depth) continue;
                source.set(c.x(),sy,c.z()); BlockState sampled=chunk.getBlockState(source);
                Block type=stoneVariant(sampled);
                if(ore(sampled)||sampled.is(BlockTags.STONE_ORE_REPLACEABLES)
                    ||sampled.is(BlockTags.DEEPSLATE_ORE_REPLACEABLES)) referenceRock++;
                if(type==null) continue;
                reference.merge(type,1,Integer::sum);
                // Keep the sampled vein's actual relative position and shape where possible.
                if(replaceable) candidates.add(new Candidate(dest.immutable(),type));
            }
        }
        for(var entry:reference.entrySet())
            quota.put(entry.getKey(),deficit(entry.getValue(),referenceRock,targetRock,
                existing.getOrDefault(entry.getKey(),0)));
        int placed=0;
        // Traversal order is fixed by the terrain record; no mutable world RNG or neighbor reads.
        for(Candidate candidate:candidates) {
            int remaining=quota.getOrDefault(candidate.ore(),0);
            if(remaining<=0) continue;
            BlockState current=chunk.getBlockState(candidate.pos());
            if(!current.is(BlockTags.STONE_ORE_REPLACEABLES)||ore(current)) continue;
            chunk.setBlockState(candidate.pos(),candidate.ore().defaultBlockState(),false);
            quota.put(candidate.ore(),remaining-1); placed++;
        }
        return placed;
    }
}
