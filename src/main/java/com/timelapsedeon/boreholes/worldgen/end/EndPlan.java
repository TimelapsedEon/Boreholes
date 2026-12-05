package com.timelapsedeon.boreholes.worldgen.end;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.IntBinaryOperator;
import com.timelapsedeon.boreholes.worldgen.Formation;

/** Immutable world-space plans. All random choices precede chunk clipping. */
public final class EndPlan {
    private EndPlan() {}
    public static final int WHALE_CELL=4096, WHALE_BOUND=250, BLAST_CELL=192, BLAST_BOUND=80;
    public static final int WHALE_MIN_SPACING=3072;
    public record V(double x,double y,double z) {
        public V add(V b){return new V(x+b.x,y+b.y,z+b.z);}
        public V sub(V b){return new V(x-b.x,y-b.y,z-b.z);}
        public V mul(double s){return new V(x*s,y*s,z*s);}
        public double dot(V b){return x*b.x+y*b.y+z*b.z;}
        public double length(){return Math.sqrt(dot(this));}
        public V unit(){return mul(1/Math.max(1e-9,length()));}
        public V cross(V b){return new V(y*b.z-z*b.y,z*b.x-x*b.z,x*b.y-y*b.x);}
    }
    public record Bone(V a,V b,double ra,double rb,double dark,boolean core) {}
    public record Whale(int x,int y,int z,int length,double yaw,double curl,double roll,boolean harvest,long salt) {
        private V local(double x,double y,double z){
            double v=y*Math.cos(roll)-z*Math.sin(roll),w=y*Math.sin(roll)+z*Math.cos(roll);
            return new V(this.x+x*Math.cos(yaw)-w*Math.sin(yaw),this.y+v,this.z+x*Math.sin(yaw)+w*Math.cos(yaw));
        }
        public V axis(double t){
            if(harvest){
                double a=t*curl,r=length/curl;
                // Head at the upper end, tangent horizontal; body curls underneath.
                // The vertical plane rotates around Y, not around the animal's local frame.
                double x=r*Math.sin(a),y=r*Math.cos(a),z=scale()*7*Math.sin(a);
                return new V(this.x+x*Math.cos(yaw)-z*Math.sin(yaw),this.y+y,this.z+x*Math.sin(yaw)+z*Math.cos(yaw));
            }
            double angle=(t-.5)*curl,r=length/curl;
            // Horizontal crescent with an independently curved downward tail.
            double tight=curl>=3.7?1:0;
            double tail=(salt&1)==0?-1:1;
            return local(r*Math.sin(angle),14*Math.sin(Math.PI*t)-53*Math.pow(t,4)*(tight==0?1:tail*-1),r*(Math.cos(angle)-.72));
        }
        public V tangent(double t){return axis(Math.min(1,t+.001)).sub(axis(Math.max(0,t-.001))).unit();}
        public V side(double t){
            if(harvest)return new V(-Math.sin(yaw),0,Math.cos(yaw));
            return tangent(t).cross(new V(0,1,0)).unit();
        }
        public V up(double t){return side(t).cross(tangent(t)).unit();}
        public V anatomy(double t,double across,double vertical,double along){
            V s=side(t),u=up(t);
            double c=Math.cos(roll),sn=Math.sin(roll);
            return axis(t).add(s.mul(across*c-vertical*sn)).add(u.mul(across*sn+vertical*c)).add(tangent(t).mul(along));
        }
        public double scale(){return length/420.0;}
        public List<Bone> bones(){
            double s=scale();var out=new ArrayList<Bone>();var r=new Random(salt);
            int count=length/9;
            for(int i=0;i<=count;i++){
                double t=i/(double)count,rad=s*(2.5+5.2*Math.sin(Math.PI*(.15+.83*t)));
                rad*=1-.55*Math.pow(t,3);
                out.add(new Bone(anatomy(t,0,0,-2.6*s),anatomy(t,0,0,2.6*s),rad,rad,.05,true));
                if(i<count)out.add(new Bone(axis(t),axis((i+1.0)/count),rad*.44,rad*.38,.05,true));
                if(t<.82)out.add(new Bone(axis(t),anatomy(t,0,rad*1.9,0),rad*.54,rad*.20,.18,true));
            }
            int ribs=14+r.nextInt(4);
            for(int i=0;i<ribs;i++){
                double t=.13+i*.45/(ribs-1),shape=.62+.38*Math.sin(Math.PI*i/(ribs-1));
                for(int sign:new int[]{-1,1}){
                    if(r.nextDouble()<.035)continue;
                    double end=r.nextDouble()<.11?1.45+r.nextDouble()*.6:2.65;
                    V prev=axis(t);double pr=4.1*s*shape;
                    for(int j=1;j<=22;j++){
                        double a=end*j/22,rad=s*shape*(4.1-2.55*a/2.65);
                        V q=anatomy(t,sign*39*s*shape*Math.sin(a),-36*s*shape*(1-Math.cos(a)),14*s*Math.sin(a*.8));
                        out.add(new Bone(prev,q,pr,rad,.12+.75*j/22.0,true));prev=q;pr=rad;
                    }
                }
            }
            // Separate bowed mandibles, dorsal rostrum and cranial arches.
            for(int sign:new int[]{-1,1}){
                V prev=anatomy(0,sign*19*s,-8*s,5*s);
                for(int j=1;j<=18;j++){
                    double t=j/18.0;
                    V q=anatomy(0,sign*s*(19*Math.cos(t*Math.PI/2)+3),-s*(8+12*Math.sin(Math.PI*t)),5*s-76*s*t);
                    out.add(new Bone(prev,q,5*s*(1-.55*t),4.8*s*(1-.55*t),.42+.48*t,true));prev=q;
                }
                prev=anatomy(0,sign*19*s,1*s,3*s);
                for(int j=1;j<=16;j++){
                    double t=j/16.0;
                    V q=anatomy(0,sign*s*(18*(1-t)+2),s*(5+11*Math.sin(Math.PI*t)),3*s-76*s*t);
                    out.add(new Bone(prev,q,7*s*(1-.66*t),7*s*(1-.68*t),.30+.55*t,true));prev=q;
                }
                // Cranial arch and socket framing; open space between the upper and lower jaw.
                out.add(new Bone(anatomy(0,sign*20*s,-9*s,5*s),anatomy(0,sign*22*s,12*s,-9*s),6*s,7*s,.35,true));
                out.add(new Bone(anatomy(0,sign*22*s,12*s,-9*s),anatomy(0,0,17*s,-19*s),7*s,8*s,.25,true));
                // Shoulder, forearm and elongated digit rays.
                V shoulder=anatomy(.24,sign*30*s,-23*s,2*s),elbow=anatomy(.27,sign*51*s,-37*s,10*s),wrist=anatomy(.30,sign*67*s,-43*s,18*s);
                out.add(new Bone(shoulder,elbow,5*s,4*s,.35,true));
                out.add(new Bone(elbow,wrist,4*s,3*s,.65,true));
                for(int digit=0;digit<5;digit++){
                    V tip=anatomy(.30,sign*(79+4*Math.sin(Math.PI*digit/4))*s,-s*(48+digit*3),(20+digit*8)*s);
                    out.add(new Bone(wrist,tip,2.4*s,1.2*s,.85,true));
                }
                // Fictional mineralized flukes; five tapered rays per lobe.
                for(int j=0;j<5;j++){
                    V mid=anatomy(1,sign*(20+j*4)*s,-(7+j*3)*s,(10+j*3)*s);
                    V tip=anatomy(1,sign*(45+j*5)*s,-(14+j*4)*s,(23+j*5)*s);
                    out.add(new Bone(axis(1),mid,3.5*s,2.4*s,.4,true));
                    out.add(new Bone(mid,tip,2.4*s,1.3*s,.85,true));
                }
            }
            out.add(new Bone(anatomy(0,0,9*s,6*s),anatomy(0,0,10*s,-59*s),12*s,5*s,.25,true));
            return List.copyOf(out);
        }
    }
    /** Stable jittered lattice with a reserved inner-void specimen. Adjacent
     * ordinary centers are >=3072 blocks apart, including across negative cells. */
    public static int[] whaleCenter(long seed,int cx,int cz){
        var inner=new Random(seed^0xDAA1979L);
        int ix=inner.nextBoolean()?0:-1,iz=inner.nextBoolean()?0:-1;
        int sx=ix==0?480:-480,sz=iz==0?480:-480;
        if(cx==ix&&cz==iz)return new int[]{sx,sz};
        var r=new Random(seed^0x715D8E3A25L^(cx*341873128712L)^(cz*132897987541L));
        if(r.nextDouble()>.80)return null;
        int x=cx*WHALE_CELL+WHALE_CELL/2-512+r.nextInt(1025);
        int z=cz*WHALE_CELL+WHALE_CELL/2-512+r.nextInt(1025);
        if(Math.hypot(x-sx,z-sz)<WHALE_MIN_SPACING)return null;
        return new int[]{x,z};
    }
    public static Whale whale(long seed,int cx,int cz,int min,int max,IntBinaryOperator height){
        return whale(seed,cx,cz,min,max,height,(x,z)->2);
    }
    /** Biome score: 2 small End islands, 1 barrens, 0 other. */
    public static Whale whale(long seed,int cx,int cz,int min,int max,IntBinaryOperator height,IntBinaryOperator biome){
        int[] center=whaleCenter(seed,cx,cz);if(center==null)return null;
        int x=center[0],z=center[1];
        var r=new Random(seed^0xC3711A5EL^(cx*341873128712L)^(cz*132897987541L));
        double radius=Math.hypot(x,z);
        if(radius<450)return null;
        // Retain the original ordinary candidate RNG sequence; harvest uses independent site
        // search and fit. Inner-ring reserved candidate can never be a harvest site.
        var choice=new Random(seed^0xE77C431D5L^(cx*341873128712L)^(cz*132897987541L));
        if(radius>1200&&choice.nextDouble()<.70){
            Whale site=harvestCandidate(seed,cx,cz,min,max,height,biome,center,choice);
            if(site!=null)return site;
        }
        int top=min;boolean empty=true;
        for(int dx=-192;dx<=192;dx+=96)for(int dz=-192;dz<=192;dz+=96){
            int h=height.applyAsInt(x+dx,z+dz);top=Math.max(top,h);empty&=h<=min+3;
        }
        if(radius<1000&&!empty)return null;
        if(!empty&&radius<1200)return null;
        int length=300+r.nextInt(301);
        double yaw=r.nextDouble()*Math.PI*2;
        boolean curled=r.nextDouble()<.45;
        double curl=curled?3.85+r.nextDouble()*.80:2.5+r.nextDouble()*.65;
        double roll=(r.nextDouble()-.5)*(curled?.48:.28);
        r.nextDouble(); // preserve the ordinary specimen's prior salt sequence
        boolean harvest=false;
        long salt=r.nextLong();
        // Fit the intact pose to the vertical envelope, then raise it as high as possible.
        // No pose-dependent rejection merely because the tail is reversed.
        Whale template=new Whale(x,0,z,length,yaw,curl,roll,harvest,salt);
        double lo=Double.POSITIVE_INFINITY,hi=Double.NEGATIVE_INFINITY;
        for(Bone b:template.bones())for(V q:new V[]{b.a,b.b}){
            double pad=Math.max(b.ra,b.rb);
            if(Math.abs(q.x-x)+pad>WHALE_BOUND||Math.abs(q.z-z)+pad>WHALE_BOUND)return null;
            lo=Math.min(lo,q.y-pad);hi=Math.max(hi,q.y+pad);
        }
        int y=(int)Math.floor(max-7-hi);
        if(y+lo<Math.max(min+4,top+5))return null;
        return new Whale(x,y,z,length,yaw,curl,roll,harvest,salt);
    }
    private static Whale harvestCandidate(long seed,int cx,int cz,int min,int max,IntBinaryOperator height,IntBinaryOperator biome,int[] center,Random r){
        int bx=cx*WHALE_CELL+WHALE_CELL/2,bz=cz*WHALE_CELL+WHALE_CELL/2;
        var inner=new Random(seed^0xDAA1979L);
        int ix=inner.nextBoolean()?480:-480,iz=inner.nextBoolean()?480:-480;
        int length=380+r.nextInt(181);
        double yaw=r.nextDouble()*Math.PI*2,curl=r.nextBoolean()?4.75+r.nextDouble()*.30:3.55+r.nextDouble()*.25;
        long salt=r.nextLong();
        // Fit once, then translate the same candidate instead of rebuilding the anatomy for each site.
        Whale template=fitHarvest(0,0,length,yaw,curl,salt,min,max);
        if(template==null)return null;
        var bounds=HarvestSite.bounds(template);
        var footprint=HarvestSite.clearance(bounds);
        var offsets=new ArrayList<int[]>();
        offsets.add(new int[]{center[0]-bx,center[1]-bz});
        for(int dx=-512;dx<=512;dx+=256)for(int dz=-512;dz<=512;dz+=256)
            offsets.add(new int[]{dx,dz});
        double best=Double.POSITIVE_INFINITY;
        Whale result=null;
        for(int[] offset:offsets){
            int x=bx+offset[0],z=bz+offset[1];
            if(Math.hypot(x,z)<1500||Math.hypot(x-ix,z-iz)<WHALE_MIN_SPACING)continue;
            if(biome.applyAsInt(x,z)==0)continue;
            int total=0,land=0,small=0,other=0;
            boolean thick=false;
            // Score actual footprint plus clearance fringe; no whole-island erasure.
            for(int px=footprint.minX();px<=footprint.maxX();px+=20)
                for(int pz=footprint.minZ();pz<=footprint.maxZ();pz+=20){
                    if(!footprint.contains(px,pz))continue;
                    total++;
                    int b=biome.applyAsInt(x+px,z+pz);
                    if(b==2)small++;else if(b==0)other++;
                    int top=height.applyAsInt(x+px,z+pz);
                    if(top>min+3)land++;
                    if(b==0&&top>min+3)thick=true;
                }
            if(total==0||thick||other*5>total||land*100>total*55)continue;
            // Prefer empty space, then predominantly Small End Islands. A sparse barrens
            // site is also valid. Never clear sampled highlands/midlands terrain.
            double score=land/(double)total*4+other/(double)total*2+(1-small/(double)total)*.25;
            if(score<best){
                best=score;
                result=new Whale(x,template.y(),z,template.length(),yaw,curl,0,true,salt);
                if(land==0&&small==total)break;
            }
        }
        return result;
    }
    public static Whale fitHarvest(int x,int z,int length,double yaw,double curl,long salt,int min,int max){
        // Uniformly size the anatomy, not the character-scale architecture.
        for(int size=length;size>=280;size-=15){
            var template=new Whale(x,0,z,size,yaw,curl,0,true,salt);
            var bounds=HarvestSite.bounds(template);
            if(bounds.maxY()-bounds.minY()>max-min-18)continue;
            if(bounds.minX()<x-WHALE_BOUND||bounds.maxX()>x+WHALE_BOUND||
                bounds.minZ()<z-WHALE_BOUND||bounds.maxZ()>z+WHALE_BOUND)continue;
            int y=min+9-bounds.minY()+(max-min-18-(bounds.maxY()-bounds.minY()))/2;
            return new Whale(x,y,z,size,yaw,curl,0,true,salt);
        }
        return null;
    }
    /** Palette position, not bands: adjacent colors dither using reproducible local noise. */
    public static int palette(double gradient,int x,int y,int z,long salt){
        double g=Math.max(0,Math.min(1,gradient));
        double p=g*5;
        int lo=(int)p;
        return Math.min(5,lo+(Formation.hash01(x,y,z,salt)<p-lo?1:0));
    }
    public record Peak(int x,int z,int base,int depth,int radius,long salt){
        public int bottom(int px,int pz){
            double dx=(px-x)/(double)radius,dz=(pz-z)/(double)radius;
            double angle=(salt&65535L)*.0001;
            double u=dx*Math.cos(angle)+dz*Math.sin(angle),v=-dx*Math.sin(angle)+dz*Math.cos(angle);
            double d=Math.sqrt(u*u+v*v*1.55);
            double warp=.11*Math.sin(px*.13+pz*.07+(salt&65535L)*.001);
            double extent=.94+warp;
            if(d>=extent)return base;
            // Sharp summit, broad foothills; radial ridges avoid perfect cones.
            double a=Math.atan2(v,u),ridge=1+.12*Math.sin(a*5+angle)*Math.min(1,d*3);
            return base-(int)Math.round(depth*Math.pow(Math.max(0,1-d/extent),1.22)*ridge);
        }
    }
    public record Shard(V source,V destination,double radius,double yaw,long salt){
        public V sourceAt(double x,double y,double z){
            V v=new V(x,y,z).sub(destination);
            return source.add(new V(v.x*Math.cos(yaw)+v.z*Math.sin(yaw),v.y,-v.x*Math.sin(yaw)+v.z*Math.cos(yaw)));
        }
        public boolean contains(double x,double y,double z){
            V v=sourceAt(x,y,z).sub(source);
            double edge=radius*(.77+.12*Math.sin(v.x*.69+v.y*.51+salt*.000000001)+.10*Math.cos(v.z*.76-v.y*.49));
            return v.length()<=edge;
        }
    }
    public record Blast(int x,int y,int z,double radius,V axis,long salt,List<Shard> shards){
        public boolean cavity(double px,double py,double pz){return new V(px-x,py-y,pz-z).length()<radius;}
        public boolean core(double px,double py,double pz){return new V(px-x,py-y,pz-z).length()<=Math.max(1.5,radius*.20);}
    }
    public static Blast blast(int x,int y,int z,double radius,V direction,long salt,int min,int max){
        var r=new Random(salt);V origin=new V(x,y,z),axis=direction.unit();var shards=new ArrayList<Shard>();
        // Discrete clusters along outward rays. No tube/ray geometry is emitted.
        double scale=radius/30.0,gap=Math.max(2,radius/6);
        for(int ray=0;ray<(radius<10?9:14);ray++){
            V dir=axis.mul(1.2).add(new V(r.nextDouble()*2-1,r.nextDouble()*2-1,r.nextDouble()*2-1)).unit();
            if(dir.dot(axis)<.18)continue;
            for(int tier=0;tier<3;tier++){
                double rad=Math.max(.85,((tier==0?5.5:tier==1?3.5:1.7)+r.nextDouble()*(tier==0?4:tier==1?3:2))*scale);
                // Material comes from behind the impact face, not from the empty outward ray.
                V source=origin.add(dir.mul((radius-rad-1)*(-.18-.55*r.nextDouble())));
                V dest=origin.add(dir.mul(radius+rad+Math.max(3,12*scale)+tier*24*scale+r.nextDouble()*14*scale));
                if(dest.y-rad<min+2||dest.y+rad>=max-2||Math.abs(dest.x-x)+rad>BLAST_BOUND||Math.abs(dest.z-z)+rad>BLAST_BOUND)continue;
                boolean separated=true;
                for(Shard s:shards)if(s.destination.sub(dest).length()<s.radius+rad+gap){separated=false;break;}
                if(separated)shards.add(new Shard(source,dest,rad,r.nextDouble()*Math.PI*2,r.nextLong()));
            }
        }
        return new Blast(x,y,z,radius,axis,salt,List.copyOf(shards));
    }
}
