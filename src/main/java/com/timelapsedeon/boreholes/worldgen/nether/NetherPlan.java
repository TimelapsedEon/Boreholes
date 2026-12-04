package com.timelapsedeon.boreholes.worldgen.nether;

import com.timelapsedeon.boreholes.worldgen.Formation;
import com.timelapsedeon.boreholes.worldgen.fossil.RibcagePlan.Point;
import com.timelapsedeon.boreholes.worldgen.fossil.RibcagePlan.Segment;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;

/** One bounded candidate per family/cell. All decisions use immutable base terrain and world coordinates. */
public record NetherPlan(Kind kind,int x,int y,int z,int extent,double yaw,long salt,
                         boolean variant,NetherConfig.HeartSize heartSize) {
    public enum Kind {
        HEART("nether_heart",512,40), GEODE("hell_geode",512,40),
        BRIDGE("forsaken_causeway",512,160), SPINE("nether_spine",1024,310);
        public final String id; public final int cell,bound;
        Kind(String id,int cell,int bound){this.id=id;this.cell=cell;this.bound=bound;}
    }
    public boolean overlaps(int x0,int z0,int x1,int z1) {
        return x+kind.bound>=x0&&x-kind.bound<=x1&&z+kind.bound>=z0&&z-kind.bound<=z1;
    }
    public static NetherPlan candidate(long seed,Kind k,int cx,int cz,NoiseBasedChunkGenerator gen,
            LevelHeightAccessor level,RandomState noise) {
        return candidate(seed,k,cx,cz,gen,level,noise,null,null);
    }
    public static NetherPlan candidate(long seed,Kind k,int cx,int cz,NoiseBasedChunkGenerator gen,
            LevelHeightAccessor level,RandomState noise,Integer chunkX,Integer chunkZ) {
        var r=new Random(seed^((long)(k.ordinal()+1)*0x9E3779B97F4A7C15L)^
                         (cx*341873128712L)^(cz*132897987541L));
        if(r.nextDouble()>=0.65) return null;
        int margin=k.bound+2;
        int x=cx*k.cell+margin+r.nextInt(k.cell-2*margin);
        int z=cz*k.cell+margin+r.nextInt(k.cell-2*margin);
        if(chunkX!=null&&(x+k.bound<chunkX||x-k.bound>chunkX+15||z+k.bound<chunkZ||z-k.bound>chunkZ+15))return null;
        int low=Math.max(level.getMinBuildHeight(),gen.getMinY())+6;
        int high=Math.min(level.getMaxBuildHeight(),gen.getMinY()+gen.getGenDepth())-7;
        if(high-low<48) return null;
        double yaw=r.nextDouble()*Math.PI*2;
        long salt=r.nextLong();
        var size=NetherConfig.HEART_SIZE.get();
        int extent=switch(k){case HEART->size.height;case GEODE->13+r.nextInt(8);
            case BRIDGE->22+r.nextInt(27);case SPINE->250+r.nextInt(251);};
        if(k==Kind.SPINE) {
            int y=Math.max(low+15,Math.min(high-15,gen.getSeaLevel()+18+r.nextInt(26)));
            return new NetherPlan(k,x,y,z,extent,yaw,salt,false,size);
        }
        if(k==Kind.BRIDGE) return CausewaySite.find(seed,cx,cz,x,z,extent,salt,size,gen,level,noise);
        var column=gen.getBaseColumn(x,z,level,noise);
        if(k==Kind.HEART) {
            int half=size.height/2, best=-1, span=0;
            for(int i=low;i<=high;) {
                if(!column.getBlock(i).isAir()){i++;continue;}
                int a=i;while(i<=high&&column.getBlock(i).isAir())i++;
                if(i-a>=size.height+5&&i-a>span){span=i-a;best=(a+i-1)/2;}
            }
            if(best<0)return null;
            var biome=gen.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x),QuartPos.fromBlock(best),
                QuartPos.fromBlock(z),noise.sampler());
            if(!biome.is(Biomes.BASALT_DELTAS)&&r.nextDouble()>=0.18)return null;
            for(int[] offset:new int[][]{{size.width/2,0},{-size.width/2,0},{0,size.depth/2},{0,-size.depth/2}}) {
                var c=gen.getBaseColumn(x+offset[0],z+offset[1],level,noise);
                for(int dy=-half;dy<=half;dy+=Math.max(1,half))
                    if(!c.getBlock(best+dy).isAir())return null;
            }
            return new NetherPlan(k,x,best,z,extent,yaw,salt,r.nextBoolean(),size);
        }
        if(k==Kind.GEODE) {
            int ry=(int)Math.ceil(extent/1.1)+4;
            int a=low+ry,b=high-ry;
            if(b<a)return null;
            int best=-1,score=-1;
            for(int i=0;i<12;i++){
                int y=a+r.nextInt(b-a+1),s=0;
                for(int dy=-ry;dy<=ry;dy+=4) {
                    var block=column.getBlock(y+dy);
                    if(!block.isAir()&&block.getFluidState().isEmpty())s++;
                }
                if(s>score){best=y;score=s;}
            }
            if(score<Math.max(3,ry/4))return null;
            return new NetherPlan(k,x,best,z,extent,yaw,salt,
                r.nextDouble()<NetherConfig.GEODE_LAVA.get(),size);
        }
        return null;
    }
    public Formation geode(){return Formation.cenote(x,y,z,extent,0,salt);}
    private static double sq(double v){return v*v;}
    /** Identical normalized anatomy and palette at every instance of a given size. */
    public boolean heart(int dx,int dy,int dz) {
        double u=dx/(heartSize.width/2.0),v=dy/(heartSize.height/2.0),w=dz/(heartSize.depth/2.0);
        if(Math.abs(dx)>heartSize.width/2||Math.abs(dy)>heartSize.height/2||Math.abs(dz)>heartSize.depth/2)return false;
        double taper=0.72+0.28*Math.max(0,Math.min(1,(v+0.85)/1.3));
        boolean body=sq((u+0.13+0.12*v)/(0.80*taper))+sq((v+0.14)/0.81)+sq(w/(0.91*taper))<=1
                  ||sq((u-0.36)/0.54)+sq((v-0.10)/0.57)+sq((w+0.09)/0.76)<=1;
        boolean vessel=v>=0.32&&v<=0.95&&(sq((u+0.28-0.20*v)/0.23)+sq((w-0.12)/0.26)<=1
                    ||sq((u-0.30+0.12*v)/0.20)+sq((w+0.24)/0.24)<=1);
        return body||vessel;
    }
    public int[] drip() {
        var options=new ArrayList<int[]>();
        for(int dx=-heartSize.width/2;dx<=heartSize.width/2;dx++)
            for(int dz=-heartSize.depth/2;dz<=heartSize.depth/2;dz++)
                for(int dy=-heartSize.height/2;dy<=0;dy++)
                    if(heart(dx,dy,dz)&&!heart(dx,dy-1,dz)){options.add(new int[]{dx,dy,dz});break;}
        return options.get(new Random(salt^0xADF31L).nextInt(options.size()));
    }
    private Point point(double along,double across,double up) {
        return new Point(x+along*Math.cos(yaw)-across*Math.sin(yaw),y+up,
                         z+along*Math.sin(yaw)+across*Math.cos(yaw));
    }
    Point spine(double t) {
        double a=(t-.5)*extent;
        return point(a,13*Math.sin(t*Math.PI*2)+8*Math.sin(t*Math.PI*4),
                     11*Math.sin(t*Math.PI*2+0.4)+5*Math.sin(t*Math.PI*5));
    }
    public List<Segment> segments() {
        var out=new ArrayList<Segment>();
        if(kind!=Kind.SPINE)return out;
        int count=Math.max(20,extent/13);
        for(int i=0;i+1<count;i++){
            Point a=spine(i/(double)(count-1)),b=spine((i+1.0)/(count-1));
            out.add(new Segment(new Point(a.x(),a.y()-4,a.z()),new Point(b.x(),b.y()-4,b.z()),
                2.1,2.1,false,-1,0));
        }
        return out;
    }
}
