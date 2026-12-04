package com.timelapsedeon.boreholes.worldgen.nether;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.material.Fluids;

/** Predict lake contact from immutable base columns, never from neighboring generated chunks. */
public final class GeodeFluid {
    private GeodeFluid(){}
    private record Key(NoiseBasedChunkGenerator generator,int x,int y,int z,int radius,long salt,int min,int max){}
    private static final Cache<RandomState,Cache<Key,Integer>> WORLDS=
        CacheBuilder.newBuilder().weakKeys().maximumSize(16).build();
    public static int poolLevel(int center,int radius,boolean lavaVariant,int lakeLevel){
        int local=lavaVariant?center-(int)(radius*.35):Integer.MIN_VALUE;
        return Math.max(local,lakeLevel);
    }
    public static int level(NetherPlan p,NoiseBasedChunkGenerator gen,LevelHeightAccessor level,RandomState noise){
        int sea=gen.getSeaLevel()-1;
        int min=Math.max(level.getMinBuildHeight(),gen.getMinY());
        int max=Math.min(level.getMaxBuildHeight(),gen.getMinY()+gen.getGenDepth())-1;
        if(sea<min||sea>max||p.y()-p.extent()-4>sea)return Integer.MIN_VALUE;
        var cache=WORLDS.asMap().computeIfAbsent(noise,n->CacheBuilder.newBuilder().maximumSize(256).build());
        var key=new Key(gen,p.x(),p.y(),p.z(),p.extent(),p.salt(),min,max);
        Integer hit=cache.getIfPresent(key);if(hit!=null)return hit;
        var field=p.geode();int result=Integer.MIN_VALUE;
        int pad=p.extent()+3;
        int step=Math.max(3,p.extent()/3);
        outer:for(int dx=-pad;dx<=pad;dx+=step)for(int dz=-pad;dz<=pad;dz+=step){
            if(dx*dx+dz*dz>pad*pad)continue;
            var col=gen.getBaseColumn(p.x()+dx,p.z()+dz,level,noise);
            // A continuous lava column connected to the sea surface establishes the external level.
            for(int y=sea;y>=Math.max(min,p.y()-pad);y--){
                if(!col.getBlock(y).getFluidState().is(Fluids.LAVA))break;
                if(field.field(p.x()+dx+.5,y+.5,p.z()+dz+.5)<0){result=sea;break outer;}
            }
        }
        cache.put(key,result);return result;
    }
}
