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

    public static List<Formation> plan(int x, int z, int minY, int sea, long seed,
                                      Surface surface, CaveColumn caves) {
        Random rng = new Random(seed);
        int y = surface.height(x,z);
        if (y <= sea + 2 || y < minY + 24) return List.of();
        int kind = rng.nextInt(100);
        if (kind < 28) {
            double radius = 16 + rng.nextInt(13);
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
        double angle = rng.nextDouble() * Math.PI * 2;
        double rise = new double[]{2,1,0.5}[rng.nextInt(3)];
        int count = kind < 53 ? 3 : 1;
        List<Formation> result = new ArrayList<>();
        for (int i=0; i<count; i++) {
            double offset = count == 3 ? (i-1)*25 : 0;
            int sx = x + (int)Math.round(-Math.sin(angle)*offset);
            int sz = z + (int)Math.round(Math.cos(angle)*offset);
            int sy = count == 1 ? y : surface.height(sx,sz);
            if (sy <= sea+2 || sy < minY+24) continue;
            double radius = count == 3 ? 9+rng.nextInt(3) : 5+rng.nextInt(8);
            double depth = (sy-minY)*0.5 * (0.85+rng.nextDouble()*0.3);
            result.add(Formation.shaft(sx+0.5,sy,sz+0.5,angle,rise,depth,radius,rng.nextLong()));
        }
        return List.copyOf(result);
    }
}
