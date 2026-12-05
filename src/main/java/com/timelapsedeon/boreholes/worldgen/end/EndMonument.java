package com.timelapsedeon.boreholes.worldgen.end;

import java.util.*;
import java.util.function.IntBinaryOperator;
import com.timelapsedeon.boreholes.worldgen.Formation;
import com.timelapsedeon.boreholes.worldgen.end.EndPlan.V;

/** Chunk-independent analytical monuments. Only immutable geometry is cached. */
public final class EndMonument {
    private EndMonument(){}
    public static final int CELL=3072, BOUND=132;
    public static final int MIN_SPACING=2048;
    public enum Kind { ORRERY, HALO }
    public enum Material { NONE, END_STONE, OBSIDIAN, CRYING_OBSIDIAN, IRON, AMETHYST, OCHRE, BRICK, PURPUR, PILLAR, ROD }
    public record Arc(double start,double length,V shift){
        public boolean contains(double angle){
            double a=(angle-start)%(2*Math.PI);if(a<0)a+=2*Math.PI;
            return a<length;
        }
    }
    public record Ring(V u,V v,V n,double radius,double width,double thickness,List<Arc> arcs,int phase){
        // For each displaced arc use its own origin and exact local ring coordinates.
        public Material at(V p,boolean built,long salt,int x,int y,int z){
            for(var arc:arcs){
                V q=p.sub(arc.shift());
                double height=q.dot(n);
                if(Math.abs(height)>thickness+1.2)continue;
                double a=q.dot(u),b=q.dot(v),rr=Math.hypot(a,b);
                if(Math.abs(rr-radius)>width+1.2)continue;
                double angle=Math.atan2(b,a);
                if(!arc.contains(angle))continue;
                double radial=Math.abs(rr-radius);
                double phaseAngle=angle*radius;
                if(built){
                    // Rectangular cross section on the horizontal walkable ring; modular
                    // raised ribs and luminous inlays on the instrument rings.
                    int panel=Math.floorMod((int)Math.floor(phaseAngle)+phase,12);
                    if(radial<=width&&Math.abs(height)<=thickness){
                        if(radial<1.0&&Math.abs(height)<.9&&panel<3)return Material.OBSIDIAN;
                        if(radial>width-1.35||panel<2)return Material.BRICK;
                        return Math.abs(height)>thickness-1?Material.PURPUR:Material.PILLAR;
                    }
                    if(panel==4&&radial<.8&&height>thickness&&height<=thickness+1.1)return Material.ROD;
                    if(panel<2&&radial<width+1&&Math.abs(height)<thickness+1)return Material.PURPUR;
                }else{
                    // Weathered stone cross section, with coherent interior mineral ribs.
                    double rough=.14*Math.sin(angle*17+phase)+.08*Math.cos(angle*43+height*.45);
                    double field=Math.pow(radial/width,2)+Math.pow(height/thickness,2);
                    if(field>1+rough)continue;
                    double vein=Math.abs(Math.sin(angle*12+height*.22+phase));
                    if(vein<.15&&field<.75){
                        if(field>.35&&Formation.hash01(x,y,z,salt^0x722L)<.11)return Material.OCHRE;
                        return vein<.055?Material.CRYING_OBSIDIAN:Material.OBSIDIAN;
                    }
                    if(vein<.24&&field>.35)return Material.AMETHYST;
                    if(field<.13)return Material.OBSIDIAN;
                    return Material.END_STONE;
                }
            }
            return Material.NONE;
        }
    }
    public record Arm(V a,V b,double width){
        public Material at(V p){
            double dx=b.x()-a.x(),dz=b.z()-a.z(),len=dx*dx+dz*dz;
            double t=((p.x()-a.x())*dx+(p.z()-a.z())*dz)/len;
            if(t<0||t>1)return Material.NONE;
            double dist=Math.hypot(p.x()-a.x()-dx*t,p.z()-a.z()-dz*t);
            double y=p.y()-(a.y()+(b.y()-a.y())*t);
            if(dist>width||y< -2.5||y>1.5)return Material.NONE;
            if(y>0.5)return dist>width-1?Material.BRICK:Material.NONE;
            return dist>width-1?Material.BRICK:Material.PURPUR;
        }
    }
    public record Plan(Kind kind,int x,int y,int z,int radius,int vertical,long salt,List<Ring> rings,List<Arm> arms){
        public boolean overlaps(int x0,int z0){
            return x+radius>=x0&&x-radius<=x0+15&&z+radius>=z0&&z-radius<=z0+15;
        }
        public Material material(int px,int py,int pz){
            V p=new V(px+.5-x,py+.5-y,pz+.5-z);
            if(Math.abs(p.y())>vertical||Math.abs(p.x())>radius||Math.abs(p.z())>radius)return Material.NONE;
            if(kind==Kind.ORRERY){
                // Spherical shell with open equatorial belt, central suspended nucleus,
                // four instrument apertures and a traversable annular observation deck.
                double d=p.length(),flat=Math.hypot(p.x(),p.z());
                if(d<3)return Material.IRON;
                if(d<7)return Material.OBSIDIAN;
                if(d<8&&Math.abs(p.y())>1.4)return Material.CRYING_OBSIDIAN;
                if(d>=15&&d<18&&Math.abs(p.y())>4&&Math.abs(p.x())>2.5&&Math.abs(p.z())>2.5)
                    return Math.floorMod(py,5)==0?Material.BRICK:Material.PURPUR;
                if(flat>=10&&flat<=22&&p.y()>=-2&&p.y()<=0)
                    return flat>20?Material.BRICK:Material.PURPUR;
                if(flat>=20&&flat<=21&&p.y()>0&&p.y()<2&&Math.floorMod(px+pz,6)==0)return Material.ROD;
                for(var arm:arms){var mat=arm.at(p);if(mat!=Material.NONE)return mat;}
            }
            for(var ring:rings){
                var mat=ring.at(p,kind==Kind.ORRERY,salt,px,py,pz);
                if(mat!=Material.NONE)return mat;
            }
            return Material.NONE;
        }
    }
    public record Site(Kind kind,int x,int z,int extent,long salt){}
    public static Site site(long seed,int cx,int cz){
        var r=new Random(seed^0x992D8707ACL^(cx*341873128712L)^(cz*132897987541L));
        if(r.nextDouble()>.65)return null;
        Kind kind=r.nextDouble()<.42?Kind.ORRERY:Kind.HALO;
        // Shared jittered lattice: even neighboring cross-family centers are at least 2048 apart.
        int x=cx*CELL+CELL/2-512+r.nextInt(1025);
        int z=cz*CELL+CELL/2-512+r.nextInt(1025);
        if(Math.hypot(x,z)<1200)return null;
        int extent=kind==Kind.ORRERY?60+r.nextInt(51):50+r.nextInt(51);
        return new Site(kind,x,z,extent,r.nextLong());
    }
    private static Ring ring(double radius,double width,double thick,double yaw,double tilt,List<Arc> arcs,int phase){
        V u=new V(Math.cos(yaw),0,Math.sin(yaw));
        V v=new V(-Math.sin(yaw)*Math.cos(tilt),Math.sin(tilt),Math.cos(yaw)*Math.cos(tilt));
        return new Ring(u,v,u.cross(v).mul(-1),radius,width,thick,List.copyOf(arcs),phase);
    }
    private static List<Arc> broken(Random r,boolean displaced){
        double start=r.nextDouble()*Math.PI*2;
        int n=3+r.nextInt(3);double slot=Math.PI*2/n;
        var arcs=new ArrayList<Arc>();
        for(int i=0;i<n;i++){
            double gap=.10+r.nextDouble()*.26;
            V shift=displaced&&i==n-1?new V(7+r.nextInt(9),-9+r.nextInt(19),-10+r.nextInt(21)):new V(0,0,0);
            arcs.add(new Arc(start+i*slot+gap/2,slot-gap,shift));
        }
        return arcs;
    }
    public static Plan plan(Site site,int min,int max,IntBinaryOperator height){
        var r=new Random(site.salt);
        int extent=site.extent;var rings=new ArrayList<Ring>();var arms=new ArrayList<Arm>();
        double yaw=r.nextDouble()*Math.PI*2;
        if(site.kind==Kind.ORRERY){
            // One largely intact horizontal orbital promenade; inclined instrument
            // rings are independent, partly broken, and share a central apparatus.
            var main=List.of(new Arc(yaw,Math.PI*2-(.15+r.nextDouble()*.18),new V(0,0,0)));
            rings.add(ring(extent,5,2.5,0,0,main,r.nextInt(12)));
            rings.add(ring(extent*.73,3.6,2,yaw,.55+r.nextDouble()*.35,broken(r,false),r.nextInt(12)));
            rings.add(ring(extent*.52,3,2,yaw+1.5,1.03+r.nextDouble()*.40,broken(r,false),r.nextInt(12)));
            if(r.nextBoolean())rings.add(ring(extent*.34,2.5,1.8,yaw-.9,.40,broken(r,false),r.nextInt(12)));
            // Cardinal walkable bridges lead from the hub to the horizontal ring.
            for(int i=0;i<4;i++){
                double a=yaw+i*Math.PI/2;
                double normalized=(a-yaw+Math.PI*2)%(Math.PI*2);
                if(normalized>main.get(0).length())continue;
                arms.add(new Arm(new V(18*Math.cos(a),0,18*Math.sin(a)),
                    new V((extent-2)*Math.cos(a),0,(extent-2)*Math.sin(a)),2.5));
            }
        }else{
            // Geological halo: thick weathered ring, irregular gaps, one displaced arc.
            // Secondary smaller ring is occasional and distinct, not an orrery apparatus.
            double tilt=.25+r.nextDouble()*1.15;
            rings.add(ring(extent,5+r.nextDouble()*3,3.5+r.nextDouble()*2,yaw,tilt,broken(r,true),r.nextInt(50)));
            if(r.nextDouble()<.30)rings.add(ring(extent*.62,3.5,3,yaw+.55,Math.max(.15,tilt-.3),broken(r,true),r.nextInt(50)));
        }
        // Conservative full 3-D envelope derived from ring basis and displaced arcs.
        double xx=23,zz=23,yy=23;
        for(var ring:rings)for(var arc:ring.arcs){
            double radial=ring.radius+ring.width+1.3,normal=ring.thickness+1.3;
            xx=Math.max(xx,Math.abs(arc.shift.x())+radial*Math.hypot(ring.u.x(),ring.v.x())+normal*Math.abs(ring.n.x()));
            yy=Math.max(yy,Math.abs(arc.shift.y())+radial*Math.hypot(ring.u.y(),ring.v.y())+normal*Math.abs(ring.n.y()));
            zz=Math.max(zz,Math.abs(arc.shift.z())+radial*Math.hypot(ring.u.z(),ring.v.z())+normal*Math.abs(ring.n.z()));
        }
        int radius=(int)Math.ceil(Math.max(xx,zz))+1,vertical=(int)Math.ceil(yy)+1;
        if(radius>BOUND||max-min<2*vertical+12)return null;
        int top=min;
        for(int dx=-radius;dx<=radius;dx+=32)for(int dz=-radius;dz<=radius;dz+=32)
            top=Math.max(top,height.applyAsInt(site.x+dx,site.z+dz));
        int low=Math.max(min+6+vertical,top+9+vertical),high=max-7-vertical;
        if(low>high)return null;
        int y=low+r.nextInt(high-low+1);
        return new Plan(site.kind,site.x,y,site.z,radius,vertical,site.salt,List.copyOf(rings),List.copyOf(arms));
    }
}
