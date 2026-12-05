package com.timelapsedeon.boreholes.worldgen;
import com.timelapsedeon.boreholes.worldgen.end.EndMonument;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class EndMonumentTest {
    @Test void bothFamiliesDeterministicAndFit(){
        for(var kind:EndMonument.Kind.values()){
            int accepted=0;
            for(int salt=0;salt<20;salt++){
                var site=new EndMonument.Site(kind,6000,-4000,85,salt);
                var p=EndMonument.plan(site,0,256,(x,z)->0);
                if(p==null)continue;accepted++;
                assertEquals(p,EndMonument.plan(site,0,256,(x,z)->0));
                assertTrue(p.y()-p.vertical()>=6);
                assertTrue(p.y()+p.vertical()<256);
                assertTrue(p.radius()<=EndMonument.BOUND);
                assertTrue(p.rings().size()>=1);
                if(kind==EndMonument.Kind.ORRERY){
                    assertTrue(p.rings().size()>=3);
                    assertFalse(p.arms().isEmpty());
                    assertEquals(EndMonument.Material.OBSIDIAN,p.material(p.x(),p.y(),p.z()));
                    assertEquals(EndMonument.Material.IRON,p.material(p.x()+5,p.y(),p.z()));
                }else{
                    assertTrue(p.arms().isEmpty());
                    assertEquals(EndMonument.Material.NONE,p.material(p.x(),p.y(),p.z()));
                    assertTrue(p.rings().get(0).arcs().stream().anyMatch(a->a.shift().length()>0));
                }
            }
            assertTrue(accepted>10);
        }
    }
    @Test void sharedMonumentSpacing(){
        for(int seed=0;seed<8;seed++){
            var sites=new java.util.ArrayList<EndMonument.Site>();
            for(int x=-5;x<=5;x++)for(int z=-5;z<=5;z++){
                var s=EndMonument.site(seed,x,z);if(s!=null)sites.add(s);
            }
            for(int i=0;i<sites.size();i++)for(int j=i+1;j<sites.size();j++){
                var a=sites.get(i);var b=sites.get(j);
                assertTrue(Math.hypot(a.x()-b.x(),a.z()-b.z())>=EndMonument.MIN_SPACING);
            }
        }
    }
    @Test void noOverlapBetweenNeighboringCandidateEnvelopes(){
        for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++){
            var a=EndMonument.site(71,x,z);
            if(a==null)continue;
            assertTrue(a.x()-EndMonument.BOUND>=x*EndMonument.CELL);
            assertTrue(a.x()+EndMonument.BOUND<(x+1)*EndMonument.CELL);
            assertTrue(a.z()-EndMonument.BOUND>=z*EndMonument.CELL);
            assertTrue(a.z()+EndMonument.BOUND<(z+1)*EndMonument.CELL);
        }
    }
}
