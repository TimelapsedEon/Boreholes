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
    public record Shaft(int x,int z,int low,int high){}
    public record Model(List<Node> nodes,Map<Long,List<Voxel>> chunks,Bounds bounds,
                        Map<BlockPos,BlockState> blocks,List<Shaft> shafts,List<BlockPos> access,Set<BlockPos> walk){
        public List<Voxel> voxels(int cx,int cz){return chunks.getOrDefault(key(cx,cz),List.of());}
        public boolean occupies(BlockPos p){return blocks.containsKey(p);}
        public BlockState state(BlockPos p){return blocks.getOrDefault(p,Blocks.AIR.defaultBlockState());}
        public boolean rung(BlockPos p){return state(p).is(Blocks.LADDER);}
        public boolean foot(BlockPos p){
            return (state(p).isAir()||rung(p))&&(state(p.above()).isAir()||rung(p.above()))
                &&(rung(p)||!state(p.below()).isAir()&&!rung(p.below())&&!state(p.below()).is(RAILING.getBlock()));
        }
        /** Conservative discrete reachability through reserved paths and continuous ladders. */
        public Set<BlockPos> reachable(){
            var seen=new HashSet<BlockPos>();var q=new ArrayDeque<BlockPos>();
            if(access.isEmpty()||!foot(access.get(0)))return Set.of();
            q.add(access.get(0));seen.add(access.get(0));
            while(!q.isEmpty()){
                var a=q.remove();
                for(var dir:Direction.Plane.HORIZONTAL){
                    var b=a.relative(dir);
                    if(foot(b)&&seen.add(b))q.add(b);
                }
                if(rung(a))for(var b:List.of(a.above(),a.below()))
                    if(rung(b)&&foot(b)&&seen.add(b))q.add(b);
            }
            return Set.copyOf(seen);
        }
    }
    private static long key(int x,int z){return ((long)x<<32)|(z&0xffffffffL);}
    private static BlockPos pos(EndPlan.V p){return new BlockPos((int)Math.floor(p.x()),(int)Math.floor(p.y()),(int)Math.floor(p.z()));}
    private static final BlockState DECK=Blocks.PURPUR_BLOCK.defaultBlockState(), BRICK=Blocks.END_STONE_BRICKS.defaultBlockState(),
        PILLAR=Blocks.PURPUR_PILLAR.defaultBlockState(), DARK=Blocks.OBSIDIAN.defaultBlockState(),
        ROD=Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING,Direction.UP),
        RAILING=Blocks.END_STONE_BRICK_WALL.defaultBlockState();
    private static BlockPos level(BlockPos p,EndPlan.Whale w){
        return new BlockPos(p.getX(),w.y()+6*(int)Math.round((p.getY()-w.y())/6.0),p.getZ());
    }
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
            var c=level(pos(q.add(new EndPlan.V(0,-4,0))),w);
            out.add(new Node(c,pos(anchor),i==2?13:6+r.nextInt(3),i==2?10:6+r.nextInt(3),roles[i]));
        }
        for(int i=0;i<3;i++){
            double t=.22+i*.13;
            int s=i==1?-sign:sign;
            double across=s*(i==2?47:36)*w.scale();
            var anchor=w.anatomy(t,across,-23*w.scale(),0);
            var q=w.anatomy(t,across+s*12,-23*w.scale(),0);
            out.add(new Node(level(pos(q.add(new EndPlan.V(0,-3,0))),w),pos(anchor),6+r.nextInt(3),6, i==2?Role.FLIPPER:Role.RIB));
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
            x0=Math.min(x0,p.getX()-n.rx()-18);x1=Math.max(x1,p.getX()+n.rx()+18);
            z0=Math.min(z0,p.getZ()-n.rz()-18);z1=Math.max(z1,p.getZ()+n.rz()+18);
            y0=Math.min(y0,p.getY()-12);y1=Math.max(y1,p.getY()+16);
        }
        return new Bounds((int)Math.floor(x0),(int)Math.floor(y0),(int)Math.floor(z0),(int)Math.ceil(x1),(int)Math.ceil(y1),(int)Math.ceil(z1));
    }
    private static final class Builder{
        final Map<BlockPos,BlockState> blocks=new LinkedHashMap<>();
        final Set<BlockPos> walk=new LinkedHashSet<>(), deckFloors=new HashSet<>();
        final Set<BlockPos> cityFloors=new LinkedHashSet<>();
        final List<HarvestCityStyle.Room> cityRooms=new ArrayList<>();
        final Map<HarvestCityStyle.Room,Role> roomRoles=new LinkedHashMap<>();
        final Map<HarvestCityStyle.Room,Node> roomOwners=new LinkedHashMap<>();
        boolean city;
        final List<Shaft> shafts=new ArrayList<>();
        final List<BlockPos> access=new ArrayList<>();
        final Map<BlockPos,BlockState> reserved=new LinkedHashMap<>();
        static final BlockState AIR=Blocks.AIR.defaultBlockState();
        void reserve(BlockPos p,BlockState state){reserved.put(p,state);}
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
                boolean edge=Math.abs(u)==n.rx||Math.abs(v)==n.rz;
                put(x+u,y,z+v,(edge||Math.floorMod(u,5)==0)?BRICK:DECK);
                deckFloors.add(new BlockPos(x+u,y,z+v));
                if(edge||Math.floorMod(u,4)==0||Math.floorMod(v,4)==0)put(x+u,y-1,z+v,edge?PILLAR:BRICK);
                if(edge||Math.floorMod(u,5)==0&&Math.floorMod(v,3)==0)put(x+u,y-2,z+v,PILLAR);
                if(edge){
                    put(x+u,y+1,z+v,RAILING);
                    if(Math.floorMod(u+v,5)==0){
                        put(x+u,y-3,z+v,BRICK);
                        put(x+u,y-4,z+v,Blocks.PURPUR_SLAB.defaultBlockState());
                    }
                }
            }
            // Local cantilevers connect to the anatomy instead of hanging from an external tower.
            for(int side:new int[]{-1,1}){
                var a=new BlockPos(x+side*(n.rx-2),y-1,z);
                var b=new BlockPos(x+side*(n.rx-2),y-5,z);
                beam(a,b,PILLAR);beam(b,n.anchor,DARK);
                beam(a.offset(0,0,2),b.offset(0,0,2),PILLAR);
                beam(b.offset(0,0,2),n.anchor,PILLAR);
                beam(a.offset(0,0,-2),b.offset(0,0,-2),PILLAR);
                beam(b.offset(0,0,-2),n.anchor,PILLAR);
            }
            for(int u:new int[]{-n.rx+2,n.rx-2})for(int v:new int[]{-n.rz+2,n.rz-2}){
                put(x+u,y+1,z+v,PILLAR);put(x+u,y+2,z+v,ROD);
            }
        }
        void cityNode(Node n){
            int x=n.center.getX(),y=n.center.getY(),z=n.center.getZ();
            // Keep the routing exclusion footprint used by the proven graph, but
            // do not build the old rectangular deck. The actual floor comes from
            // native room templates and small purpose-built balconies.
            for(int u=-n.rx;u<=n.rx;u++)for(int v=-n.rz;v<=n.rz;v++){
                if(Math.abs(u)==n.rx&&Math.abs(v)==n.rz)continue;
                deckFloors.add(new BlockPos(x+u,y,z+v));
            }
            if(n.role==Role.CAMP){
                addCityRoom(n,n.center.offset(-6,0,-3),"base_floor","base_roof",Role.CAMP);
                addCityRoom(n,n.center.offset(6,0,-3),"base_floor","base_roof",Role.SPINE);
            }else{
                String name=n.role==Role.SKULL?"third_floor_1":
                    n.role==Role.RIB||n.role==Role.SPINE?"second_floor_1":"base_floor";
                String roof=name.startsWith("third")?"third_roof":name.startsWith("second")?"second_roof":"base_roof";
                addCityRoom(n,n.center.offset(0,0,-2),name,roof,n.role);
            }
            // A three-wide working balcony on the bone-facing side, and the
            // loading apron in front of each native building. No surrounding lawn.
            int width=n.role==Role.CAMP?11:n.role==Role.SKULL?8:5;
            for(int u=-width;u<=width;u++)for(int v=n.rz-3;v<=n.rz;v++)
                cityFloor(new BlockPos(x+u,y,z+v));
            int side=n.anchor.getX()<x?-1:1;
            for(int u=side*(n.rx-3);Math.abs(u)<=n.rx+2;u+=side)
                for(int v=-3;v<=2;v++)cityFloor(new BlockPos(x+u,y,z+v));
            // Structural anchor trusses follow the fossil, using native purpur
            // pillar masonry and obsidian anchors rather than a flat lawn deck.
            for(int k:new int[]{-2,2}){
                var a=new BlockPos(x+side*(n.rx-2),y-2,z+k);
                var b=a.below(4);beam(a,b,PILLAR);beam(b,n.anchor,DARK);
            }
        }
        void cityFloor(BlockPos p){
            cityFloors.add(p);
            var existing=blocks.getOrDefault(p,AIR);
            if(!existing.is(Blocks.END_STONE_BRICKS)&&!existing.is(Blocks.PURPUR_BLOCK)&&!existing.is(Blocks.PURPUR_PILLAR))put(p,DECK);
            if(blocks.getOrDefault(p.below(),AIR).isAir())put(p.below(),BRICK);
        }
        void addCityRoom(Node node,BlockPos c,String name,String roof,Role role){
            var room=HarvestCityStyle.room(blocks,cityFloors,c,name,roof);
            cityRooms.add(room);roomRoles.put(room,role);roomOwners.put(room,node);
            HarvestCityStyle.entrance(blocks,room);
        }
        void cityConnections(List<Node> nodes){
            // Connect native rooms to their existing platform gates. Both rooms
            // in the main camp get a branch from the broad loading apron.
            for(var room:cityRooms){
                Node node=roomOwners.get(room);
                var gate=gate(node);
                var join=new BlockPos(room.center().getX(),room.floor(),gate.getZ());
                strip(walk,gate,join);strip(walk,join,room.center());
                access.add(room.center().above());
            }
            // Drop the virtual exclusion footprint now that shafts are selected.
            deckFloors.clear();deckFloors.addAll(cityFloors);
            HarvestCityStyle.bridges(blocks,walk,cityFloors);
            for(var shaft:shafts)HarvestCityStyle.tower(blocks,shaft,cityFloors);
            for(var floor:cityFloors){
                if(!walk.contains(floor)&&blocks.getOrDefault(floor.above(),AIR).isAir()){
                    boolean edge=false;
                    for(var dir:Direction.Plane.HORIZONTAL)if(!cityFloors.contains(floor.relative(dir))&&!walk.contains(floor.relative(dir)))edge=true;
                    if(edge&&cityRooms.stream().noneMatch(r->r.floor()==floor.getY()&&r.containsXZ(floor)))put(floor.above(),RAILING);
                }
            }
        }
        void cityFurnishings(List<Node> nodes){
            // Actual imported rooms supply the walls/windows/roof. Furnish
            // available interior corners after circulation so passage air wins.
            for(var room:cityRooms){
                Role role=roomRoles.get(room);
                var items=role==Role.CAMP?List.of(Blocks.WHITE_WOOL,Blocks.PURPLE_WOOL,Blocks.PURPLE_WOOL,Blocks.BARREL,Blocks.ENDER_CHEST,Blocks.CHEST):
                    role==Role.SKULL?List.of(Blocks.CHEST,Blocks.ANVIL,Blocks.BARREL,Blocks.OBSIDIAN,Blocks.CRAFTING_TABLE):
                    role==Role.SPINE?List.of(Blocks.SMITHING_TABLE,Blocks.FURNACE,Blocks.BARREL,Blocks.ANVIL):
                    List.of(Blocks.CRAFTING_TABLE,Blocks.BARREL,Blocks.OBSIDIAN,Blocks.HOPPER);
                for(var item:items){
                    boolean placed=false;
                    for(int v=1;v<room.depth()-1&&!placed;v++)for(int u=1;u<room.width()-1&&!placed;u++){
                        var p=new BlockPos(room.origin().getX()+u,room.floor(),room.origin().getZ()+v);
                        if(furnishable(p)&&approach(p)){put(p.above(),item.defaultBlockState());placed=true;}
                    }
                }
            }
            // Extraction balconies retain compact hoists and cargo storage,
            // but they are subordinate to the native buildings.
            for(var n:nodes){
                if(n.role!=Role.SKULL&&n.role!=Role.TAIL&&n.role!=Role.RIB)continue;
                int side=n.anchor.getX()<n.center.getX()?-1:1;
                var p=n.center.offset(side*n.rx,0,0);
                if(!furnishable(p))continue;
                for(int k=1;k<=4;k++){
                    var q=p.above(k);if(!reserved.containsKey(q))put(q,PILLAR);
                }
                for(int k=1;k<=2;k++){
                    var q=p.offset(-side*k,4,0);if(!reserved.containsKey(q))put(q,PILLAR);
                }
                var q=p.offset(-side*2,3,0);
                if(!reserved.containsKey(q)&&blocks.getOrDefault(q,AIR).isAir())put(q,Blocks.CHAIN.defaultBlockState());
            }
            essentialFurnishings(nodes);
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
                put(x+10,y+1,z+4,Blocks.ENDER_CHEST.defaultBlockState());
                put(x+8,y+1,z+4,Blocks.CHEST.defaultBlockState());
                put(x+10,y+1,z+5,Blocks.BARREL.defaultBlockState());
                put(x+10,y+2,z+5,Blocks.BARREL.defaultBlockState());
                for(int v=-7;v<=-1;v+=3){put(x-12,y+1,z+v,PILLAR);put(x-12,y+2,z+v,ROD);}
                for(int u=-10;u<=10;u+=5)put(x+u,y+3,z-9,Blocks.IRON_BARS.defaultBlockState());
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
                // Role-specific clutter, shelter and work surfaces, not identical empty decks.
                var random=new Random(salt^n.role.ordinal()*0x4151L^n.center.asLong());
                if(n.role==Role.SKULL)put(x-n.rx+2,y+1,z+1,Blocks.CHEST.defaultBlockState());
                if(n.role==Role.SPINE||n.role==Role.RIB){
                    for(int u=-n.rx+1;u<=-n.rx+4;u++){
                        put(x+u,y+1,z-1,Blocks.BARREL.defaultBlockState());
                        if(random.nextBoolean())put(x+u,y+2,z-1,Blocks.BARREL.defaultBlockState());
                        put(x+u,y+4,z-2,Blocks.PURPUR_SLAB.defaultBlockState());
                        put(x+u,y+4,z-1,DECK);
                        put(x+u,y+4,z,Blocks.PURPUR_SLAB.defaultBlockState());
                    }
                    for(int u:new int[]{-n.rx+1,-n.rx+4})for(int k=1;k<=3;k++)put(x+u,y+k,z-2,PILLAR);
                    put(x-n.rx+2,y+3,z-1,Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING,Direction.DOWN));
                }else{
                    put(x-n.rx+2,y+1,z+2,Blocks.SMITHING_TABLE.defaultBlockState());
                    put(x-n.rx+2,y+2,z+2,Blocks.IRON_BARS.defaultBlockState());
                    put(x-n.rx+3,y+1,z+2,Blocks.BARREL.defaultBlockState());
                }
                for(int v=-n.rz+2;v<=-2;v+=3){
                    put(x+n.rx-1,y+1,z+v,PILLAR);
                    put(x+n.rx-1,y+2,z+v,Blocks.IRON_BARS.defaultBlockState());
                }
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
        // A route is a union of floor voxels. Rails, headroom and shafts are resolved
        // in separate passes, so orthogonal joins cannot leave internal walls.
        static void strip(Set<BlockPos> out,BlockPos a,BlockPos b){
            int dx=Integer.compare(b.getX(),a.getX()),dz=Integer.compare(b.getZ(),a.getZ());
            int steps=Math.abs(b.getX()-a.getX())+Math.abs(b.getZ()-a.getZ());
            if(a.getY()!=b.getY()||dx!=0&&dz!=0)throw new IllegalArgumentException("non-cardinal route");
            for(int i=0;i<=steps;i++){
                var p=a.offset(dx*i,0,dz*i);
                for(int u=-1;u<=1;u++)for(int v=-1;v<=1;v++)out.add(p.offset(u,0,v));
            }
        }
        static void elbow(Set<BlockPos> out,BlockPos a,BlockPos b,boolean xFirst){
            var mid=xFirst?new BlockPos(b.getX(),a.getY(),a.getZ()):new BlockPos(a.getX(),a.getY(),b.getZ());
            strip(out,a,mid);strip(out,mid,b);
        }
        static BlockPos gate(Node n){return n.center.offset(0,0,n.rz-2);}
        void landing(Set<BlockPos> out,int x,int y,int z){
            for(int u=-3;u<=-1;u++)for(int v=-1;v<=1;v++)out.add(new BlockPos(x+u,y,z+v));
        }
        Set<BlockPos> shaftProtected(Shaft s){
            var out=new HashSet<BlockPos>();
            for(int y=s.low;y<=s.high+2;y++){
                out.add(new BlockPos(s.x,y,s.z));out.add(new BlockPos(s.x+1,y,s.z));
            }
            return out;
        }
        boolean clearShaft(Shaft s){
            // Do not cut through another deck or route, including its headroom.
            for(int y=s.low-3;y<=s.high+2;y++)for(int dx=0;dx<=1;dx++){
                var q=new BlockPos(s.x+dx,y,s.z);
                if(walk.contains(q)||deckFloors.contains(q))return false;
            }
            for(var old:shafts){
                if(s.high+2<old.low||old.high+2<s.low)continue;
                if(Math.abs(s.x-old.x)<=5&&Math.abs(s.z-old.z)<=4)return false;
            }
            return true;
        }
        boolean blocked(BlockPos p,Shaft extra){
            for(var s:shafts)if(blockedBy(p,s))return true;
            return extra!=null&&blockedBy(p,extra);
        }
        boolean blockedBy(BlockPos p,Shaft s){
            // Centerline must have room for its 3x3 deck/headroom.
            return p.getY()<=s.high+2&&p.getY()+3>=s.low
                &&p.getX()>=s.x-1&&p.getX()<=s.x+2&&Math.abs(p.getZ()-s.z)<=1;
        }
        boolean route(Set<BlockPos> out,BlockPos a,BlockPos b,Shaft extra){
            // First try both elbows. Test every centerline cell, not the surrounding
            // decorative edge, so the 3-wide passage never crosses a shaft column.
            for(boolean xFirst:new boolean[]{true,false}){
                var mid=xFirst?new BlockPos(b.getX(),a.getY(),a.getZ()):new BlockPos(a.getX(),a.getY(),b.getZ());
                if(lineClear(a,mid,extra)&&lineClear(mid,b,extra)){
                    strip(out,a,mid);strip(out,mid,b);return true;
                }
            }
            int lx=Math.min(a.getX(),b.getX())-10,hx=Math.max(a.getX(),b.getX())+10;
            int lz=Math.min(a.getZ(),b.getZ())-10,hz=Math.max(a.getZ(),b.getZ())+10;
            var open=new PriorityQueue<BlockPos>(Comparator.comparingInt(q->Math.abs(q.getX()-b.getX())+Math.abs(q.getZ()-b.getZ())));
            var parent=new HashMap<BlockPos,BlockPos>();
            if(blocked(a,extra)||blocked(b,extra))return false;
            open.add(a);parent.put(a,a);
            while(!open.isEmpty()){
                var q=open.remove();
                if(q.equals(b)){
                    while(!q.equals(a)){
                        for(int u=-1;u<=1;u++)for(int v=-1;v<=1;v++)out.add(q.offset(u,0,v));
                        q=parent.get(q);
                    }
                    for(int u=-1;u<=1;u++)for(int v=-1;v<=1;v++)out.add(a.offset(u,0,v));
                    return true;
                }
                for(var dir:Direction.Plane.HORIZONTAL){
                    var n=q.relative(dir);
                    if(n.getX()<lx||n.getX()>hx||n.getZ()<lz||n.getZ()>hz||parent.containsKey(n)||blocked(n,extra))continue;
                    parent.put(n,q);open.add(n);
                }
            }
            return false;
        }
        boolean lineClear(BlockPos a,BlockPos b,Shaft extra){
            int dx=Integer.compare(b.getX(),a.getX()),dz=Integer.compare(b.getZ(),a.getZ());
            int steps=Math.abs(b.getX()-a.getX())+Math.abs(b.getZ()-a.getZ());
            for(int i=0;i<=steps;i++)if(blocked(a.offset(dx*i,0,dz*i),extra))return false;
            return true;
        }
        void link(Node a,Node b){
            var ga=gate(a);var gb=gate(b);int ay=ga.getY(),by=gb.getY();
            if(ay==by){
                var trial=new LinkedHashSet<BlockPos>();
                if(route(trial,ga,gb,null))walk.addAll(trial);
                return;
            }
            int mx=Math.floorDiv(ga.getX()+gb.getX(),2),mz=Math.floorDiv(ga.getZ()+gb.getZ(),2);
            for(int off:new int[]{0,5,-5,10,-10,14,-14})
                for(int oz:new int[]{0,5,-5,10,-10,14,-14}){
                    int x=mx+off,z=mz+oz;
                    var s=new Shaft(x,z,Math.min(ay,by),Math.max(ay,by));
                    if(!clearShaft(s))continue;
                    var trial=new LinkedHashSet<BlockPos>();
                    if(!route(trial,ga,new BlockPos(x-2,ay,z),s))continue;
                    if(!route(trial,gb,new BlockPos(x-2,by,z),s))continue;
                    landing(trial,x,ay,z);landing(trial,x,by,z);
                    for(int y=s.low+12;y<s.high;y+=12)landing(trial,x,y,z);
                    boolean clash=false;
                    for(var old:shafts){
                        for(var q:shaftProtected(old))if(trial.contains(q)){clash=true;break;}
                        if(clash)break;
                    }
                    if(clash)continue;
                    walk.addAll(trial);shafts.add(s);return;
                }
        }
        void circulation(){
            for(var nAccess:access){
                // Access points are one block above the deck. Keep the gate passage clear.
                var q=nAccess.below();
                for(int u=-1;u<=1;u++)for(int v=-1;v<=1;v++)walk.add(q.offset(u,0,v));
            }
            // Intermediate rest platforms were reserved during route selection.
            for(var s:shafts)walk.removeIf(shaftProtected(s)::contains);
            var allFloors=new HashSet<>(deckFloors);allFloors.addAll(walk);
            for(var q:walk){
                var existing=blocks.getOrDefault(q,AIR);
                reserve(q,city&&(existing.is(Blocks.END_STONE_BRICKS)||existing.is(Blocks.PURPUR_BLOCK)||existing.is(Blocks.PURPUR_PILLAR))?existing:DECK);
                for(int k=1;k<=3;k++)reserve(q.above(k),AIR);
                if(!city||blocks.getOrDefault(q.below(),AIR).isAir())put(q.below(),BRICK);
                // Trusses and lamps at intervals, outside the reserved air corridor.
                if(Math.floorMod(q.getX()+q.getZ(),7)==0)put(q.below(2),PILLAR);
            }
            for(var q:walk)for(var dir:Direction.Plane.HORIZONTAL){
                var edge=q.relative(dir);
                if(allFloors.contains(edge))continue;
                if(city){
                    // Native bridge walls and city room façades survive unless
                    // they are actually inside a reserved passage.
                    if(blocks.getOrDefault(edge,AIR).isAir())put(edge,BRICK);
                    if(blocks.getOrDefault(edge.above(),AIR).isAir())put(edge.above(),RAILING);
                    if(blocks.getOrDefault(edge.below(),AIR).isAir())put(edge.below(),PILLAR);
                }else {put(edge,BRICK);put(edge.above(),RAILING);put(edge.below(),PILLAR);}
                if(Math.floorMod(edge.getX()+edge.getZ(),7)==0){
                    if(!city||blocks.getOrDefault(edge.below(2),AIR).isAir())put(edge.below(2),BRICK);
                    if(!city){put(edge.above(2),PILLAR);put(edge.above(3),ROD);}
                }
            }
            // Final shaft pass: ladder at EVERY Y, including the high floor and the
            // top exit rung. Landing floors are alongside the opening, never through it.
            for(var s:shafts){
                for(int y=s.low;y<=s.high+2;y++){
                    var q=new BlockPos(s.x,y,s.z);
                    reserve(q.east(),PILLAR);
                    reserve(q,y==s.low||y==s.high+2?AIR:Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING,Direction.WEST));
                    // On the west the player can step straight onto the landing.
                    if(y>s.low&&!walk.contains(q.west())&&!deckFloors.contains(q.west()))reserve(q.west(),AIR);
                    for(int side:new int[]{-2,2}){
                        var post=q.offset(1,0,side);
                        put(post,PILLAR);
                        if(Math.floorMod(y-s.low,8)==0){
                            put(q.offset(1,0,side/2),BRICK);
                            put(post.offset(-1,0,0),BRICK);
                        }
                    }
                    if(Math.floorMod(y-s.low,12)==1)put(q.offset(1,0,1),ROD);
                }
                for(int y:new int[]{s.low,s.high}){
                    var q=new BlockPos(s.x-1,y,s.z);
                    reserve(q,BRICK);
                    for(int d=1;d<=3;d++)reserve(q.above(d),AIR);
                }
            }
            // Clear old railings at every union join; explicit AIR remains in model
            // and is also the mask for bone excavation.
            blocks.putAll(reserved);
        }
        boolean furnishable(BlockPos floor){
            var q=floor.above();
            if(!deckFloors.contains(floor)||walk.contains(floor)||reserved.containsKey(floor)||reserved.containsKey(q)||reserved.containsKey(q.above()))return false;
            var lower=blocks.getOrDefault(floor,AIR);
            if(!lower.is(Blocks.PURPUR_BLOCK)&&!lower.is(Blocks.END_STONE_BRICKS))return false;
            var state=blocks.getOrDefault(q,AIR);
            // Can relocate incidental crates, but never replace a wall, support,
            // already placed loot or a bedroll.
            if(!state.isAir()&&!state.is(Blocks.BARREL)&&!state.is(Blocks.CRAFTING_TABLE))return false;
            return blocks.getOrDefault(q.above(),AIR).isAir();
        }
        boolean approach(BlockPos floor){
            for(var dir:Direction.Plane.HORIZONTAL){
                var p=floor.relative(dir);
                if(!deckFloors.contains(p)&&!walk.contains(p))continue;
                if(!blocks.getOrDefault(p,AIR).isAir()&&blocks.getOrDefault(p.above(),AIR).isAir()
                    &&blocks.getOrDefault(p.above(2),AIR).isAir())return true;
            }
            return false;
        }
        boolean furnish(Node n,BlockState state){
            int x=n.center.getX(),y=n.center.getY(),z=n.center.getZ();
            // Search from side toward center, keeping the gate and protected route free.
            for(int v=-n.rz+1;v<=n.rz-1;v++)for(int u=-n.rx+1;u<=n.rx-1;u++){
                var p=new BlockPos(x+u,y,z+v);
                if(furnishable(p)&&approach(p)){put(p.above(),state);return true;}
            }
            return false;
        }
        long count(net.minecraft.world.level.block.Block block){
            return blocks.values().stream().filter(s->s.is(block)).count();
        }
        void ensure(List<Node> nodes,BlockState state,int wanted,int preferred){
            var block=state.getBlock();
            for(int i=0;i<nodes.size()&&count(block)<wanted;i++){
                var n=nodes.get((preferred+i)%nodes.size());
                while(count(block)<wanted&&furnish(n,state)){}
            }
        }
        boolean railRun(Node n){
            // Five supported blocks, with a powered central rail; both ends
            // remain open. Use either orientation according to available deck area.
            for(boolean east:new boolean[]{true,false}){
                int dx=east?1:0,dz=east?0:1;
                for(int u=-n.rx+1;u<=n.rx-1;u++)for(int v=-n.rz+1;v<=n.rz-1;v++){
                    var p=n.center.offset(u,0,v);
                    boolean free=true;
                    for(int i=0;i<5;i++)if(!furnishable(p.offset(i*dx,0,i*dz))){free=false;break;}
                    if(!free)continue;
                    var shape=east?RailShape.EAST_WEST:RailShape.NORTH_SOUTH;
                    for(int i=0;i<5;i++){
                        var q=p.offset(i*dx,0,i*dz);
                        if(i==2)put(q,Blocks.REDSTONE_BLOCK.defaultBlockState());
                        put(q.above(),i==2?
                            Blocks.POWERED_RAIL.defaultBlockState().setValue(PoweredRailBlock.SHAPE,shape).setValue(PoweredRailBlock.POWERED,true):
                            Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE,shape));
                    }
                    return true;
                }
            }
            return false;
        }
        void essentialFurnishings(List<Node> nodes){
            // Recover furnishings lost to route precedence without undoing that
            // precedence. Reuse spare interior space; never place in reserved air.
            ensure(nodes,Blocks.ENDER_CHEST.defaultBlockState(),1,2);
            ensure(nodes,Blocks.CHEST.defaultBlockState(),2,2);
            ensure(nodes,Blocks.PURPLE_WOOL.defaultBlockState(),2,2);
            ensure(nodes,Blocks.SMITHING_TABLE.defaultBlockState(),1,2);
            if(count(Blocks.RAIL)<4||count(Blocks.POWERED_RAIL)<1)
                for(var n:nodes)if(railRun(n))break;
        }
    }
    public static Model create(EndPlan.Whale w){return create(w,true);}
    // Baseline retained for deterministic comparison with pre-city architecture.
    public static Model create(EndPlan.Whale w,boolean cityStyle){
        var nodes=nodes(w);var b=new Builder();
        b.city=cityStyle;
        for(var n:nodes){
            if(cityStyle)b.cityNode(n);else{b.deck(n);b.details(n,w.salt());}
            b.access.add(Builder.gate(n).above());
        }
        for(int i=1;i<7;i++)b.link(nodes.get(i-1),nodes.get(i));
        for(int i=7;i<nodes.size();i++)b.link(nodes.get(i-6),nodes.get(i));
        if(cityStyle)b.cityConnections(nodes);
        b.circulation();
        if(cityStyle)b.cityFurnishings(nodes);else b.essentialFurnishings(nodes);
        var chunks=new HashMap<Long,List<Voxel>>();
        for(var e:b.blocks.entrySet()){
            var p=e.getKey();chunks.computeIfAbsent(key(p.getX()>>4,p.getZ()>>4),ignored->new ArrayList<>()).add(new Voxel(p,e.getValue()));
        }
        chunks.replaceAll((k,v)->List.copyOf(v));
        var base=bounds(w);
        int x0=base.minX,y0=base.minY,z0=base.minZ,x1=base.maxX,y1=base.maxY,z1=base.maxZ;
        for(var q:b.blocks.keySet()){
            x0=Math.min(x0,q.getX());x1=Math.max(x1,q.getX());y0=Math.min(y0,q.getY());y1=Math.max(y1,q.getY());
            z0=Math.min(z0,q.getZ());z1=Math.max(z1,q.getZ());
        }
        return new Model(nodes,Map.copyOf(chunks),new Bounds(x0,y0,z0,x1,y1,z1),
            Map.copyOf(b.blocks),List.copyOf(b.shafts),List.copyOf(b.access),Set.copyOf(b.walk));
    }
}
