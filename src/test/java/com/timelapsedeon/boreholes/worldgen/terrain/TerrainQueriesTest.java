package com.timelapsedeon.boreholes.worldgen.terrain;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TerrainQueriesTest {
    @Test void boundedAndMemoized() {
        var cache=new TerrainQueries.Bounded<Integer,Integer>(32);
        var calls=new AtomicInteger();
        assertEquals(42,cache.get(1,()->{calls.incrementAndGet();return 42;}));
        assertEquals(42,cache.get(1,()->{calls.incrementAndGet();return -1;}));
        assertEquals(1,calls.get());
        for(int i=0;i<1000;i++){final int n=i;cache.get(i,()->n*3);}
        assertTrue(cache.size()<=32);
        assertEquals(2997,cache.get(999,()->2997));
    }
    @Test void independentCachesAndConcurrentEviction() throws Exception {
        var a=new TerrainQueries.Bounded<Integer,Integer>(64);
        var b=new TerrainQueries.Bounded<Integer,Integer>(64);
        assertEquals(7,a.get(-1,()->7));assertEquals(9,b.get(-1,()->9));
        try(var pool=Executors.newFixedThreadPool(4)){
            var jobs=new java.util.ArrayList<java.util.concurrent.Future<?>>();
            for(int t=0;t<4;t++) jobs.add(pool.submit(()->{
                for(int i=-1000;i<1000;i++){final int n=i;
                    if(n==-1)continue;
                    assertEquals(n*13,a.get(n,()->n*13));
                }
            }));
            for(var job:jobs)job.get();
        }
        assertTrue(a.size()<=64);
    }
}
