package com.timelapsedeon.boreholes.worldgen.nether;

import com.timelapsedeon.boreholes.worldgen.Formation;
import com.timelapsedeon.boreholes.worldgen.fossil.RibcagePlan.Point;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Individual thoracic vertebrae in local tangent frames. */
public final class SpineAnatomy {
    private SpineAnatomy(){}
    public record Vertebra(Point center,double tx,double ty,double tz,double rx,double rz,
            double ux,double uy,double uz,double scale,double left,double right,long salt){
        public double along(double x,double y,double z){return (x-center.x())*tx+(y-center.y())*ty+(z-center.z())*tz;}
        public double across(double x,double y,double z){return (x-center.x())*rx+(z-center.z())*rz;}
        public double up(double x,double y,double z){return (x-center.x())*ux+(y-center.y())*uy+(z-center.z())*uz;}
        private static double sq(double x){return x*x;}
        private static boolean capsule(double a,double b,double c,double ax,double ay,double az,
                double bx,double by,double bz,double ra,double rb){
            double dx=bx-ax,dy=by-ay,dz=bz-az;
            double t=Math.max(0,Math.min(1,((a-ax)*dx+(b-ay)*dy+(c-az)*dz)/(dx*dx+dy*dy+dz*dz)));
            double r=ra+(rb-ra)*t;
            return sq(a-ax-t*dx)+sq(b-ay-t*dy)+sq(c-az-t*dz)<=r*r;
        }
        /** Coordinates: along, up, across. */
        public boolean shape(double a,double b,double c){
            a/=scale;b/=scale;c/=scale;
            boolean body=Math.pow(Math.abs(a/4.9),4)+sq((b+4)/3.8)+Math.pow(Math.abs(c/7.1),4)<=1;
            boolean arch=sq(a/3.8)+sq((b-1.8)/4.9)+sq(c/6.0)<=1||
                capsule(a,b,c,0,-3,4.8,0,3.5,4.5,2.3,1.7)||
                capsule(a,b,c,0,-3,-4.8,0,3.5,-4.5,2.3,1.7);
            boolean canal=sq((b-1.3)/2.55)+sq(c/2.7)<1;
            boolean dorsal=capsule(a,b,c,-.7,4.7,0,-3.1,12.3,0,2.6,.9);
            boolean lateral=false,ribs=false;
            for(int side:new int[]{-1,1}){
                lateral|=capsule(a,b,c,0,1,side*4.2,-1,1.5,side*10.8,2.6,1.0);
                double length=side<0?left:right;
                if(length>0)ribs|=capsule(a,b,c,0,-1,side*5.6,1,-4,side*(8.5+length),2.1,1.2);
            }
            return (body||arch||dorsal||lateral||ribs)&&!canal;
        }
        /** Two-block band OUTSIDE the unchanged elliptical canal; never fills its air. */
        public boolean canalLining(double up,double across){
            double b=up-1.3*scale,c=across;
            double inner=sq(b/(2.55*scale))+sq(c/(2.7*scale));
            return inner>=1&&sq(b/(2.55*scale+2))+sq(c/(2.7*scale+2))<=1;
        }
        public boolean dorsal(double a,double b,double c){
            a/=scale;b/=scale;c/=scale;
            return b>5&&capsule(a,b,c,-.7,4.7,0,-3.1,12.3,0,2.6,.9)&&shape(a*scale,b*scale,c*scale);
        }
        /** Highest occupied voxel around the tapered dorsal tip in world space. */
        public int dorsalTop(){
            double x=center.x()+scale*(-3.1*tx+12.3*ux);
            double y=center.y()+scale*(-3.1*ty+12.3*uy);
            double z=center.z()+scale*(-3.1*tz+12.3*uz);
            int ix=(int)Math.floor(x),iy=(int)Math.floor(y),iz=(int)Math.floor(z);
            for(int py=iy+3;py>=iy-5;py--)
                for(int px=ix-4;px<=ix+4;px++)for(int pz=iz-4;pz<=iz+4;pz++)
                    if(dorsal(along(px+.5,py+.5,pz+.5),up(px+.5,py+.5,pz+.5),across(px+.5,py+.5,pz+.5)))
                        return py;
            return Integer.MIN_VALUE;
        }
        public int capDepth(){return 1+(int)(3*Formation.hash01(0,0,0,salt^0xA11L));}
        public boolean contains(double x,double y,double z){return shape(along(x,y,z),up(x,y,z),across(x,y,z));}
        public boolean drip(){return Formation.hash01(0,0,0,salt^0xD22L)<.16;}
    }
    public static List<Vertebra> model(NetherPlan p){
        var r=new Random(p.salt());var out=new ArrayList<Vertebra>();int count=Math.max(20,p.extent()/13);
        for(int i=0;i<count;i++){
            double t=i/(double)(count-1);Point center=p.spine(t);
            Point a=p.spine(Math.max(0,t-.005)),b=p.spine(Math.min(1,t+.005));
            double dx=b.x()-a.x(),dy=b.y()-a.y(),dz=b.z()-a.z(),len=Math.sqrt(dx*dx+dy*dy+dz*dz);
            double tx=dx/len,ty=dy/len,tz=dz/len,h=Math.hypot(tx,tz),rx=-tz/h,rz=tx/h;
            double ux=-ty*rz,uy=tx*rz-tz*rx,uz=ty*rx;
            double scale=(.91+.14*Math.sin(Math.PI*t))*(.91+r.nextDouble()*.15);
            double left=r.nextDouble()<.75?1.5+r.nextDouble()*4:0,right=r.nextDouble()<.75?1.5+r.nextDouble()*4:0;
            out.add(new Vertebra(center,tx,ty,tz,rx,rz,ux,uy,uz,scale,left,right,r.nextLong()));
        }
        return List.copyOf(out);
    }
}
