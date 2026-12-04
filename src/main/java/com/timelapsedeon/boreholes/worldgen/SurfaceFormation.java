package com.timelapsedeon.boreholes.worldgen;

import java.util.Random;

/** A deterministic, non-overlapping surface landform plan. One candidate per 512-block cell. */
public record SurfaceFormation(Kind kind, int x, int z, int radius, int depth, int rise,
                               boolean lava, long salt) {
    public enum Kind { IMPACT, CALDERA, TEPUI }
    public static final int CELL = 512;
    public static final double CHANCE = 0.45;
    public static SurfaceFormation candidate(long seed, int cellX, int cellZ) {
        long mixed=seed ^ (cellX*341873128712L) ^ (cellZ*132897987541L) ^ 0xA4F6D3B9L;
        Random rng=new Random(mixed);
        if(rng.nextDouble()>=CHANCE) return null;
        Kind kind=Kind.values()[rng.nextInt(3)];
        // Max radius 96, plus weathering and blending remain inside the source cell.
        int x=cellX*CELL+128+rng.nextInt(256);
        int z=cellZ*CELL+128+rng.nextInt(256);
        return switch(kind) {
            case IMPACT -> new SurfaceFormation(kind,x,z,44+rng.nextInt(27),12+rng.nextInt(13),
                4+rng.nextInt(6),false,rng.nextLong());
            case CALDERA -> new SurfaceFormation(kind,x,z,70+rng.nextInt(27),25+rng.nextInt(16),
                20+rng.nextInt(19),rng.nextBoolean(),rng.nextLong());
            case TEPUI -> new SurfaceFormation(kind,x,z,55+rng.nextInt(31),0,
                40+rng.nextInt(33),false,rng.nextLong());
        };
    }
    public boolean intersects(int minX,int minZ) {
        return overlaps(minX,minZ,minX+15,minZ+15);
    }
    /** Conservative footprint test for structure bounding boxes, including weathering. */
    public boolean overlaps(int minX,int minZ,int maxX,int maxZ) {
        int cx=Math.max(minX,Math.min(x,maxX));
        int cz=Math.max(minZ,Math.min(z,maxZ));
        return Math.hypot(cx-x,cz-z)<=radius*1.18;
    }
    public static double smooth(double a,double b,double v) {
        double t=Math.max(0,Math.min(1,(v-a)/(b-a)));
        return t*t*(3-2*t);
    }
    /** Weathered normalized radius, with asymmetric ridges and cliff faces. */
    public double radial(int px,int pz) {
        double dx=px-x,dz=pz-z,a=Math.atan2(dz,dx);
        double phase=(salt&65535L)*0.001;
        double variation=1+0.07*Math.sin(3*a+phase)+0.045*Math.sin(7*a-phase)
            +0.018*Math.sin(px*0.19+pz*0.16+phase);
        return Math.hypot(dx,dz)/(radius*variation);
    }
    public boolean eligible(int base,int sea,int min,int max) {
        return base>sea+5 && base-depth>min+12 && base+rise+8<max;
    }
    /** Returns first air Y; outside the footprint the original height is unchanged. */
    public int target(int px,int pz,int base,int original) {
        double r=radial(px,pz);
        if(r>=1.0) return original;
        double height;
        double blend;
        switch(kind) {
            case IMPACT -> {
                // First accommodate uneven terrain, only toward the interior.
                // Bound leveling so a high center cannot produce a wall across a valley.
                double adjustment=Math.max(-depth*0.5,Math.min(depth*0.5,base-original));
                double accommodated=original+adjustment*(1-smooth(0.15,0.60,r));
                // Second apply the impact bowl and a shallow, locally relative ejecta rim.
                double bowl=depth*(1-smooth(0,0.68,r));
                double rim=rise*(smooth(0.54,0.73,r)-smooth(0.73,1.0,r));
                height=accommodated-bowl+rim;
                blend=1;
            }
            case CALDERA -> {
                // Broad deep floor, steep inner wall, thick rising rim.
                height=base-depth+ (depth+rise)*smooth(0.45,0.76,r);
                blend=1-smooth(0.77,1.0,r);
            }
            case TEPUI -> {
                // Broad summit with gentle undulations; narrow talus zone beneath cliffs.
                double phase=(salt&65535L)*0.001;
                double summit=base+rise+2*Math.sin(px*0.055+phase)*Math.cos(pz*0.063-phase);
                double cliff=1-smooth(0.76,0.87,r);
                height=base+(summit-base)*cliff+rise*0.16*(1-cliff);
                blend=1-smooth(0.87,1.0,r);
            }
            default -> throw new AssertionError(kind);
        }
        return (int)Math.round(original+(height-original)*blend);
    }
    public int poolLevel(int base) { return base-depth+5; }
    public boolean lavaColumn(int px,int pz) { return lava && radial(px,pz)<0.32; }
}
