package com.timelapsedeon.boreholes.worldgen.end;

import com.timelapsedeon.boreholes.worldgen.Formation;
import com.timelapsedeon.boreholes.worldgen.terrain.TerrainQueries;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Random;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** End-only immutable terrain predictor, with an invocation-local query cache. */
public final class EndTerrain {
    private final long seed;
    private final NoiseBasedChunkGenerator generator;
    private final LevelHeightAccessor level;
    private final RandomState noise;
    private final HashMap<Long,java.util.function.IntPredicate> columns=new HashMap<>();
    private final HashMap<Long,EndPlan.Peak> peaks=new HashMap<>();
    private static final int GRID=24, RADIUS=36;
    public EndTerrain(long seed,NoiseBasedChunkGenerator generator,LevelHeightAccessor level,RandomState noise){
        this.seed=seed;this.generator=generator;this.level=level;this.noise=noise;
    }
    public int min(){return level.getMinBuildHeight();}
    public int max(){return level.getMaxBuildHeight();}
    public int height(int x,int z){return TerrainQueries.height(generator,x,z,level,noise);}
    private long key(int x,int z){return ((long)x<<32)|(z&0xffffffffL);}
    private boolean air(int x,int y,int z){
        if(y<min()||y>=Math.min(max(),generator.getMinY()+generator.getGenDepth()))return true;
        return columns.computeIfAbsent(key(x,z),k->TerrainQueries.airColumn(generator,x,z,level,noise,min(),Math.min(max(),generator.getMinY()+generator.getGenDepth()))).test(y);
    }
    public int base(int x,int z){
        int h=height(x,z);
        if(h<=min()+4)return min();
        int y=h-1;
        while(y>min()&&!air(x,y,z))y--;
        return y+1;
    }
    private EndPlan.Peak peak(int gx,int gz){
        long key=key(gx,gz);if(peaks.containsKey(key))return peaks.get(key);
        var r=new Random(seed^0x26B139B17L^(gx*341873128712L)^(gz*132897987541L));
        int x=gx*GRID+6+r.nextInt(12),z=gz*GRID+6+r.nextInt(12);
        EndPlan.Peak p=null;
        // A broad land footprint, not tiny detached islands. The central fight island is excluded.
        if(Math.hypot(x,z)>1000&&height(x,z)>min()+45&&height(x+24,z)>min()+35&&height(x-24,z)>min()+35&&height(x,z+24)>min()+35&&height(x,z-24)>min()+35){
            int b=base(x,z),depth=Math.min(24+r.nextInt(37),b-min()-3);
            if(depth>=10)p=new EndPlan.Peak(x,z,b,depth,24+r.nextInt(13),r.nextLong());
        }
        peaks.put(key,p);return p;
    }
    public List<EndPlan.Peak> peaks(int x0,int z0,int x1,int z1){
        var out=new ArrayList<EndPlan.Peak>();
        for(int gx=Math.floorDiv(x0-RADIUS,GRID);gx<=Math.floorDiv(x1+RADIUS,GRID);gx++)
            for(int gz=Math.floorDiv(z0-RADIUS,GRID);gz<=Math.floorDiv(z1+RADIUS,GRID);gz++){
                var p=peak(gx,gz);if(p!=null)out.add(p);
            }
        return out;
    }
    public int lower(int x,int z,int base,List<EndPlan.Peak> list){
        int bottom=base;
        for(var p:list){
            // Attach only where an existing island column has continuous overlapping rock.
            if(base>p.base()+9||base<p.base()-18)continue;
            bottom=Math.min(bottom,p.bottom(x,z));
        }
        return Math.max(min()+3,bottom);
    }
    public boolean solid(int x,int y,int z){
        if(!air(x,y,z))return true;
        if(y>height(x,z)||height(x,z)<=min()+4)return false;
        int b=base(x,z);
        return y<b&&y>=lower(x,z,b,peaks(x,z,x,z));
    }
    public BlockState mineral(int x,int y,int z){
        // Warp two coherent sheets into branching intrusions, evaluated in source space.
        double a=Math.sin(x*.054+Math.sin(z*.036)*1.7+y*.083+seed*.00000001);
        double b=Math.sin(z*.067+Math.sin(x*.043+y*.041)*1.6-y*.072+seed*.000000013);
        double vein=Math.min(Math.abs(a),Math.abs(b));
        double detail=Formation.hash01(x,y,z,seed^0xA31L);
        if(vein<.055&&detail<.10)return Blocks.OCHRE_FROGLIGHT.defaultBlockState();
        if(vein<.055)return b<0?Blocks.OBSIDIAN.defaultBlockState():Blocks.AMETHYST_BLOCK.defaultBlockState();
        if(vein<.12)return detail<.70?Blocks.BLACKSTONE.defaultBlockState():Blocks.OBSIDIAN.defaultBlockState();
        if(vein<.19&&detail<.55)return Blocks.TUFF.defaultBlockState();
        return Blocks.END_STONE.defaultBlockState();
    }
    public BlockState sourceMaterial(int x,int y,int z){
        return air(x,y,z)?mineral(x,y,z):Blocks.END_STONE.defaultBlockState();
    }
    public EndPlan.Blast blast(int cx,int cz){
        var r=new Random(seed^0xEDAA7217L^(cx*341873128712L)^(cz*132897987541L));
        if(r.nextDouble()>.52)return null;
        int x=cx*EndPlan.BLAST_CELL+EndPlan.BLAST_BOUND+2+r.nextInt(EndPlan.BLAST_CELL-2*EndPlan.BLAST_BOUND-4);
        int z=cz*EndPlan.BLAST_CELL+EndPlan.BLAST_BOUND+2+r.nextInt(EndPlan.BLAST_CELL-2*EndPlan.BLAST_BOUND-4);
        if(Math.hypot(x,z)<1100||height(x,z)<min()+40)return null;
        int b=base(x,z),top=height(x,z);var list=peaks(x,z,x,z);
        int bottom=lower(x,z,b,list),mode=r.nextInt(4),rad=24+r.nextInt(12);
        double angle=r.nextDouble()*Math.PI*2,dy;
        int y;
        if(mode==0){y=top-4;dy=.85;}
        else if(mode==1){y=(b+top)/2;dy=.10;}
        else if(mode==2){if(bottom>=b-7)return null;y=bottom+8;dy=-.60;}
        else {y=b-3;dy=-.35;}
        var axis=new EndPlan.V(Math.cos(angle),dy,Math.sin(angle));
        if(y-rad<min())y=min()+rad;
        return EndPlan.blast(x,y,z,rad,axis,r.nextLong(),min(),max());
    }
}
