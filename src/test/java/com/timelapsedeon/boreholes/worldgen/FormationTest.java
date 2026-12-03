package com.timelapsedeon.boreholes.worldgen;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FormationTest {
    @Test void slopesAndCylinder() {
        for(double rise:new double[]{2,1,0.5}) {
            Formation f=Formation.shaft(0,70,0,0,rise,60,10,123);
            assertEquals(rise,-f.dy()/f.dx(),1e-9);
            assertTrue(f.contains(f.dx()*10,70+f.dy()*10,0));
            assertFalse(f.contains(f.dx()*10,70+f.dy()*10,14));
            assertFalse(f.contains(f.dx()*(f.end()+5),70+f.dy()*(f.end()+5),0));
        }
    }

    @Test void surfaceOpeningAndSphere() {
        Formation f=Formation.cenote(0,70,0,24,18,123);
        assertTrue(f.contains(0,70,0));
        assertTrue(f.contains(0,52,0));
        assertFalse(f.contains(27,52,0));
    }

    @Test void deterministicAndBounded() {
        boolean trio=false, cenote=false, single=false;
        for(long seed=0;seed<1000;seed++) {
            var a=FormationPlanner.plan(0,0,-64,63,seed,(x,z)->140,(x,z)->y->false);
            assertEquals(a,FormationPlanner.plan(0,0,-64,63,seed,(x,z)->140,(x,z)->y->false));
            if(a.size()==3) {
                trio=true;
                assertEquals(a.get(0).dx(),a.get(1).dx(),1e-9);
                assertEquals(a.get(0).dy(),a.get(2).dy(),1e-9);
            }
            if(a.size()==1) { cenote|=a.getFirst().cenote(); single|=!a.getFirst().cenote(); }
            for(var f:a) {
                assertTrue(f.minX()>=-128 && f.maxX()<=128 && f.minZ()>=-128 && f.maxZ()<=128);
                assertTrue(f.radius()>=5);
            }
        }
        assertTrue(trio && cenote && single);
    }

    @Test void caveBiasAndOceanExclusion() {
        long seed=0;
        while(!FormationPlanner.plan(0,0,-64,63,seed,(x,z)->80,(x,z)->y->false).getFirst().cenote()) seed++;
        var isolated=FormationPlanner.plan(0,0,-64,63,seed,(x,z)->80,(x,z)->y->false).getFirst();
        var connected=FormationPlanner.plan(0,0,-64,63,seed,(x,z)->80,(x,z)->y->y==80-(int)(isolated.radius()*1.7)).getFirst();
        assertTrue(connected.y()<isolated.y());
        assertTrue(FormationPlanner.plan(0,0,-64,63,seed,(x,z)->58,(x,z)->y->false).isEmpty());
    }

    @Test void hashRange() {
        for(int x=-100;x<100;x++) {
            double h=Formation.hash01(x,42,-x,3);
            assertTrue(h>=0 && h<1);
        }
    }
}
