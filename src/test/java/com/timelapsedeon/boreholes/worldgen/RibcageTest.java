package com.timelapsedeon.boreholes.worldgen;

import com.timelapsedeon.boreholes.worldgen.fossil.RibcagePlan;
import java.util.EnumMap;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RibcageTest {
    @Test void candidateRangeAndPoseDistribution() {
        var counts=new EnumMap<RibcagePlan.Pose,Integer>(RibcagePlan.Pose.class);
        int total=0;
        for(int x=-60;x<=60;x++) for(int z=-60;z<=60;z++) {
            var p=RibcagePlan.candidate(123456,x,z);if(p==null) continue;
            total++;counts.merge(p.pose(),1,Integer::sum);
            assertEquals(p,RibcagePlan.candidate(123456,x,z));
            assertTrue(p.length()>=60&&p.length()<=100);
            assertTrue(p.width()>=45&&p.width()<=65);
            assertTrue(p.pairs()>=6&&p.pairs()<=10);
            assertTrue(p.x()-x*RibcagePlan.CELL>=128);
        }
        assertTrue(total>5000&&total<7500);
        assertTrue(counts.get(RibcagePlan.Pose.DORSAL)>total*0.40);
        assertTrue(counts.get(RibcagePlan.Pose.LATERAL)>total*0.35);
        assertTrue(counts.get(RibcagePlan.Pose.VENTRAL)<total*0.13);
        assertTrue(counts.get(RibcagePlan.Pose.HILLSIDE)<total*0.08);
    }
    @Test void geometryFitsCellAndMaterialsAgeDownward() {
        for(int i=-50;i<=50;i++) {
            var p=RibcagePlan.candidate(99,i,3);if(p==null)continue;
            int base=p.base((x,z)->90,63,-64,320);
            assertNotEquals(Integer.MIN_VALUE,base);
            var model=p.model(base);
            assertEquals(model,p.model(base));
            assertTrue(model.segments().size()>300);
            assertTrue(model.top()>base+8);
            for(var segment:model.segments()) {
                assertTrue(Math.hypot(segment.a().x()-p.x(),segment.a().z()-p.z())+segment.ra()<RibcagePlan.BOUND);
                assertTrue(Math.hypot(segment.b().x()-p.x(),segment.b().z()-p.z())+segment.rb()<RibcagePlan.BOUND);
            }
            assertEquals(RibcagePlan.Material.BONE,p.material(p.x(),base+30,p.z(),base));
            assertEquals(RibcagePlan.Material.DIORITE,p.material(p.x(),base-30,p.z(),base));
            assertEquals(RibcagePlan.Material.CALCITE,p.material(p.x(),base,p.z(),base));
            assertEquals(Integer.MIN_VALUE,p.base((x,z)->45,63,-64,320));
        }
    }
    @Test void reducedCorePolicy() {
        for(int offset=0;offset<10;offset++) {
            int oldCount=0,newCount=0;
            for(int phase=offset;phase<offset+100;phase++) {
                if((phase&1)==0) oldCount++;
                if(RibcagePlan.glowing(phase)) {
                    newCount++;
                    assertEquals(0,phase&1);
                    assertFalse(RibcagePlan.glowing(phase+1));
                }
            }
            assertEquals(50,oldCount);
            assertEquals(30,newCount);
        }
    }
}
