package com.timelapsedeon.boreholes.worldgen.fossil;

/** Shared tapered segment rasterization metric, independent of placement and palette. */
public final class SkeletalMath {
    private SkeletalMath() {}
    @FunctionalInterface public interface VoxelVisitor {
        void accept(int x,int y,int z,double distance,byte axis);
    }
    /** The exact original voxel metric and chunk clipping; no global size restriction. */
    public static void rasterize(RibcagePlan.Segment seg,int x0,int z0,int low,int high,VoxelVisitor visitor) {
        var a=seg.a(); var b=seg.b();
        double dx=b.x()-a.x(),dy=b.y()-a.y(),dz=b.z()-a.z();
        double len2=dx*dx+dy*dy+dz*dz;
        double pad=Math.max(seg.ra(),seg.rb())+0.5;
        int sx=Math.max(x0,(int)Math.floor(Math.min(a.x(),b.x())-pad));
        int ex=Math.min(x0+15,(int)Math.floor(Math.max(a.x(),b.x())+pad));
        int sz=Math.max(z0,(int)Math.floor(Math.min(a.z(),b.z())-pad));
        int ez=Math.min(z0+15,(int)Math.floor(Math.max(a.z(),b.z())+pad));
        int sy=Math.max(low,(int)Math.floor(Math.min(a.y(),b.y())-pad));
        int ey=Math.min(high,(int)Math.floor(Math.max(a.y(),b.y())+pad));
        byte axis=(byte)(Math.abs(dx)>=Math.abs(dy)&&Math.abs(dx)>=Math.abs(dz)?1:Math.abs(dy)>=Math.abs(dz)?2:3);
        if(sx<=ex&&sz<=ez) for(int y=sy;y<=ey;y++) for(int z=sz;z<=ez;z++) for(int x=sx;x<=ex;x++){
            double d=distance(x+0.5-a.x(),y+0.5-a.y(),z+0.5-a.z(),dx,dy,dz,len2,seg.ra(),seg.rb());
            if(d<=1)visitor.accept(x,y,z,d,axis);
        }
    }
    public static double distance(double ax,double ay,double az,double dx,double dy,double dz,
                                  double len2,double ra,double rb) {
        double along=len2==0?0:Math.max(0,Math.min(1,(ax*dx+ay*dy+az*dz)/len2));
        double rx=ax-dx*along,ry=ay-dy*along,rz=az-dz*along;
        double radius=ra+(rb-ra)*along;
        return (rx*rx+ry*ry+rz*rz)/(radius*radius);
    }
}
