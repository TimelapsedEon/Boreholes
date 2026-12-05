package com.timelapsedeon.boreholes.worldgen.end;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.EndRodBlock;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.PoweredRailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;

/** An irregular camp attached to the animal, not a surrounding cage.
 * All positions are immutable world coordinates. Build once per cached specimen. */
public final class HarvestSite {
    private HarvestSite(){}
    public enum Role { SKULL, SPINE, CAMP, RIB, TAIL, FLIPPER }
    public record Node(BlockPos center,BlockPos anchor,int rx,int rz,Role role){}
    public record Bounds(int minX,int minY,int minZ,int maxX,int maxY,int maxZ){}
    /** Rounded rectangle around anatomy and camp, with a 16-block air margin. */
    public record Clearance(int left,int right,int front,int back){
        public static final int MARGIN=16;
        public int minX(){return left-MARGIN;} public int maxX(){return right+MARGIN;}
        public int minZ(){return front-MARGIN;} public int maxZ(){return back+MARGIN;}
        public boolean contains(int x,int z){
            int dx=Math.max(0,Math.max(left-x,x-right)),dz=Math.max(0,Math.max(front-z,z-back));
            return dx<=MARGIN&&dz<=MARGIN&&dx*dx+dz*dz<=MARGIN*MARGIN;
        }
        public boolean overlaps(int x0,int z0,int x1,int z1){return minX()<=x1&&maxX()>=x0&&minZ()<=z1&&maxZ()>=z0;}
    }
    public static Clearance clearance(Bounds b){return new Clearance(b.minX(),b.maxX(),b.minZ(),b.maxZ());}
    public record Voxel(BlockPos pos,BlockState state){}
    public record Model(List<Node> nodes,Map<Long,List<Voxel>> chunks,Bounds bounds) {
        public List<Voxel> voxels(int cx,int cz){return chunks.getOrDefault(key(cx,cz),List.of());}
    }
    private static long key(int x,int z){return ((long)x<<32)|(z&0xffffffffL);}
    private static BlockPos pos(EndPlan.V p){return new BlockPos((int)Math.floor(p.x()),(int)Math.floor(p.y()),(int)Math.floor(p.z()));}
    private static final BlockState DECK=Blocks.PURPUR_BLOCK.defaultBlockState(), BRICK=Blocks.END_STONE_BRICKS.defaultBlockState(),
        PILLAR=Blocks.PURPUR_PILLAR.defaultBlockState(), DARK=Blocks.OBSIDIAN.defaultBlockState(),
        ROD=Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING,Direction.UP),
        RAILING=Blocks.END_STONE_BRICK_WALL.defaultBlockState();
    public static List<Node> nodes(EndPlan.Whale w){
        var out=new ArrayList<Node>();var r=new Random(w.salt()^0x483ED67L);
        // Main work chain follows one side of the spine. Interior camp and rib/fin
        // satellites are branches; all platforms remain player-sized.
        int sign=r.nextBoolean()?1:-1;
        double[] ts={0,.15,.31,.48,.66,.83,1};
        Role[] roles={Role.SKULL,Role.SPINE,Role.CAMP,Role.SPINE,Role.SPINE,Role.SPINE,Role.TAIL};
        for(int i=0;i<ts.length;i++){
            double t=ts[i],off=(i==2?34:23)+r.nextInt(7);
            var anchor=w.anatomy(t,0,0,i==0?-26*w.scale():0);
            var q=w.anatomy(t,sign*(off+8*w.scale()),0,i==0?-26*w.scale():0);
            var c=pos(q.add(new EndPlan.V(0,-4,0)));
            out.add(new Node(c,pos(anchor),i==2?13:5+r.nextInt(3),i==2?10:5+r.nextInt(3),roles[i]));
        }
        for(int i=0;i<3;i++){
            double t=.22+i*.13;
            int s=i==1?-sign:sign;
            double across=s*(i==2?47:36)*w.scale();
            var anchor=w.anatomy(t,across,-23*w.scale(),0);
            var q=w.anatomy(t,across+s*12,-23*w.scale(),0);
            out.add(new Node(pos(q.add(new EndPlan.V(0,-3,0))),pos(anchor),5+r.nextInt(3),5, i==2?Role.FLIPPER:Role.RIB));
        }
        return List.copyOf(out);
    }
    /** Bounds conservative for all deck, housing and routing geometry. No voxel materialization during fitting. */
    public static Bounds bounds(EndPlan.Whale w){
        double x0=w.x(),y0=w.y(),z0=w.z(),x1=x0,y1=y0,z1=z0;
        for(var bone:w.bones())for(var p:new EndPlan.V[]{bone.a(),bone.b()}){
            double r=Math.max(bone.ra(),bone.rb())+1;
            x0=Math.min(x0,p.x()-r);x1=Math.max(x1,p.x()+r);
            y0=Math.min(y0,p.y()-r);y1=Math.max(y1,p.y()+r);
            z0=Math.min(z0,p.z()-r);z1=Math.max(z1,p.z()+r);
        }
        for(var n:nodes(w)){
            var p=n.center();
            x0=Math.min(x0,p.getX()-n.rx()-6);x1=Math.max(x1,p.getX()+n.rx()+6);
            z0=Math.min(z0,p.getZ()-n.rz()-6);z1=Math.max(z1,p.getZ()+n.rz()+6);
            y0=Math.min(y0,p.getY()-9);y1=Math.max(y1,p.getY()+9);
        }
        return new Bounds((int)Math.floor(x0),(int)Math.floor(y0),(int)Math.floor(z0),(int)Math.ceil(x1),(int)Math.ceil(y1),(int)Math.ceil(z1));
    }
    private static final class Builder{
        final Map<BlockPos,BlockState> blocks=new LinkedHashMap<>();
        void put(int x,int y,int z,BlockState state){blocks.put(new BlockPos(x,y,z),state);}
        void put(BlockPos p,BlockState state){blocks.put(p,state);}
        void clear(int x,int y,int z){blocks.remove(new BlockPos(x,y,z));}
        void beam(BlockPos a,BlockPos b,BlockState state){
            int dx=b.getX()-a.getX(),dy=b.getY()-a.getY(),dz=b.getZ()-a.getZ();
            int count=Math.max(1,Math.max(Math.abs(dx),Math.max(Math.abs(dy),Math.abs(dz))));
            for(int i=0;i<=count;i++)put(a.getX()+(int)Math.round(dx*i/(double)count),
                a.getY()+(int)Math.round(dy*i/(double)count),a.getZ()+(int)Math.round(dz*i/(double)count),state);
        }
        void deck(Node n){
            int x=n.center.getX(),y=n.center.getY(),z=n.center.getZ();
            for(int u=-n.rx;u<=n.rx;u++)for(int v=-n.rz;v<=n.rz;v++){
                if(Math.abs(u)==n.rx&&Math.abs(v)==n.rz)continue;
                put(x+u,y,z+v,(Math.abs(u)==n.rx||Math.abs(v)==n.rz||Math.floorMod(u,5)==0)?BRICK:DECK);
                if(Math.abs(u)==n.rx||Math.abs(v)==n.rz)put(x+u,y+1,z+v,RAILING);
            }
            // Local cantilevers connect to the anatomy instead of hanging from an external tower.
            for(int side:new int[]{-1,1}){
                var a=new BlockPos(x+side*(n.rx-2),y-1,z);
                var b=new BlockPos(x+side*(n.rx-2),y-5,z);
                beam(a,b,PILLAR);beam(b,n.anchor,DARK);
            }
            for(int u:new int[]{-n.rx+2,n.rx-2})for(int v:new int[]{-n.rz+2,n.rz-2}){
                put(x+u,y+1,z+v,PILLAR);put(x+u,y+2,z+v,ROD);
            }
        }
        void room(Node n,int cx,int cz,int rx,int rz,boolean living){
            int y=n.center.getY();
            // Roof, partial window walls, open entrance facing the central aisle.
            for(int u=-rx;u<=rx;u++)for(int v=-rz;v<=rz;v++){
                int x=cx+u,z=cz+v;
                put(x,y+5,z,(Math.abs(u)==rx||Math.abs(v)==rz)?BRICK:DECK);
                if(Math.abs(u)!=rx&&Math.abs(v)!=rz)continue;
                if(v==rz&&Math.abs(u)<=1)continue;
                for(int k=1;k<=4;k++){
                    if((k==2||k==3)&&Math.abs(u)==rx&&Math.abs(v)<rz-1)
                        put(x,y+k,z,Blocks.IRON_BARS.defaultBlockState());
                    else put(x,y+k,z,(Math.abs(u)==rx&&Math.abs(v)==rz)?PILLAR:BRICK);
                }
            }
            put(cx,y+4,cz,Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING,Direction.DOWN));
            if(living){
                // Wool sleeping mats instead of explosive vanilla beds in the End.
                for(int u:new int[]{-rx+1,rx-1}){
                    put(cx+u,y+1,cz-rz+1,Blocks.WHITE_WOOL.defaultBlockState());
                    put(cx+u,y+1,cz-rz+2,Blocks.PURPLE_WOOL.defaultBlockState());
                    put(cx+u,y+1,cz-rz+3,Blocks.PURPLE_WOOL.defaultBlockState());
                }
                put(cx,y+1,cz-rz+1,Blocks.BARREL.defaultBlockState());
                put(cx,y+1,cz+1,Blocks.PURPUR_SLAB.defaultBlockState());
                put(cx-2,y+1,cz+1,Blocks.PURPUR_STAIRS.defaultBlockState());
                put(cx+2,y+1,cz+1,Blocks.PURPUR_STAIRS.defaultBlockState());
            }else{
                put(cx-rx+1,y+1,cz-rz+1,Blocks.CRAFTING_TABLE.defaultBlockState());
                put(cx-rx+2,y+1,cz-rz+1,Blocks.SMITHING_TABLE.defaultBlockState());
                put(cx+rx-1,y+1,cz-rz+1,Blocks.ANVIL.defaultBlockState());
                put(cx+rx-1,y+1,cz-rz+2,Blocks.FURNACE.defaultBlockState());
                put(cx,y+1,cz-rz+1,Blocks.BARREL.defaultBlockState());
                put(cx,y+2,cz-rz+1,Blocks.BARREL.defaultBlockState());
            }
        }
        void details(Node n,long salt){
            int x=n.center.getX(),y=n.center.getY(),z=n.center.getZ();
            if(n.role==Role.CAMP){
                room(n,x-7,z-4,4,4,true);
                room(n,x+7,z-4,4,4,false);
                // Central mess and supply aisle, open to the rest of the site.
                for(int u=-3;u<=3;u++)put(x+u,y+1,z+6,Blocks.PURPUR_SLAB.defaultBlockState());
                for(int u:new int[]{-4,4})put(x+u,y+1,z+6,Blocks.BARREL.defaultBlockState());
                // Raised loading ledge with a short stair approach.
                for(int u=-2;u<=2;u++){
                    put(x+u,y+1,z-1,Blocks.PURPUR_STAIRS.defaultBlockState().setValue(StairBlock.FACING,Direction.NORTH));
                    put(x+u,y+1,z-2,DECK);
                    put(x+u,y+2,z-3,BRICK);
                    put(x+u,y+2,z-2,Blocks.PURPUR_STAIRS.defaultBlockState().setValue(StairBlock.FACING,Direction.NORTH));
                }
                for(int v=3;v<=7;v++)put(x-10,y+1,z+v,Blocks.BARREL.defaultBlockState());
            }else{
                // Workstations and piled extracted material, tucked to the perimeter.
                put(x-n.rx+2,y+1,z-n.rz+2,Blocks.CRAFTING_TABLE.defaultBlockState());
                put(x-n.rx+3,y+1,z-n.rz+2,Blocks.BARREL.defaultBlockState());
                put(x+n.rx-2,y+1,z-n.rz+2,Blocks.OBSIDIAN.defaultBlockState());
                put(x+n.rx-2,y+2,z-n.rz+2,Blocks.OBSIDIAN.defaultBlockState());
                put(x+n.rx-3,y+1,z-n.rz+2,Blocks.ANVIL.defaultBlockState());
                // A small hoist, with chains and a supported task lamp.
                int hx=x+n.rx-2,hz=z+n.rz-2;
                for(int k=1;k<=5;k++)put(hx,y+k,hz,PILLAR);
                for(int k=1;k<=3;k++)put(hx-k,y+5,hz,PILLAR);
                for(int k=2;k<=4;k++)put(hx-3,y+k,hz,Blocks.CHAIN.defaultBlockState());
                put(hx-3,y+1,hz,Blocks.HOPPER.defaultBlockState());
                if(n.role==Role.SKULL||n.role==Role.TAIL){
                    // A short supported, level loading siding; not a dimension-wide rail system.
                    for(int u=-n.rx+2;u<=n.rx-2;u++){
                        boolean powered=u==0;
                        put(x+u,y,z+n.rz-3,powered?Blocks.REDSTONE_BLOCK.defaultBlockState():BRICK);
                        put(x+u,y+1,z+n.rz-3,powered?
                            Blocks.POWERED_RAIL.defaultBlockState().setValue(PoweredRailBlock.SHAPE,RailShape.EAST_WEST).setValue(PoweredRailBlock.POWERED,true):
                            Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE,RailShape.EAST_WEST));
                    }
                }
            }
        }
        // Horizontal walk segment. Edges have railings, center stays clear.
        void walkway(BlockPos a,BlockPos b){
            int x=a.getX(),z=a.getZ(),y=a.getY(),dx=Integer.compare(b.getX(),x),dz=Integer.compare(b.getZ(),z);
            if(dx!=0&&dz!=0)throw new IllegalArgumentException("non-cardinal path");
            int steps=Math.abs(b.getX()-x)+Math.abs(b.getZ()-z);
            if(steps==0){floor(x,y,z,0,1);return;}
            for(int i=0;i<=steps;i++){
                int px=x+i*dx,pz=z+i*dz;floor(px,y,pz,dx,dz);
                if(i>0&&i<steps&&i%9==0){put(px+dz,y-1,pz-dx,PILLAR);put(px+dz,y-2,pz-dx,PILLAR);}
            }
        }
        void floor(int x,int y,int z,int dx,int dz){
            for(int k=-1;k<=1;k++){
                int px=x+k*dz,pz=z-k*dx;
                put(px,y,pz,k==0?DECK:BRICK);
                for(int v=1;v<=3;v++)clear(px,y+v,pz);
            }
            for(int k:new int[]{-2,2}){int px=x+k*dz,pz=z-k*dx;put(px,y,pz,BRICK);put(px,y+1,pz,RAILING);}
        }
        void landing(int x,int y,int z){
            for(int u=-2;u<=2;u++)for(int v=-2;v<=2;v++){
                put(x+u,y,z+v,BRICK);
                for(int k=1;k<=3;k++)clear(x+u,y+k,z+v);
            }
        }
        void ladder(int x,int z,int low,int high){
            // Ladders are backed by continuous masonry, with periodic intermediate landings.
            for(int y=low;y<=high+1;y++){
                put(x+1,y,z,PILLAR);
                if(y>low)put(x,y,z,Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING,Direction.WEST));
                if(y>low&&y<high&&Math.floorMod(y-low,12)==0){
                    for(int u=-3;u<=-1;u++)for(int v=-2;v<=2;v++)put(x+u,y,z+v,BRICK);
                }
            }
            // Top and bottom landings allow access from the west; no floor through ladder.
            for(int y:new int[]{low,high})for(int u=-3;u<=-1;u++)for(int v=-2;v<=2;v++)put(x+u,y,z+v,BRICK);
        }
        void link(Node a,Node b){
            int ax=a.center.getX(),ay=a.center.getY(),az=a.center.getZ();
            int bx=b.center.getX(),by=b.center.getY(),bz=b.center.getZ();
            // Route from the open side of each platform, avoiding residential/workshop interiors.
            int ae=az+a.rz+2,be=bz+b.rz+2;
            int mx=(ax+bx)/2,mz=(ae+be)/2;
            // Use a vertical backed climb if the height change is too steep for a short stair.
            // This keeps routes character-scale without building a giant enclosing structure.
            walkway(new BlockPos(ax,ay,az+a.rz-1),new BlockPos(ax,ay,ae));
            walkway(new BlockPos(bx,by,bz+b.rz-1),new BlockPos(bx,by,be));
            walkway(new BlockPos(ax,ay,ae),new BlockPos(mx,ay,ae));
            walkway(new BlockPos(mx,ay,ae),new BlockPos(mx,ay,mz));
            walkway(new BlockPos(bx,by,be),new BlockPos(mx-3,by,be));
            walkway(new BlockPos(mx-3,by,be),new BlockPos(mx-3,by,mz));
            landing(mx-3,by,mz);landing(mx-3,ay,mz);
            walkway(new BlockPos(mx,ay,mz),new BlockPos(mx-3,ay,mz));
            if(ay!=by){
                ladder(mx,mz,Math.min(ay,by),Math.max(ay,by));
                clear(mx,Math.max(ay,by),mz);
            }else walkway(new BlockPos(mx,ay,mz),new BlockPos(mx-3,by,mz));
        }
    }
    public static Model create(EndPlan.Whale w){
        var nodes=nodes(w);var b=new Builder();
        for(var n:nodes){b.deck(n);b.details(n,w.salt());}
        for(int i=1;i<7;i++)b.link(nodes.get(i-1),nodes.get(i));
        for(int i=7;i<nodes.size();i++)b.link(nodes.get(i-6),nodes.get(i));
        var chunks=new HashMap<Long,List<Voxel>>();
        for(var e:b.blocks.entrySet()){
            var p=e.getKey();chunks.computeIfAbsent(key(p.getX()>>4,p.getZ()>>4),ignored->new ArrayList<>()).add(new Voxel(p,e.getValue()));
        }
        chunks.replaceAll((k,v)->List.copyOf(v));
        return new Model(nodes,Map.copyOf(chunks),bounds(w));
    }
}
