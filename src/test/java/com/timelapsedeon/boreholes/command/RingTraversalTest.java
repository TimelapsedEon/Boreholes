package com.timelapsedeon.boreholes.command;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RingTraversalTest {
    @Test void preservesLegacyOrderExactly() {
        for(int r=0;r<=128;r++) {
            int i=0;
            for(int x=-r;x<=r;x++) for(int z=-r;z<=r;z++) {
                if(Math.max(Math.abs(x),Math.abs(z))!=r) continue;
                long p=RingTraversal.offset(r,i++);
                assertEquals(x,(int)(p>>32));assertEquals(z,(int)p);
            }
            assertEquals(i,RingTraversal.size(r));
        }
    }
    @Test void maximumRadiusHasNoDuplicates() {
        var seen=new java.util.HashSet<Long>();
        for(int i=0;i<RingTraversal.size(514);i++) assertTrue(seen.add(RingTraversal.offset(514,i)));
        assertEquals(4112,seen.size());
    }
}
