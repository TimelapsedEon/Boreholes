package com.timelapsedeon.boreholes.worldgen.terrain;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import java.util.BitSet;
import java.util.function.IntPredicate;
import java.util.function.Supplier;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;

/**
 * Memoizes only the immutable base noise queries used by Boreholes. Never stores
 * live chunks, generated block states, formation geometry or a world reference.
 * Each RandomState has a weak identity key; its bounded cache is independent.
 */
public final class TerrainQueries {
    private TerrainQueries() {}
    static final int HEIGHT_LIMIT=32768, COLUMN_LIMIT=512;
    private static final boolean DISABLED=Boolean.getBoolean("boreholes.disableTerrainCache");
    private static final Cache<RandomState, QueryCache> WORLDS=CacheBuilder.newBuilder()
        .weakKeys().maximumSize(16).build();

    // Identity, not a seed or a registry name, distinguishes generators.
    private record HeightKey(NoiseBasedChunkGenerator generator,int min,int max,int x,int z) {
        @Override public boolean equals(Object other) {
            return other instanceof HeightKey k && generator==k.generator
                && min==k.min && max==k.max && x==k.x && z==k.z;
        }
        @Override public int hashCode() {
            int h=System.identityHashCode(generator);
            h=31*h+min;h=31*h+max;h=31*h+x;return 31*h+z;
        }
    }
    private record ColumnKey(HeightKey height,int from,int to) {}

    static final class Bounded<K,V> {
        private final Cache<K,V> cache;
        Bounded(int limit) { cache=CacheBuilder.newBuilder().maximumSize(limit).build(); }
        V get(K key,Supplier<V> compute) {
            V cached=cache.getIfPresent(key);
            if(cached!=null) return cached;
            // Compute outside locks: a racing miss may repeat a deterministic query.
            // Never hold a cache lock while entering Minecraft's generator.
            V result=compute.get();
            cache.put(key,result);
            return result;
        }
        long size() {cache.cleanUp();return cache.size();}
    }
    private static final class QueryCache {
        final Bounded<HeightKey,Integer> heights=new Bounded<>(HEIGHT_LIMIT);
        final Bounded<ColumnKey,IntPredicate> columns=new Bounded<>(COLUMN_LIMIT);
    }
    private static QueryCache cache(RandomState state) {
        return WORLDS.asMap().computeIfAbsent(state,ignored->new QueryCache());
    }
    private static HeightKey key(NoiseBasedChunkGenerator generator,int x,int z,LevelHeightAccessor level) {
        return new HeightKey(generator,level.getMinBuildHeight(),level.getMaxBuildHeight(),x,z);
    }
    public static int height(NoiseBasedChunkGenerator generator,int x,int z,
            LevelHeightAccessor level,RandomState noise) {
        if(DISABLED) return generator.getBaseHeight(x,z,Heightmap.Types.OCEAN_FLOOR_WG,level,noise);
        return cache(noise).heights.get(key(generator,x,z,level),
            ()->generator.getBaseHeight(x,z,Heightmap.Types.OCEAN_FLOOR_WG,level,noise));
    }
    public static IntPredicate airColumn(NoiseBasedChunkGenerator generator,int x,int z,
            LevelHeightAccessor level,RandomState noise,int from,int to) {
        if(DISABLED) {
            var column=generator.getBaseColumn(x,z,level,noise);
            return y->y>=from&&y<to&&column.getBlock(y).isAir();
        }
        return cache(noise).columns.get(new ColumnKey(key(generator,x,z,level),from,to),()->{
            var column=generator.getBaseColumn(x,z,level,noise);
            // Store only immutable-by-encapsulation air flags, not the mutable NoiseColumn.
            var air=new BitSet(Math.max(0,to-from));
            for(int y=from;y<to;y++) if(column.getBlock(y).isAir()) air.set(y-from);
            return y->y>=from&&y<to&&air.get(y-from);
        });
    }
}
