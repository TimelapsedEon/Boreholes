package com.timelapsedeon.boreholes.worldgen;

/** Immutable world-space geometry. No chunk-dependent coordinates or mutable RNG. */
public record Formation(double x, double y, double z, double dx, double dy, double dz,
                        double start, double end, double radius, boolean cenote, long salt) {
    public static Formation shaft(double x, double y, double z, double azimuth,
                                  double rise, double depth, double radius, long salt) {
        double norm = Math.hypot(1, rise);
        double h = 1 / norm, down = rise / norm;
        return new Formation(x, y, z, h * Math.cos(azimuth), -down, h * Math.sin(azimuth),
            -(radius + 9), Math.min(depth / down, 94 / h), radius, false, salt);
    }

    public static Formation cenote(double x, double surface, double z, double radius,
                                   double centerDepth, long salt) {
        return new Formation(x, surface - centerDepth, z, 0, 0, 0, 0, 0, radius, true, salt);
    }

    // Conservative bounds, including the maximum weathering and a two-block dressing shell.
    private double pad() { return radius + 4; }
    public double minX() { return x + Math.min(dx * start, dx * end) - pad(); }
    public double maxX() { return x + Math.max(dx * start, dx * end) + pad(); }
    public double minY() { return y + Math.min(dy * start, dy * end) - pad(); }
    public double maxY() { return y + Math.max(dy * start, dy * end) + pad(); }
    public double minZ() { return z + Math.min(dz * start, dz * end) - pad(); }
    public double maxZ() { return z + Math.max(dz * start, dz * end) + pad(); }

    /** Negative inside; zero at the weathered surface. */
    public double field(double px, double py, double pz) {
        double a = px - x, b = py - y, c = pz - z;
        double d;
        if (cenote) {
            d = Math.sqrt(a*a + b*b + c*c) - radius;
        } else {
            double along = a*dx + b*dy + c*dz;
            double radial = Math.sqrt(Math.max(0, a*a + b*b + c*c - along*along));
            d = Math.max(radial - radius, Math.max(start - along, along - end));
        }
        if (Math.abs(d) > 2.0) return d;
        double phase = (salt & 65535L) * 0.001;
        return d + 0.75 * Math.sin(px*0.23 + py*0.15 + phase)
            * Math.sin(pz*0.27 - py*0.19 - phase)
            + 0.45 * Math.sin(px*0.71 + pz*0.53 + py*0.37 + phase);
    }

    public boolean contains(double x, double y, double z) { return field(x,y,z) < 0; }

    public static double hash01(int x, int y, int z, long salt) {
        long v = salt ^ (x * 341873128712L) ^ (z * 132897987541L) ^ (y * 42317861L);
        v = (v ^ (v >>> 30)) * 0xbf58476d1ce4e5b9L;
        v = (v ^ (v >>> 27)) * 0x94d049bb133111ebL;
        return ((v ^ (v >>> 31)) >>> 11) * 0x1.0p-53;
    }
}
