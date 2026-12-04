package com.timelapsedeon.boreholes.worldgen;
import com.timelapsedeon.boreholes.worldgen.nether.NetherPlan;
import com.timelapsedeon.boreholes.worldgen.nether.NetherConfig;
import com.timelapsedeon.boreholes.worldgen.fossil.SkeletalMath;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NetherPrototypeTest {
    @Test void heartGeometryAndSourceAreDeterministic(){
        for(var size:NetherConfig.HeartSize.values()){
            var a=new NetherPlan(NetherPlan.Kind.HEART,0,70,0,size.height,0,42,false,size);
            var b=new NetherPlan(NetherPlan.Kind.HEART,500,80,100,size.height,1,77,true,size);
            assertTrue(a.heart(0,0,0));
            assertTrue(a.heart(1,0,0));
            assertTrue(a.heart(-1,0,0));
            for(int x=-size.width/2;x<=size.width/2;x++)
                for(int y=-size.height/2;y<=size.height/2;y++)
                    for(int z=-size.depth/2;z<=size.depth/2;z++)assertEquals(a.heart(x,y,z),b.heart(x,y,z));
            var d=a.drip();assertArrayEquals(d,a.drip());
            assertTrue(a.heart(d[0],d[1],d[2]));assertFalse(a.heart(d[0],d[1]-1,d[2]));
        }
    }
    @Test void segmentMetricAndSpineBounds(){
        assertEquals(0,SkeletalMath.distance(3,0,0,6,0,0,36,2,2),1e-12);
        assertEquals(1,SkeletalMath.distance(3,2,0,6,0,0,36,2,2),1e-12);
        var p=new NetherPlan(NetherPlan.Kind.SPINE,0,60,0,500,1,42,false,NetherConfig.HeartSize.MEDIUM);
        for(var s:p.segments()){
            assertTrue(Math.abs(s.a().x())+s.ra()<p.kind().bound);
            assertTrue(Math.abs(s.b().z())+s.rb()<p.kind().bound);
        }
        assertEquals(p.segments(),p.segments());
    }
}
