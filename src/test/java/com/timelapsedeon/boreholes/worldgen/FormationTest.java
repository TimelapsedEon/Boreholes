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
        while(FormationPlanner.kind(seed)!=FormationPlanner.Kind.CENOTE) seed++;
        var isolated=FormationPlanner.plan(0,0,-64,63,seed,(x,z)->80,(x,z)->y->false).getFirst();
        var connected=FormationPlanner.plan(0,0,-64,63,seed,(x,z)->80,(x,z)->y->y==80-(int)(isolated.radius()*1.7)).getFirst();
        assertTrue(connected.y()<isolated.y());
        assertTrue(FormationPlanner.plan(0,0,-64,63,seed,(x,z)->58,(x,z)->y->false).isEmpty());
    }

    @Test void depthsAndGiantVariants() {
        boolean giantShaft=false,giantCenote=false,bedrock=false,ordinary=false;
        // Spread seed samples across long space rather than relying on adjacent Random seeds.
        var rng=new java.util.Random(51);
        for(int i=0;i<12000;i++) {
            long seed=rng.nextLong();
            int surface=70+i%245;
            var shapes=FormationPlanner.plan(0,0,-64,63,seed,(x,z)->surface,(x,z)->y->false);
            for(var f:shapes) {
                assertTrue(f.minX()>=-128 && f.maxX()<=128 && f.minZ()>=-128 && f.maxZ()<=128);
                if(f.cenote()) {
                    if(f.giant()) {
                        giantCenote=true;
                        assertTrue(f.radius()>=52 && f.radius()<=60);
                        assertTrue(f.contains(f.x(),surface,f.z()));
                        assertTrue(f.poolLevel(-64)>f.basinBottom());
                        assertTrue(f.poolLevel(-64)<f.y());
                        assertFalse(f.contains(f.x()+64.01,f.y(),f.z()));
                    }
                } else {
                    double fraction=-f.dy()*f.end()/(surface+64.0);
                    if(f.giant()) {
                        giantShaft=true;
                        assertEquals(-1,f.dy(),1e-9);
                        assertEquals(0,f.dx(),1e-9);
                        assertTrue(f.radius()>=27 && f.radius()<=30);
                        assertTrue(fraction>=0.60-1e-9 && fraction<=1.0+1e-9);
                        bedrock |= Math.abs(fraction-1)<1e-9;
                    } else {
                        ordinary=true;
                        assertTrue(fraction>=0.40-1e-9 && fraction<=0.85+1e-9);
                        assertTrue(f.end()*Math.hypot(f.dx(),f.dz())<=94+1e-9);
                    }
                }
            }
        }
        assertTrue(giantShaft && giantCenote && bedrock && ordinary);
    }

    @Test void onlyGiantVerticalShaftHasCore() {
        var giant=Formation.shaft(0,90,0,0,Double.POSITIVE_INFINITY,120,30,42);
        assertTrue(giant.openCore(0,90,0));
        assertTrue(giant.openCore(6,-25,0));
        assertFalse(giant.openCore(12,-25,0));
        assertFalse(giant.openCore(0,-40,0));
        assertFalse(Formation.cenote(0,90,0,60,35,42).openCore(0,75,0));
        assertFalse(Formation.shaft(0,90,0,0,2,60,10,42).openCore(0,90,0));
    }

    @Test void hashRange() {
        for(int x=-100;x<100;x++) {
            double h=Formation.hash01(x,42,-x,3);
            assertTrue(h>=0 && h<1);
        }
    }
}
