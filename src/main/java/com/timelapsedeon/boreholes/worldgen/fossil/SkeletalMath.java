package com.timelapsedeon.boreholes.worldgen.fossil;

/** Shared tapered segment rasterization metric, independent of placement and palette. */
public final class SkeletalMath {
    private SkeletalMath() {}
    public static double distance(double ax,double ay,double az,double dx,double dy,double dz,
                                  double len2,double ra,double rb) {
        double along=len2==0?0:Math.max(0,Math.min(1,(ax*dx+ay*dy+az*dz)/len2));
        double rx=ax-dx*along,ry=ay-dy*along,rz=az-dz*along;
        double radius=ra+(rb-ra)*along;
        return (rx*rx+ry*ry+rz*rz)/(radius*radius);
    }
}
