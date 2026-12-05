package com.timelapsedeon.boreholes.worldgen;
import com.timelapsedeon.boreholes.worldgen.end.EndPlan;
import com.timelapsedeon.boreholes.worldgen.end.EndTerrain;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class EndSpatialIndexTest {
    @Test void spatialIndexMatchesRasterizerBoundsAndOrder(){
        var w=new EndPlan.Whale(-231,175,519,460,1.2,2.8,.08,false,17);
        var bones=w.bones();var indexed=EndTerrain.WhaleModel.create(w);
        for(int cx=-34;cx<=5;cx++)for(int cz=13;cz<=53;cz++){
            final int x=cx*16,z=cz*16;
            var expected=bones.stream().filter(b->{
                double p=Math.max(b.ra(),b.rb())+.5;
                return Math.floor(Math.min(b.a().x(),b.b().x())-p)<=x+15
                    &&Math.floor(Math.max(b.a().x(),b.b().x())+p)>=x
                    &&Math.floor(Math.min(b.a().z(),b.b().z())-p)<=z+15
                    &&Math.floor(Math.max(b.a().z(),b.b().z())+p)>=z;
            }).toList();
            assertEquals(expected,indexed.bones(cx,cz));
        }
    }
}
