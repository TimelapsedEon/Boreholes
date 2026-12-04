package com.timelapsedeon.boreholes.worldgen;

/** Immutable world-space geometry. No chunk-dependent coordinates or mutable RNG. */
public record Formation(double x, double y, double z, double dx, double dy, double dz,
                        double start, double end, double radius, boolean cenote, long salt) {
    public static Formation shaft(double x, double y, double z, double azimuth,
                                  double rise, double depth, double radius, long salt) {
        double norm = Math.hypot(1, rise);
        double h = Double.isInfinite(rise) ? 0 : 1 / norm;
        double down = Double.isInfinite(rise) ? 1 : rise / norm;
        return new Formation(x, y, z, h * Math.cos(azimuth), -down, h * Math.sin(azimuth),
            -(radius + 9), depth / down, radius, false, salt);
    }

    public static Formation cenote(double x, double surface, double z, double radius,
                                   double centerDepth, long salt) {
        return new Formation(x, surface - centerDepth, z, 0, 0, 0, 0, 0, radius, true, salt);
    }

    /** A 14–16 block wide traversable core inside giant vertical shafts only. */
    public boolean openCore(double px,double py,double pz) {
        return !cenote && giant() && dy < -0.999
            && Math.hypot(px-x,pz-z)<=radius*0.26 && contains(px,py,pz);
    }

    public boolean giant() { return cenote ? radius >= 52 : radius >= 26; }

    // Conservative bounds, including the maximum weathering and dressing shell.
    private double pad() { return radius + (giant() ? 7 : 4); }

    /** Nominal basin bottom for giant cenotes, prior to weathering. */
    public double basinBottom() { return y - radius / 1.1; }

    /** Water surface in the lowest portion of the chamber, independent of chunk order. */
    public int poolLevel(int minY) {
        return (int)Math.floor(Math.max(minY + 17, basinBottom() + radius * 0.27));
    }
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
            double vertical = giant() ? b*1.1 : b;
            d = Math.sqrt(a*a + vertical*vertical + c*c) - radius;
        } else {
            double along = a*dx + b*dy + c*dz;
            double radial = Math.sqrt(Math.max(0, a*a + b*b + c*c - along*along));
            d = Math.max(radial - radius, Math.max(start - along, along - end));
        }
        if (Math.abs(d) > (giant() && cenote ? 5.0 : 2.0)) return d;
        double phase = (salt & 65535L) * 0.001;
        double erosion = giant() && cenote
            ? 2.8 * Math.sin(px*0.081 + py*0.057 + phase)
                * Math.cos(pz*0.074 - py*0.043 + phase)
            : 0;
        return d + erosion + 0.75 * Math.sin(px*0.23 + py*0.15 + phase)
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
