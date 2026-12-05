package com.timelapsedeon.boreholes.worldgen.end;

import com.timelapsedeon.boreholes.worldgen.Formation;
import com.timelapsedeon.boreholes.worldgen.terrain.TerrainQueries;
import java.util.ArrayList;
import java.util.Optional;
import java.util.function.IntPredicate;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import java.util.List;
import java.util.Random;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** End terrain predictor backed by bounded, world-scoped caches of immutable plans and base terrain profiles. */
public final class EndTerrain {
    private final long seed;
    private final NoiseBasedChunkGenerator generator;
    private final LevelHeightAccessor level;
    private final RandomState noise;
    // Immutable plans and noise-derived profiles only. No live chunk or level is retained.
    // Weak RandomState identity isolates worlds; generator identity and bounds isolate contexts.
    private static final Cache<RandomState,Cache<Context,Plans>> WORLDS=
        CacheBuilder.newBuilder().weakKeys().maximumSize(8).build();
    private record Context(NoiseBasedChunkGenerator generator,long seed,int min,int max) {
        @Override public boolean equals(Object o){return o instanceof Context c&&generator==c.generator&&seed==c.seed&&min==c.min&&max==c.max;}
        @Override public int hashCode(){return java.util.Objects.hash(System.identityHashCode(generator),seed,min,max);}
    }
    private record Profile(int base,int bottom){}
    private static final class Plans {
        final Cache<Long,IntPredicate> columns=CacheBuilder.newBuilder().maximumSize(4096).build();
        final Cache<Long,Profile> profiles=CacheBuilder.newBuilder().maximumSize(8192).build();
        final Cache<Long,Optional<EndPlan.Peak>> peaks=CacheBuilder.newBuilder().maximumSize(8192).build();
        final Cache<Long,Optional<EndPlan.Blast>> blasts=CacheBuilder.newBuilder().maximumSize(256).build();
        final Cache<Long,Optional<WhaleModel>> whales=CacheBuilder.newBuilder().maximumSize(32).build();
        final Cache<Long,Optional<EndMonument.Plan>> monuments=CacheBuilder.newBuilder().maximumSize(256).build();
    }
    private final Plans plans;
    private static <K,V> V memo(Cache<K,V> cache,K key,java.util.function.Supplier<V> compute){
        V v=cache.getIfPresent(key);if(v!=null)return v;
        // Do not hold a cache lock while entering the noise generator.
        v=compute.get();cache.put(key,v);return v;
    }
    public record WhaleModel(EndPlan.Whale whale,java.util.Map<Long,List<EndPlan.Bone>> chunks,HarvestSite.Model harvest){
        public List<EndPlan.Bone> bones(int chunkX,int chunkZ){
            return chunks.getOrDefault(((long)chunkX<<32)|(chunkZ&0xffffffffL),List.of());
        }
        public static WhaleModel create(EndPlan.Whale whale){
            var index=new java.util.HashMap<Long,List<EndPlan.Bone>>();
            for(var bone:whale.bones()){
                double pad=Math.max(bone.ra(),bone.rb())+.5;
                int x0=(int)Math.floor(Math.min(bone.a().x(),bone.b().x())-pad);
                int x1=(int)Math.floor(Math.max(bone.a().x(),bone.b().x())+pad);
                int z0=(int)Math.floor(Math.min(bone.a().z(),bone.b().z())-pad);
                int z1=(int)Math.floor(Math.max(bone.a().z(),bone.b().z())+pad);
                for(int cx=Math.floorDiv(x0,16);cx<=Math.floorDiv(x1,16);cx++)
                    for(int cz=Math.floorDiv(z0,16);cz<=Math.floorDiv(z1,16);cz++){
                        long k=((long)cx<<32)|(cz&0xffffffffL);
                        index.computeIfAbsent(k,ignored->new ArrayList<>()).add(bone);
                    }
            }
            index.replaceAll((k,v)->List.copyOf(v));
            return new WhaleModel(whale,java.util.Map.copyOf(index),whale.harvest()?HarvestSite.create(whale):null);
        }
    }
    public WhaleModel whale(int cx,int cz){
        return memo(plans.whales,key(cx,cz),()->Optional.ofNullable(EndPlan.whale(seed,cx,cz,min(),max(),this::height,this::harvestBiome))
            .map(WhaleModel::create)).orElse(null);
    }
    public EndMonument.Plan monument(int cx,int cz){
        return memo(plans.monuments,key(cx,cz),()->Optional.ofNullable(computeMonument(cx,cz))).orElse(null);
    }
    private EndMonument.Plan computeMonument(int cx,int cz){
        var site=EndMonument.site(seed,cx,cz);if(site==null)return null;
        // Respect the entire possible cetacean candidate envelope, including alternate
        // harvest locations, without forcing expensive whale model generation.
        int wcx=Math.floorDiv(site.x(),EndPlan.WHALE_CELL),wcz=Math.floorDiv(site.z(),EndPlan.WHALE_CELL);
        for(int a=wcx-1;a<=wcx+1;a++)for(int b=wcz-1;b<=wcz+1;b++){
            int[] center=EndPlan.whaleCenter(seed,a,b);if(center==null)continue;
            if(Math.hypot(center[0]-site.x(),center[1]-site.z())<EndPlan.WHALE_BOUND+EndMonument.BOUND+24)return null;
            // All outer alternate harvest centers lie inside ±512 around lattice midpoint.
            if(Math.hypot(center[0],center[1])>1200){
                int midX=a*EndPlan.WHALE_CELL+EndPlan.WHALE_CELL/2,midZ=b*EndPlan.WHALE_CELL+EndPlan.WHALE_CELL/2;
                double dx=Math.max(0,Math.abs(site.x()-midX)-512),dz=Math.max(0,Math.abs(site.z()-midZ)-512);
                if(Math.hypot(dx,dz)<EndPlan.WHALE_BOUND+EndMonument.BOUND+24)return null;
            }
        }
        return EndMonument.plan(site,min(),max(),this::height);
    }
    private static final int GRID=56, RADIUS=40;
    public EndTerrain(long seed,NoiseBasedChunkGenerator generator,LevelHeightAccessor level,RandomState noise){
        this.seed=seed;this.generator=generator;this.level=level;this.noise=noise;
        Cache<Context,Plans> contexts=WORLDS.asMap().computeIfAbsent(noise,ignored->CacheBuilder.newBuilder().maximumSize(2).build());
        plans=contexts.asMap().computeIfAbsent(new Context(generator,seed,min(),max()),ignored->new Plans());
    }
    public int min(){return level.getMinBuildHeight();}
    public int max(){return level.getMaxBuildHeight();}
    public int height(int x,int z){return TerrainQueries.height(generator,x,z,level,noise);}
    private int harvestBiome(int x,int z){
        var b=generator.getBiomeSource().getNoiseBiome(net.minecraft.core.QuartPos.fromBlock(x),0,net.minecraft.core.QuartPos.fromBlock(z),noise.sampler());
        if(b.is(net.minecraft.world.level.biome.Biomes.SMALL_END_ISLANDS))return 2;
        if(b.is(net.minecraft.world.level.biome.Biomes.END_BARRENS))return 1;
        return 0;
    }
    private long key(int x,int z){return ((long)x<<32)|(z&0xffffffffL);}
    private boolean air(int x,int y,int z){
        if(y<min()||y>=Math.min(max(),generator.getMinY()+generator.getGenDepth()))return true;
        return memo(plans.columns,key(x,z),()->TerrainQueries.airColumn(generator,x,z,level,noise,min(),Math.min(max(),generator.getMinY()+generator.getGenDepth()))).test(y);
    }
    public int base(int x,int z){
        int h=height(x,z);
        if(h<=min()+4)return min();
        int y=h-1;
        while(y>min()&&!air(x,y,z))y--;
        return y+1;
    }
    private EndPlan.Peak peak(int gx,int gz){
        return memo(plans.peaks,key(gx,gz),()->Optional.ofNullable(computePeak(gx,gz))).orElse(null);
    }
    private EndPlan.Peak computePeak(int gx,int gz){
        var r=new Random(seed^0x26B139B17L^(gx*341873128712L)^(gz*132897987541L));
        int x=gx*GRID+18+r.nextInt(20),z=gz*GRID+18+r.nextInt(20);
        EndPlan.Peak p=null;
        // A broad land footprint, not tiny detached islands. The central fight island is excluded.
        if(Math.hypot(x,z)>1000&&height(x,z)>min()+45&&height(x+24,z)>min()+35&&height(x-24,z)>min()+35&&height(x,z+24)>min()+35&&height(x,z-24)>min()+35){
            int b=base(x,z),depth=Math.min(26+r.nextInt(38),b-min()-3);
            if(depth>=10)p=new EndPlan.Peak(x,z,b,depth,15+r.nextInt(22),r.nextLong());
        }
        return p;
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
            // Outside a peak's actual footprint it contributes ZERO relief. The old
            // absolute-base comparison extended whole slabs even beyond the peak radius.
            int relief=p.base()-p.bottom(x,z);
            if(relief<=0)continue;
            if(base>p.base()+16||base<p.base()-20)continue;
            // Keep tips pointed even where neighboring native columns approach the void floor.
            double fraction=relief/(double)p.depth();
            int available=Math.min(p.depth(),Math.max(0,base-min()-3));
            bottom=Math.min(bottom,base-(int)Math.round(available*fraction));
        }
        return Math.max(min()+3,bottom);
    }
    public boolean solid(int x,int y,int z){
        if(!air(x,y,z))return true;
        if(y>height(x,z)||height(x,z)<=min()+4)return false;
        Profile p=memo(plans.profiles,key(x,z),()->{
            int b=base(x,z);return new Profile(b,lower(x,z,b,peaks(x,z,x,z)));
        });
        return y<p.base()&&y>=p.bottom();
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
        // The same world-space mineral field dresses the exposed cavity wall and
        // follows the inverse-transformed ejecta into the void.
        return mineral(x,y,z);
    }
    public EndPlan.Blast blast(int cx,int cz){
        return memo(plans.blasts,key(cx,cz),()->Optional.ofNullable(computeBlast(cx,cz))).orElse(null);
    }
    private EndPlan.Blast computeBlast(int cx,int cz){
        var r=new Random(seed^0xEDAA7217L^(cx*341873128712L)^(cz*132897987541L));
        if(r.nextDouble()>.67)return null;
        int x=cx*EndPlan.BLAST_CELL+EndPlan.BLAST_BOUND+2+r.nextInt(EndPlan.BLAST_CELL-2*EndPlan.BLAST_BOUND-4);
        int z=cz*EndPlan.BLAST_CELL+EndPlan.BLAST_BOUND+2+r.nextInt(EndPlan.BLAST_CELL-2*EndPlan.BLAST_BOUND-4);
        if(Math.hypot(x,z)<1100||height(x,z)<min()+40)return null;
        int b=base(x,z),top=height(x,z);var list=peaks(x,z,x,z);
        int bottom=lower(x,z,b,list),mode=r.nextInt(4);
        double rad=(11+r.nextInt(32))/2.0; // diameter 11–42, largest = 60% of previous maximum
        double angle=r.nextDouble()*Math.PI*2,dy;
        int y;
        if(mode==0){y=top-2;dy=2.0;}
        else if(mode==1){y=(b+top)/2;dy=.10;}
        else if(mode==2&&bottom<b-5){y=bottom+Math.max(2,(int)(rad*.20));dy=-.75;}
        else {y=b-2;dy=-.45;}
        // Favor an outward-facing slope for the lateral and underside cases.
        if(mode!=0){
            int lowest=Integer.MAX_VALUE;double start=angle;
            for(int i=0;i<8;i++){
                double a=start+i*Math.PI/4;
                int h=height(x+(int)Math.round((rad+20)*Math.cos(a)),z+(int)Math.round((rad+20)*Math.sin(a)));
                if(h<lowest){lowest=h;angle=a;}
            }
        }
        y=Math.max(min()+3,y);
        var axis=new EndPlan.V(Math.cos(angle),dy,Math.sin(angle));
        return EndPlan.blast(x,y,z,rad,axis,r.nextLong(),min(),max());
    }
}
