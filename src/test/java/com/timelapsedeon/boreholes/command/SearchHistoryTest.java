package com.timelapsedeon.boreholes.command;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class SearchHistoryTest {
    @Test void excludesFiftyHorizontalBlocks(){
        assertFalse(SearchHistory.outsideExclusion(0,0,0,0));
        assertFalse(SearchHistory.outsideExclusion(0,0,30,40));
        assertFalse(SearchHistory.outsideExclusion(0,0,-50,0));
        assertTrue(SearchHistory.outsideExclusion(0,0,51,0));
        assertTrue(SearchHistory.outsideExclusion(0,0,-40,-40));
    }
}
