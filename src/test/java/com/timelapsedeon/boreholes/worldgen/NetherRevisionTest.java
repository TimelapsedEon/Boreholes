package com.timelapsedeon.boreholes.worldgen;

import com.timelapsedeon.boreholes.worldgen.nether.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NetherRevisionTest {
    @Test void actualVertebralCanalAndDorsalProcess(){
        var p=new NetherPlan(NetherPlan.Kind.SPINE,0,60,0,500,.6,42,false,NetherConfig.HeartSize.MEDIUM);
        var v=SpineAnatomy.model(p).get(5);
        double s=v.scale();
        assertTrue(v.shape(0,-4*s,0));
        assertFalse(v.shape(0,1.3*s,0));
        assertTrue(v.shape(-2*s,10*s,0));
        assertTrue(v.shape(0,1*s,5*s));
        assertEquals(0,v.tx()*v.ux()+v.ty()*v.uy()+v.tz()*v.uz(),1e-9);
        assertEquals(1,v.ux()*v.ux()+v.uy()*v.uy()+v.uz()*v.uz(),1e-9);
        assertEquals(SpineAnatomy.model(p),SpineAnatomy.model(p));
    }
    @Test void causewayRisesAndEndsBeforeOrphanPiers(){
        for(long salt=1;salt<100;salt++){
            int w=CausewayGeometry.width(salt);
            assertTrue(w==7||w==9||w==11);
            var p=new NetherPlan(NetherPlan.Kind.BRIDGE,0,32,0,38,0,salt,true,NetherConfig.HeartSize.MEDIUM);
            assertTrue(CausewayGeometry.deck(p,0,0));
            assertTrue(CausewayGeometry.deck(p,20,w/2));
            assertFalse(CausewayGeometry.deck(p,39,0));
            assertTrue(CausewayGeometry.lastSupport(38)>38);
            assertTrue(CausewayGeometry.rise(38)>CausewayGeometry.rise(10));
        }
    }
}
