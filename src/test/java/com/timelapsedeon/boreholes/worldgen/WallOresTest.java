package com.timelapsedeon.boreholes.worldgen;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WallOresTest {
    @Test void deterministicSparseAndDepthAware() {
        int placed=0, diamonds=0;
        for(int x=-30;x<30;x++) for(int z=-30;z<30;z++) for(int y=-55;y<100;y++) {
            var ore=WallOres.select(x,y,z,42);
            assertEquals(ore,WallOres.select(x,y,z,42));
            if(ore!=WallOres.Ore.NONE) placed++;
            if(ore==WallOres.Ore.DIAMOND) { assertTrue(y<=-16); diamonds++; }
            if(ore==WallOres.Ore.COAL) assertTrue(y>=0);
        }
        assertTrue(placed>1000 && placed<25000);
        assertTrue(diamonds>0);
    }
}
