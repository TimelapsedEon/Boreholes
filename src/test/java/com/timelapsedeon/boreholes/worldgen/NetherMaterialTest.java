package com.timelapsedeon.boreholes.worldgen;
import com.timelapsedeon.boreholes.worldgen.nether.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NetherMaterialTest {
    @Test void liningDoesNotFillTheCanal(){
        var p=new NetherPlan(NetherPlan.Kind.SPINE,0,60,0,500,.6,42,false,NetherConfig.HeartSize.MEDIUM);
        for(var v:SpineAnatomy.model(p)){
            double s=v.scale();
            assertFalse(v.shape(0,1.3*s,0));
            assertFalse(v.canalLining(1.3*s,0));
            assertTrue(v.canalLining(1.3*s,2.7*s+1));
            assertFalse(v.canalLining(1.3*s,2.7*s+2.1));
            assertTrue(v.capDepth()>=1&&v.capDepth()<=3);
            assertNotEquals(Integer.MIN_VALUE,v.dorsalTop());
            assertTrue(v.dorsal(-2*s,10*s,0));
        }
    }
    @Test void connectedLakeOverridesDryAndPartialPools(){
        assertEquals(31,GeodeFluid.poolLevel(20,16,false,31));
        assertEquals(31,GeodeFluid.poolLevel(20,16,true,31));
        assertEquals(45,GeodeFluid.poolLevel(50,16,true,Integer.MIN_VALUE));
        assertEquals(Integer.MIN_VALUE,GeodeFluid.poolLevel(50,16,false,Integer.MIN_VALUE));
    }
}
