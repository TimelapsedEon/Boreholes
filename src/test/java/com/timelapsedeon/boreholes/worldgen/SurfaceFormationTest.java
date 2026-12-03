package com.timelapsedeon.boreholes.worldgen;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SurfaceFormationTest {
    @Test void deterministicNonOverlappingAndVaried() {
        int impact=0,caldera=0,tepui=0,wet=0,dry=0;
        for(int cx=-30;cx<=30;cx++) for(int cz=-30;cz<=30;cz++) {
            var f=SurfaceFormation.candidate(42,cx,cz);
            assertEquals(f,SurfaceFormation.candidate(42,cx,cz));
            if(f==null) continue;
            assertTrue(f.x()-f.radius()*1.18>=cx*512);
            assertTrue(f.z()-f.radius()*1.18>=cz*512);
            assertTrue(f.x()+f.radius()*1.18<(cx+1)*512);
            assertTrue(f.z()+f.radius()*1.18<(cz+1)*512);
            assertEquals(100,f.target(f.x()+2*f.radius(),f.z(),100,100));
            assertTrue(f.intersects(f.x()&~15,f.z()&~15));
            assertFalse(f.intersects(f.x()+2*f.radius(),f.z()));
            switch(f.kind()) {
                case IMPACT -> impact++;
                case CALDERA -> { caldera++; if(f.lava()) wet++; else dry++; }
                case TEPUI -> tepui++;
            }
        }
        assertTrue(impact>100 && caldera>100 && tepui>100 && wet>50 && dry>50);
    }

    @Test void geometryAndRims() {
        for(var kind:SurfaceFormation.Kind.values()) {
            var f=new SurfaceFormation(kind,0,0,80,30,35,true,42);
            int center=f.target(0,0,100,100);
            if(kind==SurfaceFormation.Kind.TEPUI) {
                assertTrue(center>=133 && center<=137);
                assertTrue(f.target(24,0,100,100)>=133);
            } else {
                assertEquals(70,center);
                int peak=Integer.MIN_VALUE;
                for(int x=45;x<=80;x++) peak=Math.max(peak,f.target(x,0,100,100));
                assertTrue(peak>=110);
            }
            assertTrue(f.eligible(100,63,-64,320));
            assertFalse(f.eligible(65,63,-64,320));
            assertFalse(f.eligible(300,63,-64,320));
        }
    }
}
