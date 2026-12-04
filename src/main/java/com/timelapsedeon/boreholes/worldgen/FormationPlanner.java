package com.timelapsedeon.boreholes.worldgen;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.IntPredicate;

/** Stateless source-chunk planning, independent of Minecraft's chunk generation order. */
public final class FormationPlanner {
    private FormationPlanner() {}
    @FunctionalInterface public interface Surface { int height(int x, int z); }
    @FunctionalInterface public interface CaveColumn { IntPredicate airAt(int x, int z); }
    public static final double MAX_RUN = 94;
    public static final double GIANT_SHAFT_CHANCE = 0.025;
    public static final double GIANT_CENOTE_CHANCE = 0.03;

    public enum Kind { CENOTE, GIANT_CENOTE, GROUP, SHAFT, GIANT_SHAFT }

    /** Classify without querying terrain. Keep ordinary type selection from v0.1.1. */
    public static Kind kind(long seed) {
        int type = new Random(seed).nextInt(100);
        double roll = Formation.hash01(0,0,0,seed^0x671A7L);
        if(type<28) return roll<GIANT_CENOTE_CHANCE ? Kind.GIANT_CENOTE : Kind.CENOTE;
        if(type<53) return Kind.GROUP;
        return roll<GIANT_SHAFT_CHANCE ? Kind.GIANT_SHAFT : Kind.SHAFT;
    }

    public static List<Formation> plan(int x, int z, int minY, int sea, long seed,
                                      Surface surface, CaveColumn caves) {
        Random rng = new Random(seed);
        int y = surface.height(x,z);
        if (y <= sea + 2 || y < minY + 24) return List.of();
        Kind kind=kind(seed);
        rng.nextInt(100);
        if (kind==Kind.CENOTE || kind==Kind.GIANT_CENOTE) {
            boolean giant=kind==Kind.GIANT_CENOTE;
            double radius = giant ? 52+rng.nextInt(9) : 16+rng.nextInt(13);
            double centerDepth = radius * 0.62;
            // Prefer a deeper natural cave opening while retaining a surface aperture.
            IntPredicate air = caves.airAt(x,z);
            for (int dy = (int)(radius * 1.7); dy >= (int)radius; dy--) {
                if (y-dy > minY+8 && air.test(y-dy)) {
                    centerDepth = Math.min(radius * 0.83, Math.max(centerDepth, dy-radius+3));
                    break;
                }
            }
            return List.of(Formation.cenote(x+0.5,y,z+0.5,radius,centerDepth,rng.nextLong()));
        }
        if(kind==Kind.GIANT_SHAFT) {
            double radius=27+rng.nextInt(4);
            double fraction=rng.nextDouble()<0.15 ? 1.0 : 0.60+0.40*rng.nextDouble();
            double depth=(y-minY)*fraction;
            return List.of(Formation.shaft(x+0.5,y,z+0.5,0,Double.POSITIVE_INFINITY,
                depth,radius,rng.nextLong()));
        }
        double angle = rng.nextDouble() * Math.PI * 2;
        int preferred = rng.nextInt(3);
        int count = kind==Kind.GROUP ? 3 : 1;
        record Shaft(int x,int y,int z,double depth,double radius,long salt) {}
        List<Shaft> shafts = new ArrayList<>();
        double maxDepth=0;
        for (int i=0; i<count; i++) {
            double offset = count == 3 ? (i-1)*25 : 0;
            int sx = x + (int)Math.round(-Math.sin(angle)*offset);
            int sz = z + (int)Math.round(Math.cos(angle)*offset);
            int sy = count == 1 ? y : surface.height(sx,sz);
            if (sy <= sea+2 || sy < minY+24) continue;
            double radius = count == 3 ? 9+rng.nextInt(3) : 5+rng.nextInt(8);
            double depth = (sy-minY)*(0.40+0.45*rng.nextDouble());
            maxDepth=Math.max(maxDepth,depth);
            shafts.add(new Shaft(sx,sy,sz,depth,radius,rng.nextLong()));
        }
        // Preserve selected slope when possible; steepen the whole group if needed.
        // Vertical fallback is limited to extreme surface elevations.
        double[] slopes={2,1,0.5};
        double rise=slopes[preferred];
        while(maxDepth/rise>MAX_RUN && rise<2) rise*=2;
        if(maxDepth/rise>MAX_RUN) rise=Double.POSITIVE_INFINITY;
        List<Formation> result=new ArrayList<>();
        for(Shaft s:shafts) result.add(Formation.shaft(s.x+0.5,s.y,s.z+0.5,
            angle,rise,s.depth,s.radius,s.salt));
        return List.copyOf(result);
    }
}
