package com.timelapsedeon.boreholes.worldgen;
import com.timelapsedeon.boreholes.worldgen.end.EndPlan;
import com.timelapsedeon.boreholes.worldgen.end.HarvestSite;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class HarvestSiteTest {
    @Test void harvestFitsVanillaEnvelopeAndContainsCamp(){
        for(double curl:new double[]{3.7,4.9}){
            var w=EndPlan.fitHarvest(6000,-8000,500,1.2,curl,19,0,256);
            assertNotNull(w);assertTrue(w.harvest());
            var site=HarvestSite.create(w);
            var bounds=site.bounds();
            assertTrue(bounds.minY()>=8);assertTrue(bounds.maxY()<=248);
            assertTrue(w.axis(0).y()>w.axis(.55).y()+100);
            assertTrue(site.nodes().stream().anyMatch(n->n.role()==HarvestSite.Role.CAMP));
            assertTrue(site.nodes().stream().anyMatch(n->n.role()==HarvestSite.Role.RIB));
            assertEquals(site,HarvestSite.create(w));
            boolean wool=false,rail=false,work=false,ender=false,chest=false;
            assertFalse(site.shafts().isEmpty());
            for(var shaft:site.shafts()){
                for(int y=shaft.low()+1;y<=shaft.high()+1;y++){
                    var q=new net.minecraft.core.BlockPos(shaft.x(),y,shaft.z());
                    assertTrue(site.rung(q),"missing rung "+q);
                    assertTrue(site.state(q.east()).is(Blocks.PURPUR_PILLAR),"missing backing "+q);
                }
                for(int y:new int[]{shaft.low(),shaft.high()}){
                    var q=new net.minecraft.core.BlockPos(shaft.x()-1,y,shaft.z());
                    assertFalse(site.state(q).isAir());assertTrue(site.state(q.above()).isAir());
                    assertTrue(site.state(q.above(2)).isAir());
                }
            }
            var reached=site.reachable();
            assertTrue(reached.containsAll(site.access()),()->"curl="+curl+" shafts="+site.shafts()+" missing="+site.access().stream().filter(q->!reached.contains(q)).toList());
            for(var q:site.access()){assertTrue(site.occupies(q));assertTrue(site.state(q).isAir());assertTrue(site.state(q.above()).isAir());}
            for(var e:site.chunks().entrySet())for(var v:e.getValue()){
                var p=v.pos();
                assertTrue(p.getY()>=0&&p.getY()<256);
                assertTrue(Math.abs(p.getX()-w.x())<=EndPlan.WHALE_BOUND);
                assertTrue(Math.abs(p.getZ()-w.z())<=EndPlan.WHALE_BOUND);
                assertTrue(site.voxels(p.getX()>>4,p.getZ()>>4).contains(v));
                wool|=v.state().is(Blocks.PURPLE_WOOL);
                rail|=v.state().is(Blocks.RAIL);
                work|=v.state().is(Blocks.SMITHING_TABLE);
                ender|=v.state().is(Blocks.ENDER_CHEST);chest|=v.state().is(Blocks.CHEST);
            }
            assertTrue(wool,"bedroll missing");assertTrue(rail,"rail missing");assertTrue(work,"smithing table missing");assertTrue(ender,"ender chest missing");assertTrue(chest,"loot chest missing");
            assertEquals(2,site.blocks().values().stream().filter(s->s.is(Blocks.CHEST)).count());
        }
    }
    @Test void vanillaCityModulesAreBuildingsNotRoofOverlay(){
        var parts=com.timelapsedeon.boreholes.worldgen.end.HarvestCityStyle.parts();
        assertEquals(11,parts.size());
        assertTrue(parts.get("base_roof").blocks().stream().anyMatch(v->v.state().is(Blocks.PURPUR_STAIRS)));
        assertTrue(parts.get("second_floor_1").blocks().stream().anyMatch(v->v.state().is(Blocks.MAGENTA_STAINED_GLASS)));
        for(double curl:new double[]{3.7,4.9}){
            var w=EndPlan.fitHarvest(6000,-8000,500,1.2,curl,19,0,256);
            assertNotNull(w);
            var before=HarvestSite.create(w,false);var after=HarvestSite.create(w);
            assertEquals(before.nodes(),after.nodes());assertEquals(before.shafts(),after.shafts());
            assertTrue(after.access().size()>=20,"room interiors must be access targets");
            assertTrue(after.reachable().containsAll(after.access()),"room interiors and gates must connect");
            // Require substantial genuine mid-wall template preservation, not
            // simply roof blocks, using the actual native room at the skull.
            var n=after.nodes().get(0);
            var p=parts.get("third_floor_1");
            int datum=com.timelapsedeon.boreholes.worldgen.end.HarvestCityStyle.floorLevel(p);
            var origin=n.center().offset(-p.width()/2,-datum,-2-p.depth()/2);
            int expected=0,retained=0;
            for(var v:p.blocks()){
                var q=v.pos();
                if(q.getY()<=datum||q.getY()>datum+5)continue;
                if(!v.state().is(Blocks.END_STONE_BRICKS)&&!v.state().is(Blocks.MAGENTA_STAINED_GLASS)&&!v.state().is(Blocks.PURPUR_PILLAR))continue;
                expected++;if(after.state(origin.offset(q)).equals(v.state()))retained++;
            }
            assertTrue(expected>30&&retained>=expected*.50,()->"native skull room walls must survive the adaptation");
            assertTrue(after.blocks().values().stream().filter(s->s.is(Blocks.MAGENTA_STAINED_GLASS)).count()>50);
            assertEquals(2,after.blocks().values().stream().filter(s->s.is(Blocks.CHEST)).count());
        }
    }
    @Test void clearanceUsesRoundedMargin(){
        var c=HarvestSite.clearance(new HarvestSite.Bounds(-20,8,-30,40,240,30));
        assertTrue(c.contains(-20,-30));assertTrue(c.contains(-36,0));
        assertFalse(c.contains(-37,0));assertFalse(c.contains(-36,-46));
        assertTrue(c.overlaps(-40,-8,-25,8));
        assertFalse(c.overlaps(-60,-8,-40,8));
    }
    @Test void sparseOuterSitesCanBeHarvestedWithoutPerfectVoid(){
        int sites=0;
        for(int x=1;x<=4;x++)for(int z=1;z<=4;z++){
            var w=EndPlan.whale(17,x,z,0,256,(a,b)->Math.floorMod(Math.floorDiv(a,20),5)==0?60:0,(a,b)->2);
            if(w!=null&&w.harvest())sites++;
            var rejected=EndPlan.whale(17,x,z,0,256,(a,b)->60,(a,b)->0);
            if(rejected!=null)assertFalse(rejected.harvest());
        }
        assertTrue(sites>0);
    }
    @Test void innerRingNeverHarvested(){
        for(int seed=0;seed<20;seed++)for(int x=-1;x<=0;x++)for(int z=-1;z<=0;z++){
            var w=EndPlan.whale(seed,x,z,0,256,(a,b)->0);
            if(w!=null&&Math.hypot(w.x(),w.z())<1000)assertFalse(w.harvest());
        }
    }
}
