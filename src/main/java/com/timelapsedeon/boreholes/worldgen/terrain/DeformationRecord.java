package com.timelapsedeon.boreholes.worldgen.terrain;

import java.util.ArrayList;
import java.util.List;

/** Chunk-local description of rewritten columns. No Minecraft objects or shared state. */
public final class DeformationRecord {
    public record Column(int x,int z,int original,int target,int lower) {
        public int volume() { return Math.max(0,target-lower); }
        public int referenceDepth(int minY) { return Math.min(volume(),Math.max(0,lower-minY-1)); }
        public int referenceY(int destinationY) { return lower-1-(target-1-destinationY); }
    }
    private final List<Column> uplifted=new ArrayList<>();
    public void add(Column c) { if(c.target()>c.original()) uplifted.add(c); }
    public List<Column> uplifted() { return List.copyOf(uplifted); }
    public boolean empty() { return uplifted.isEmpty(); }
    public static int capDepth(int requested,int original,int min) {
        return Math.max(0,Math.min(requested,original-min-8));
    }
}
