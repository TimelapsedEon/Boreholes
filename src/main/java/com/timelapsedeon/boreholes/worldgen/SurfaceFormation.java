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
            case TEPUI -> {
                int size=55+rng.nextInt(31), oldRise=40+rng.nextInt(33);
                long salt=rng.nextLong();
                // Preserve centers, radii, random salts and candidate identity.
                int height=Formation.hash01(x,0,z,salt^0x73A1L)<0.05
                    ? oldRise : 25+(int)Math.round((oldRise-40)*25.0/32);
                yield new SurfaceFormation(kind,x,z,size,0,height,false,salt);
            }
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
    @FunctionalInterface public interface HeightSampler { int height(int x,int z); }
    public record Terrain(int center,int mean,int low,int high,int rimMean,int rimHigh) {
        public int relief() { return high-low; }
    }
    /** Same deterministic noise-height samples for generation, location and structure exclusion. */
    public Terrain terrain(HeightSampler sampler) {
        int center=sampler.height(x,z);
        if(kind==Kind.IMPACT) return new Terrain(center,center,center,center,center,center);
        int low=center,high=center,sum=center,rimSum=0,rimHigh=Integer.MIN_VALUE;
        for(int i=0;i<8;i++) {
            double angle=i*Math.PI/4;
            int px=x+(int)Math.round(radius*0.85*Math.cos(angle));
            int pz=z+(int)Math.round(radius*0.85*Math.sin(angle));
            int h=sampler.height(px,pz);
            low=Math.min(low,h); high=Math.max(high,h);
            rimHigh=Math.max(rimHigh,h); rimSum+=h; sum+=h;
        }
        return new Terrain(center,(int)Math.round(sum/9.0),low,high,
            (int)Math.round(rimSum/8.0),rimHigh);
    }
    public int reference(Terrain terrain) {
        return kind==Kind.IMPACT ? terrain.center : kind==Kind.CALDERA
            ? terrain.mean : terrain.rimMean;
    }
    public boolean eligible(Terrain terrain,int sea,int min,int max) {
        int base=reference(terrain);
        if(!eligible(base,sea,min,max)) return false;
        return switch(kind) {
            case IMPACT -> true;
            // A caldera modifies an existing highland, rather than building a volcano in plains.
            case CALDERA -> terrain.mean>=sea+29 && terrain.rimHigh>=sea+48
                && terrain.relief()>=18 && terrain.center>=sea+12;
            // Broad, moderately even land; avoid steep valley walls and existing mountain peaks.
            case TEPUI -> terrain.low>=sea+3 && terrain.relief()<=38
                && Math.abs(terrain.center-terrain.rimMean)<=17 && terrain.rimMean<=sea+78;
        };
    }
    /** Smooth coordinate-based noise; no repeating sine-only rings. */
    public static double noise(double x,double z,long salt) {
        int ix=(int)Math.floor(x),iz=(int)Math.floor(z);
        double fx=smooth(0,1,x-ix),fz=smooth(0,1,z-iz);
        double a=Formation.hash01(ix,0,iz,salt), b=Formation.hash01(ix+1,0,iz,salt);
        double c=Formation.hash01(ix,0,iz+1,salt), d=Formation.hash01(ix+1,0,iz+1,salt);
        return 2*((a+(b-a)*fx)*(1-fz)+(c+(d-c)*fx)*fz)-1;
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
                // A connected, low bowl with a sloping inner shore. The solid lip is
                // higher than the common lake surface before the basin mask ends.
                double floor=base-depth;
                if(lava) floor+=-9+15*smooth(0.10,0.46,r);
                double wall=smooth(0.44,0.75,r);
                // Keep existing high ridges; locally bounded uplift rather than a uniform wall.
                double ridge=original+rise*(0.25+0.23*(noise(px/31.0,pz/31.0,salt)+1));
                ridge=Math.max(base-depth+16,ridge);
                height=floor+(ridge-floor)*wall;
                blend=1-smooth(0.76,1.0,r);
            }
            case TEPUI -> {
                // Variable cliff positions, less regular summit relief and a broad talus apron.
                double angle=Math.atan2(pz-z,px-x);
                double phase=(salt&65535L)*0.001;
                double variation=Math.sin(angle*3+phase)*0.045+Math.sin(angle*5-phase)*0.025;
                double summit=base+rise+2.8*noise(px/27.0,pz/27.0,salt)
                    +1.3*noise(px/9.0,pz/9.0,salt^0xB7L);
                double cliff=1-smooth(0.64+variation,0.82+variation,r);
                double talus=0.19*rise*(1-smooth(0.70,1.0,r));
                height=original+(summit-original)*cliff+talus*(1-cliff);
                blend=1;
            }
            default -> throw new AssertionError(kind);
        }
        return (int)Math.round(original+(height-original)*blend);
    }
    public int poolLevel(int base) { return base-depth-2; }
    public boolean lavaColumn(int px,int pz) { return kind==Kind.CALDERA && lava && radial(px,pz)<0.46; }
}
