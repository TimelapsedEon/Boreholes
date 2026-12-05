package com.timelapsedeon.boreholes.worldgen;
import com.timelapsedeon.boreholes.worldgen.end.EndPlan;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class EndPrototypeTest {
    @Test void shardsAreDisconnectedAndSourceInsideCavity(){
        for(int i=0;i<50;i++){
            var b=EndPlan.blast(2000,80,2000,30,new EndPlan.V(1,-.4,0),i,0,256);
            assertFalse(b.shards().isEmpty());
            assertEquals(b,EndPlan.blast(2000,80,2000,30,new EndPlan.V(1,-.4,0),i,0,256));
            for(var a:b.shards()){
                assertTrue(b.cavity(a.source().x(),a.source().y(),a.source().z()));
                assertTrue(a.destination().sub(new EndPlan.V(b.x(),b.y(),b.z())).length()>b.radius()+a.radius());
                for(var s:b.shards())if(a!=s)assertTrue(a.destination().sub(s.destination()).length()>=a.radius()+s.radius()+5-1e-8);
            }
        }
    }
    @Test void gradientEndpointsAndDeterminism(){
        for(int i=0;i<100;i++){
            assertEquals(0,EndPlan.palette(0,i,0,0,1));
            assertEquals(5,EndPlan.palette(1,i,0,0,1));
            assertEquals(EndPlan.palette(.51,i,0,0,1),EndPlan.palette(.51,i,0,0,1));
        }
    }
    @Test void whaleGeometryFitsWorldAndVaries(){
        int count=0;var lengths=new java.util.HashSet<Integer>();
        for(int x=-5;x<=5;x++)for(int z=-5;z<=5;z++){
            var w=EndPlan.whale(43,x,z,0,256,(a,b)->0);
            if(w==null)continue;
            count++;lengths.add(w.length());assertEquals(w.bones(),w.bones());
            for(var bone:w.bones())for(var p:new EndPlan.V[]{bone.a(),bone.b()}){
                assertTrue(p.y()-Math.max(bone.ra(),bone.rb())>=4);
                assertTrue(p.y()+Math.max(bone.ra(),bone.rb())<252);
            }
        }
        assertTrue(count>5);assertTrue(lengths.size()>3);
    }
    @Test void hangingPeaksTaper(){
        var p=new EndPlan.Peak(0,0,70,50,30,1);
        assertEquals(20,p.bottom(0,0));
        assertTrue(p.bottom(20,0)>p.bottom(0,0));
        assertEquals(70,p.bottom(60,0));
    }
}
