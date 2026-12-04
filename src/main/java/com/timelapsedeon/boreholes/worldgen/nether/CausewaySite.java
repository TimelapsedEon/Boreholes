package com.timelapsedeon.boreholes.worldgen.nether;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.function.IntFunction;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.material.Fluids;

/** Bounded immutable site results shared by the generator and locator; no live chunks. */
final class CausewaySite {
    private CausewaySite(){}
    private record Key(NoiseBasedChunkGenerator generator,long seed,int cx,int cz,int min,int max){}
    private static final Cache<RandomState,Cache<Key,Optional<NetherPlan>>> SITES=
        CacheBuilder.newBuilder().weakKeys().maximumSize(16).build();
    private interface Column {BlockState at(int x,int y,int z);}
    static NetherPlan find(long seed,int cx,int cz,int x,int z,int length,long salt,NetherConfig.HeartSize size,
            NoiseBasedChunkGenerator gen,LevelHeightAccessor level,RandomState noise){
        var cache=SITES.asMap().computeIfAbsent(noise,n->CacheBuilder.newBuilder().maximumSize(256).build());
        var key=new Key(gen,seed,cx,cz,level.getMinBuildHeight(),level.getMaxBuildHeight());
        var hit=cache.getIfPresent(key);if(hit!=null)return hit.orElse(null);
        Map<Long,IntFunction<BlockState>> columns=new HashMap<>();
        Column col=(a,y,b)->columns.computeIfAbsent(((long)a<<32)^(b&0xffffffffL),
            ignored->{var column=gen.getBaseColumn(a,b,level,noise);return column::getBlock;}).apply(y);
        int sea=gen.getSeaLevel();
        NetherPlan result=null;
        if(sea-1>=Math.max(gen.getMinY(),level.getMinBuildHeight())&&
           sea+48<Math.min(gen.getMinY()+gen.getGenDepth(),level.getMaxBuildHeight()))
            result=search(x,z,length,salt,size,sea,col);
        cache.put(key,Optional.ofNullable(result));return result;
    }
    private static boolean lake(Column c,int x,int z,int sea){
        return c.at(x,sea-1,z).getFluidState().is(Fluids.LAVA)&&c.at(x,sea,z).isAir();
    }
    private static boolean rock(BlockState s){return !s.isAir()&&s.getFluidState().isEmpty();}
    private static NetherPlan search(int x,int z,int length,long salt,NetherConfig.HeartSize size,int sea,Column c){
        var r=new Random(salt^0xB62A1L);int width=CausewayGeometry.width(salt);
        // Continuous perpendicular 51-block diameters, plus a grid across the same surface.
        if(!lake(c,x,z,sea))return null;
        for(int i=-25;i<=25;i++)if(!lake(c,x+i,z,sea)||!lake(c,x,z+i,sea))return null;
        for(int u=-25;u<=25;u+=5)for(int v=-25;v<=25;v+=5)
            if(!lake(c,x+u,z+v,sea))return null;
        int start=r.nextInt(4);
        for(int k=0;k<4;k++){
            int dir=(start+k)%4,dx=dir==0?1:dir==2?-1:0,dz=dir==1?1:dir==3?-1:0;
            for(int d=26;d<=64;d++){
                int ax=x+dx*d,az=z+dz*d;
                if(lake(c,ax,az,sea))continue;
                int y=-1;
                for(int h=sea-1;h<=sea+9;h++)
                    if(rock(c.at(ax,h,az))&&c.at(ax,h+1,az).isAir()&&c.at(ax,h+2,az).isAir()){
                        y=h;break;
                    }
                if(y<0)break;
                // Test the actual full width, including air clearance, at every deck section.
                int span=Math.min(length,d+16);
                if(span<22)break;
                boolean good=true;
                int ahead=CausewayGeometry.lastSupport(span);
                for(int u=1;u<=ahead+1;u++){
                    int px=ax-dx*u,pz=az-dz*u;
                    if(!lake(c,px,pz,sea)){good=false;break;}
                    if(u<=span){
                        int deck=y+CausewayGeometry.rise(u);
                        for(int v=-width/2;v<=width/2;v++){
                            int qx=px+dz*v,qz=pz-dx*v;
                            if(!c.at(qx,deck+1,qz).isAir()||!c.at(qx,deck+2,qz).isAir()||
                               (u>3&&rock(c.at(qx,deck,qz)))){good=false;break;}
                        }
                    }
                    if(!good)break;
                }
                // Verify broad dry start and make sure the anchor doesn't emerge from a wall.
                for(int v=-width/2;good&&v<=width/2;v++){
                    int qx=ax+dz*v,qz=az-dx*v;
                    if(!c.at(qx,y+1,qz).isAir()||!c.at(qx,y+2,qz).isAir())good=false;
                }
                if(good)return new NetherPlan(NetherPlan.Kind.BRIDGE,ax,y,az,span,Math.atan2(-dz,-dx),salt,r.nextBoolean(),size);
                break;
            }
        }
        return null;
    }
}
