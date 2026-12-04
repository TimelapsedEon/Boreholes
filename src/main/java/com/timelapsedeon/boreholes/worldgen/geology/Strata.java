package com.timelapsedeon.boreholes.worldgen.geology;

import com.timelapsedeon.boreholes.worldgen.geology.GeologyMath.Layer;
import com.timelapsedeon.boreholes.worldgen.SurfaceFormation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;

/** Material policy independent of terrain writes. Banding uses world-space coordinates. */
public final class Strata {
    private Strata() {}
    public enum Host { STONE, TERRACOTTA, SANDSTONE }
    public static boolean sandstone(BlockState s) {
        return s.is(Blocks.SANDSTONE)||s.is(Blocks.RED_SANDSTONE);
    }
    public static boolean soil(BlockState s) {
        return s.is(BlockTags.DIRT)||s.is(BlockTags.SAND)||s.is(Blocks.GRAVEL)
            ||s.is(Blocks.SNOW_BLOCK)||s.is(Blocks.CLAY);
    }
    public static boolean natural(BlockState s) {
        return s.is(BlockTags.BASE_STONE_OVERWORLD)||s.is(BlockTags.TERRACOTTA)
            ||sandstone(s)||soil(s)||s.is(Tags.Blocks.ORES)||s.is(Blocks.CALCITE)
            ||s.is(Blocks.BASALT)||s.is(Blocks.COBBLESTONE)||s.is(Blocks.MOSSY_COBBLESTONE);
    }
    public static Host host(BlockState[] cap) {
        int terracotta=0,sand=0;
        for(BlockState s:cap) {
            if(s.is(BlockTags.TERRACOTTA)) terracotta++;
            if(sandstone(s)||s.is(BlockTags.SAND)) sand++;
        }
        if(terracotta>=3) return Host.TERRACOTTA;
        if(sand>=Math.max(3,cap.length/3)) return Host.SANDSTONE;
        return Host.STONE;
    }
    public static BlockState material(SurfaceFormation plan,Host host,BlockState[] cap,
            int x,int y,int z,int uplift) {
        int index=GeologyMath.layerIndex(x,y,z,uplift,plan.salt());
        Layer layer=GeologyMath.layer(index,plan.salt(),plan.kind()==SurfaceFormation.Kind.CALDERA);
        if(layer==Layer.BASALT) return Blocks.BASALT.defaultBlockState();
        if(layer==Layer.TUFF) return Blocks.TUFF.defaultBlockState();
        if(host==Host.TERRACOTTA) {
            // Repeat real local terracotta layers in their original order, not random colors.
            if(cap.length>0) {
                int n=Math.floorMod(y-(int)Math.round(uplift*0.45),cap.length);
                BlockState candidate=cap[n];
                if(candidate.is(BlockTags.TERRACOTTA)) return candidate;
            }
            if(layer!=Layer.STONE) return Blocks.TERRACOTTA.defaultBlockState();
        }
        if(host==Host.SANDSTONE && layer!=Layer.DIORITE) {
            for(BlockState s:cap) if(s.is(Blocks.RED_SANDSTONE)||s.is(Blocks.RED_SAND))
                return Blocks.RED_SANDSTONE.defaultBlockState();
            return Blocks.SANDSTONE.defaultBlockState();
        }
        return switch(layer) {
            case STONE -> (y<0?Blocks.DEEPSLATE:Blocks.STONE).defaultBlockState();
            case ANDESITE -> Blocks.ANDESITE.defaultBlockState();
            case DIORITE -> Blocks.DIORITE.defaultBlockState();
            case GRANITE -> Blocks.GRANITE.defaultBlockState();
            case BASALT -> Blocks.BASALT.defaultBlockState();
            case TUFF -> Blocks.TUFF.defaultBlockState();
        };
    }
}
