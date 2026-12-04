package com.timelapsedeon.boreholes.worldgen;

import com.timelapsedeon.boreholes.worldgen.terrain.DeformationRecord;
import com.timelapsedeon.boreholes.worldgen.geology.OreReconstruction;
import com.timelapsedeon.boreholes.worldgen.geology.Strata;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DeformationTest {
    @Test void boundedUpliftAndReference() {
        var record=new DeformationRecord();
        var c=new DeformationRecord.Column(12,3,90,130,64);
        record.add(c);
        record.add(new DeformationRecord.Column(12,4,90,60,57));
        assertEquals(1,record.uplifted().size());
        assertEquals(66,c.volume());
        assertEquals(66,c.referenceDepth(-64));
        assertEquals(63,c.referenceY(129));
        assertEquals(-2,c.referenceY(64));
        assertEquals(26,DeformationRecord.capDepth(26,90,-64));
        assertEquals(2,DeformationRecord.capDepth(26,-54,-64));
    }
    @Test void deficitsNeverOverwriteOrDoubleExistingDensity() {
        assertEquals(5,OreReconstruction.deficit(10,1000,1000,5));
        assertEquals(0,OreReconstruction.deficit(10,1000,1000,12));
        assertEquals(0,OreReconstruction.deficit(10,0,1000,0));
        assertEquals(5,OreReconstruction.deficit(10,1000,500,0));
    }
    @Test void bandsAreDeterministicAndVaried() {
        var kinds=new java.util.HashSet<Strata.Layer>();
        for(int i=-100;i<=100;i++) kinds.add(Strata.layer(i,73,false));
        assertEquals(4,kinds.size());
        for(int y=0;y<150;y++) {
            int band=Strata.layerIndex(100,y,200,40,73);
            assertEquals(band,Strata.layerIndex(100,y,200,40,73));
            assertTrue(Math.abs(band-Strata.layerIndex(101,y,200,40,73))<=1);
        }
    }
}
