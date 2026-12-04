package com.timelapsedeon.boreholes.worldgen.fossil;

import com.timelapsedeon.boreholes.worldgen.Formation;
import com.timelapsedeon.boreholes.worldgen.SurfaceFormation;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Deterministic articulated fossil. All geometry is in world coordinates, independent of chunks. */
public record RibcagePlan(int x,int z,int length,int width,int height,int pairs,double yaw,
                         double roll,double pitch,int burial,Pose pose,long salt) {
    public static final int CELL=768, BOUND=86;
    public enum Pose { DORSAL, LATERAL, VENTRAL, HILLSIDE }
    public enum Material { BONE, CALCITE, DIORITE }
    public record Point(double x,double y,double z) {
        Point lerp(Point b,double t) { return new Point(x+(b.x-x)*t,y+(b.y-y)*t,z+(b.z-z)*t); }
        double distance(Point b) { return Math.sqrt((x-b.x)*(x-b.x)+(y-b.y)*(y-b.y)+(z-b.z)*(z-b.z)); }
    }
    public record Segment(Point a,Point b,double ra,double rb,boolean rib,int id,double arc) {}
    public record Model(List<Segment> segments,int base,int top) {}
    @FunctionalInterface public interface HeightSampler { int height(int x,int z); }

    public static RibcagePlan candidate(long seed,int cx,int cz) {
        long mixed=seed^0x2A1DE8C9657B3L^(cx*341873128712L)^(cz*132897987541L);
        Random r=new Random(mixed);
        if(r.nextDouble()>=0.42) return null;
        int x=cx*CELL+128+r.nextInt(CELL-256),z=cz*CELL+128+r.nextInt(CELL-256);
        double pick=r.nextDouble(),sign=r.nextBoolean()?1:-1;
        Pose pose=pick<0.45?Pose.DORSAL:pick<0.85?Pose.LATERAL:pick<0.95?Pose.VENTRAL:Pose.HILLSIDE;
        double roll=switch(pose) {
            case DORSAL -> sign*(0.04+r.nextDouble()*0.24);
            case LATERAL -> sign*(1.20+r.nextDouble()*0.66);
            case VENTRAL -> Math.PI+sign*r.nextDouble()*0.22;
            case HILLSIDE -> sign*(0.60+r.nextDouble()*0.45);
        };
        double pitch=sign*(pose==Pose.HILLSIDE?0.14+r.nextDouble()*0.11:r.nextDouble()*0.075);
        return new RibcagePlan(x,z,60+r.nextInt(41),45+r.nextInt(21),30+r.nextInt(8),
            6+r.nextInt(5),r.nextDouble()*Math.PI*2,roll,pitch,2+r.nextInt(7),pose,r.nextLong());
    }
    public boolean overlaps(int x0,int z0,int x1,int z1) {
        int nx=Math.max(x0,Math.min(x,x1)),nz=Math.max(z0,Math.min(z,z1));
        return Math.hypot(nx-x,nz-z)<=BOUND; // Overworld candidate policy, not a rasterizer limit.
    }
    public int base(HeightSampler sampler,int sea,int min,int max) {
        int center=sampler.height(x,z),lo=center,hi=center,sum=center;
        for(int i=0;i<8;i++) {
            double a=i*Math.PI/4;
            int h=sampler.height(x+(int)Math.round(32*Math.cos(a)),z+(int)Math.round(32*Math.sin(a)));
            lo=Math.min(lo,h); hi=Math.max(hi,h); sum+=h;
        }
        int relief=hi-lo;
        if(center<=sea+3||lo<=sea-5||relief>(pose==Pose.HILLSIDE?72:35)) return Integer.MIN_VALUE;
        int base=Math.round(sum/9f)-burial;
        if(base-height-24<=min+4||base+height+24>=max) return Integer.MIN_VALUE;
        return base;
    }
    private Point transform(double along,double across,double up,int base) {
        // The entire anatomy shares one rigid rotation; no per-column height snapping.
        double u=across*Math.cos(roll)-up*Math.sin(roll);
        double v=across*Math.sin(roll)+up*Math.cos(roll);
        double s=along*Math.cos(pitch)-v*Math.sin(pitch);
        v=along*Math.sin(pitch)+v*Math.cos(pitch);
        return new Point(x+s*Math.cos(yaw)-u*Math.sin(yaw),base+v,z+s*Math.sin(yaw)+u*Math.cos(yaw));
    }
    private double curve(double along) { return 2.3*Math.sin(along/length*Math.PI); }
    private double envelope(double t) { return 0.66+0.34*Math.sin(Math.PI*t); }
    public Model model(int base) {
        Random r=new Random(salt);
        List<Segment> out=new ArrayList<>();
        for(int i=0;i<pairs;i++) {
            double t=pairs==1?0.5:i/(double)(pairs-1);
            double s=(t-0.5)*(length-9)+r.nextDouble()*1.5-0.75;
            double factor=envelope(t);
            double h=height*factor, w=width*0.5*factor;
            Point spine=transform(s,curve(s),h,base);
            // Individual heavy vertebrae rather than a featureless continuous cylinder.
            double vr=2.6+1.3*factor;
            out.add(new Segment(transform(s-2.0,curve(s-2),h,base),transform(s+2.0,curve(s+2),h,base),vr,vr,false,-1,0));
            if(i+1<pairs) {
                double next=(t+1.0/(pairs-1)-0.5)*(length-9);
                double nh=height*envelope(t+1.0/(pairs-1));
                out.add(new Segment(spine,transform(next,curve(next),nh,base),1.6,1.6,false,-1,0));
            }
            for(int side=-1;side<=1;side+=2) {
                if(r.nextDouble()<0.055) continue;
                int id=i*2+(side>0?1:0);
                double end=2.48+r.nextDouble()*0.20;
                boolean broken=r.nextDouble()<0.19;
                if(broken) end*=0.53+r.nextDouble()*0.34;
                double thick=(1.8+r.nextDouble()*0.65)*factor;
                Point prev=spine;
                double pr=thick,arc=0;
                int steps=64;
                for(int k=1;k<=steps;k++) {
                    double angle=end*k/steps;
                    double sweep=3.5*Math.sin(angle*0.8)*factor;
                    double u=curve(s)+side*w*Math.sin(angle);
                    double y=h*Math.cos(angle);
                    Point now=transform(s+sweep,u,y,base);
                    double natural=angle/2.7;
                    double rad=Math.max(0.82,thick*(1-0.58*natural));
                    // Broken ribs retain a blunt section; unbroken ribs taper into the soil.
                    out.add(new Segment(prev,now,pr,rad,true,id,arc));
                    arc+=prev.distance(now); prev=now; pr=rad;
                }
            }
        }
        int top=(int)Math.ceil(out.stream().mapToDouble(s->Math.max(s.a.y,s.b.y)+Math.max(s.ra,s.rb)).max().orElse(base));
        return new Model(List.copyOf(out),base,top);
    }
    public Material material(int px,int py,int pz,int base) {
        double warp=3.6*SurfaceFormation.noise(px/13.0,pz/13.0,salt^0x29AL)
            +1.8*SurfaceFormation.noise(px/6.0+py/9.0,pz/6.0,salt^0xC18L);
        double level=(py-base+warp)/(double)height;
        double blend=Formation.hash01(px,py,pz,salt^0xC4A2L)*0.22-0.11;
        if(level+blend>0.40) return Material.BONE;
        if(level+blend>-0.18) return Material.CALCITE;
        return Material.DIORITE;
    }
    /** Retain three of every five former alternating core positions (30% of centerline steps). */
    public static boolean glowing(int phase) {
        int step=Math.floorMod(phase,10);
        return step==0||step==4||step==8;
    }
}
