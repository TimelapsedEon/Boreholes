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

    @Test void impactRimsFollowLocalGround() {
        var f=new SurfaceFormation(SurfaceFormation.Kind.IMPACT,0,0,64,20,8,false,42);
        for(int x=-80;x<=80;x++) for(int z=-80;z<=80;z++) {
            double r=f.radial(x,z);
            int ground=80+(x+80)/2;
            int target=f.target(x,z,155,ground);
            if(r>=0.68) assertTrue(target-ground<=8, "rim may not become an absolute-height wall");
            if(r>=1) assertEquals(ground,target);
            if(r<0.54) assertTrue(target-ground<=10);
        }
        assertEquals(135,f.target(0,0,155,155));
        assertTrue(f.overlaps(-10,-10,10,10));
        assertFalse(f.overlaps(150,150,170,170));
    }

    @Test void offsetsAreIndependentAndWithinCells() {
        java.util.Set<Integer> xs=new java.util.HashSet<>(),zs=new java.util.HashSet<>();
        boolean unequal=false;
        for(int cx=-20;cx<=20;cx++) for(int cz=-20;cz<=20;cz++) {
            var f=SurfaceFormation.candidate(42,cx,cz);
            if(f==null)continue;
            int x=Math.floorMod(f.x(),512),z=Math.floorMod(f.z(),512);
            assertTrue(x>=128 && x<384 && z>=128 && z<384);
            xs.add(x);zs.add(z);unequal|=x!=z;
        }
        assertTrue(xs.size()>100 && zs.size()>100 && unequal);
    }

    @Test void terrainEligibilityAndLakeShore() {
        var c=new SurfaceFormation(SurfaceFormation.Kind.CALDERA,0,0,85,32,28,true,72);
        assertFalse(c.eligible(c.terrain((x,z)->72),63,-64,320));
        var mountain=c.terrain((x,z)->120+x/3);
        assertTrue(c.eligible(mountain,63,-64,320));
        int base=c.reference(mountain), level=c.poolLevel(base);
        assertTrue(c.target(0,0,base,120)<=level);
        int wet=0;
        for(int x=-100;x<=100;x++) for(int z=-100;z<=100;z++) {
            double r=c.radial(x,z);
            int y=c.target(x,z,base,120+x/3);
            if(c.lavaColumn(x,z) && y<=level) wet++;
            if(r>=0.44 && r<0.48) assertTrue(y>level);
        }
        assertTrue(wet>100);
        var tepui=new SurfaceFormation(SurfaceFormation.Kind.TEPUI,0,0,70,0,40,false,73);
        assertTrue(tepui.eligible(tepui.terrain((x,z)->90+x/12),63,-64,320));
        assertFalse(tepui.eligible(tepui.terrain((x,z)->150+x),63,-64,320));
        assertFalse(tepui.eligible(tepui.terrain((x,z)->220),63,-64,320));
    }

    @Test void ordinaryTepuiHeights() {
        int normal=0,rare=0;
        for(int x=-40;x<=40;x++) for(int z=-40;z<=40;z++) {
            var f=SurfaceFormation.candidate(123,x,z);
            if(f==null || f.kind()!=SurfaceFormation.Kind.TEPUI) continue;
            assertTrue(f.rise()>=25 && f.rise()<=72);
            if(f.rise()>50) rare++; else normal++;
        }
        assertTrue(normal>200 && rare>0 && rare<normal/10);
    }

    @Test void geometryAndRims() {
        for(var kind:SurfaceFormation.Kind.values()) {
            var f=new SurfaceFormation(kind,0,0,80,30,35,true,42);
            int center=f.target(0,0,100,100);
            if(kind==SurfaceFormation.Kind.TEPUI) {
                assertTrue(center>=130 && center<=140);
                assertTrue(f.target(24,0,100,100)>=130);
            } else {
                assertEquals(kind==SurfaceFormation.Kind.CALDERA ? 61 : 70,center);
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
