package com.timelapsedeon.boreholes.worldgen.end;

import java.io.IOException;
import java.io.InputStream;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;

/** Read the installed game's vanilla End City NBT, not copied assets in this mod.
 * Borrow only structural block states; ignore entities, loot, markers and air.
 * The anatomy-driven camp remains the authority for circulation and furnishings. */
public final class HarvestCityStyle {
    private HarvestCityStyle(){}
    public record Part(int width,int height,int depth,List<HarvestSite.Voxel> blocks){}
    private static final List<String> NAMES=List.of("base_floor","base_roof","second_floor_1","second_roof","third_floor_1","third_roof","bridge_piece","bridge_end","tower_base","tower_piece","tower_top");
    private static final class Library {
        static final Map<String,Part> PARTS=load();
    }
    public static Map<String,Part> parts(){return Library.PARTS;}
    private static boolean architecture(BlockState s){
        return s.is(Blocks.PURPUR_BLOCK)||s.is(Blocks.PURPUR_PILLAR)||s.is(Blocks.PURPUR_STAIRS)
            ||s.is(Blocks.PURPUR_SLAB)||s.is(Blocks.END_STONE_BRICKS)||s.is(Blocks.MAGENTA_STAINED_GLASS)
            ||s.is(Blocks.MAGENTA_STAINED_GLASS_PANE)||s.is(Blocks.END_ROD);
    }
    private static Map<String,Part> load(){
        var result=new LinkedHashMap<String,Part>();
        try(var pack=ServerPacksSource.createVanillaPackSource()){
            for(String name:NAMES){
                var id=ResourceLocation.withDefaultNamespace("structure/end_city/"+name+".nbt");
                var resource=pack.getResource(PackType.SERVER_DATA,id);
                try(InputStream in=resource==null?
                    net.minecraft.world.level.block.Blocks.class.getResourceAsStream("/data/minecraft/structure/end_city/"+name+".nbt"):resource.get()){
                    if(in==null)throw new IOException("Missing vanilla End City component "+name);
                    var nbt=NbtIo.readCompressed(in,NbtAccounter.create(8*1024*1024));
                    var size=nbt.getList("size",Tag.TAG_INT);
                    var palette=nbt.getList("palette",Tag.TAG_COMPOUND);
                    var states=new ArrayList<BlockState>();
                    for(int i=0;i<palette.size();i++)states.add(NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(),palette.getCompound(i)));
                    var blocks=nbt.getList("blocks",Tag.TAG_COMPOUND);
                    var voxels=new ArrayList<HarvestSite.Voxel>();
                    for(int i=0;i<blocks.size();i++){
                        var b=blocks.getCompound(i);var state=states.get(b.getInt("state"));
                        if(!architecture(state))continue;
                        var p=b.getList("pos",Tag.TAG_INT);
                        voxels.add(new HarvestSite.Voxel(new BlockPos(p.getInt(0),p.getInt(1),p.getInt(2)),state));
                    }
                    if(voxels.isEmpty())throw new IOException("Empty vanilla component "+name);
                    result.put(name,new Part(size.getInt(0),size.getInt(1),size.getInt(2),List.copyOf(voxels)));
                }
            }
        }catch(IOException e){throw new IllegalStateException("Unable to read installed vanilla End City templates",e);}
        return Map.copyOf(result);
    }
    private static final BlockState PURPUR=Blocks.PURPUR_BLOCK.defaultBlockState(), BRICK=Blocks.END_STONE_BRICKS.defaultBlockState(),
        PILLAR=Blocks.PURPUR_PILLAR.defaultBlockState(), AIR=Blocks.AIR.defaultBlockState();
    private static boolean fullFloor(BlockState s){return s.is(Blocks.PURPUR_BLOCK)||s.is(Blocks.END_STONE_BRICKS)||s.is(Blocks.PURPUR_PILLAR);}
    /** Determine the walkable room-floor datum from the actual template.
     * Largest solid interior layer, excluding the upper half of the piece. */
    public static int floorLevel(Part part){
        int best=0,count=-1;
        for(int y=0;y<=part.height()/2;y++){
            int n=0;
            for(var v:part.blocks())if(v.pos().getY()==y&&fullFloor(v.state())
                &&v.pos().getX()>0&&v.pos().getX()<part.width()-1
                &&v.pos().getZ()>0&&v.pos().getZ()<part.depth()-1)n++;
            if(n>count){count=n;best=y;}
        }
        return best;
    }
    public record Room(String name,BlockPos origin,BlockPos center,int floor,int width,int depth,int height) {
        public boolean containsXZ(BlockPos p){
            return p.getX()>=origin.getX()&&p.getX()<origin.getX()+width&&p.getZ()>=origin.getZ()&&p.getZ()<origin.getZ()+depth;
        }
    }
    /** Whole native building module. Only the mining opening and a straight internal
     * aisle are modified later by the circulation layer. Interior void is explicit,
     * preventing the surrounding fossil from filling the room. */
    public static Room room(Map<BlockPos,BlockState> blocks,Set<BlockPos> floors,BlockPos center,String name,String roof){
        var part=parts().get(name);int datum=floorLevel(part);
        var origin=center.offset(-part.width()/2,-datum,-part.depth()/2);
        for(int x=0;x<part.width();x++)for(int z=0;z<part.depth();z++)
            for(int y=0;y<part.height();y++)blocks.put(origin.offset(x,y,z),AIR);
        for(var v:part.blocks())blocks.put(origin.offset(v.pos()),v.state());
        // The imported floor is authoritative. Infill vanilla staircase apertures on
        // this storey only, since mining circulation enters horizontally.
        for(int x=1;x<part.width()-1;x++)for(int z=1;z<part.depth()-1;z++){
            var p=origin.offset(x,datum,z);
            if(!fullFloor(blocks.getOrDefault(p,AIR)))blocks.put(p,PURPUR);
            floors.add(p);
        }
        var cap=parts().get(roof);
        var capOrigin=new BlockPos(center.getX()-cap.width()/2,origin.getY()+part.height()-1,center.getZ()-cap.depth()/2);
        for(var v:cap.blocks())blocks.put(capOrigin.offset(v.pos()),v.state());
        return new Room(name,origin,center,center.getY(),part.width(),part.depth(),part.height());
    }
    /** A native bridge cross-section across a three-wide route. Full segments are
     * assembled one longitudinal slice at a time, including deck and rail profiles. */
    public static void bridges(Map<BlockPos,BlockState> blocks,Set<BlockPos> walk,Set<BlockPos> roomFloors){
        var part=parts().get("bridge_piece");int datum=floorLevel(part);
        for(var q:walk){
            if(roomFloors.contains(q))continue;
            // True centerline cells only. At turns use the union of both axes;
            // the circulation pass removes all internal railings.
            for(boolean alongZ:new boolean[]{true,false}){
                int sx=alongZ?1:0,sz=alongZ?0:1;
                int dx=alongZ?0:1,dz=alongZ?1:0;
                if(!walk.contains(q.offset(sx,0,sz))||!walk.contains(q.offset(-sx,0,-sz))
                    ||!walk.contains(q.offset(dx,0,dz))||!walk.contains(q.offset(-dx,0,-dz)))continue;
                if(walk.contains(q.offset(sx*2,0,sz*2))&&walk.contains(q.offset(-sx*2,0,-sz*2)))continue;
                int phase=Math.floorMod(alongZ?q.getZ():q.getX(),part.depth());
                for(var v:part.blocks()){
                    var p=v.pos();if(p.getZ()!=phase)continue;
                    int across=p.getX()-part.width()/2;
                    var dest=q.offset(sx*across,p.getY()-datum,sz*across);
                    if(roomFloors.contains(new BlockPos(dest.getX(),q.getY(),dest.getZ())))continue;
                    blocks.put(dest,v.state().rotate(alongZ?Rotation.NONE:Rotation.COUNTERCLOCKWISE_90));
                }
            }
        }
    }
    /** Actual base, repeated tower body and crown, fitted to the ladder shaft.
     * All native stair/ladder conflicts are resolved by the final access mask.
     * Keep structural module blocks away from existing rooms and the other shafts. */
    public static void tower(Map<BlockPos,BlockState> blocks,HarvestSite.Shaft shaft,Set<BlockPos> roomFloors){
        var base=parts().get("tower_base");var middle=parts().get("tower_piece");var top=parts().get("tower_top");
        int cx=shaft.x()+1,cz=shaft.z();
        stampTower(blocks,roomFloors,base,cx,shaft.low()-Math.min(2,floorLevel(base)),cz,shaft.high()+2);
        int stride=Math.max(1,middle.height()-1);
        for(int y=shaft.low()+2;y<shaft.high();y+=stride)
            stampTower(blocks,roomFloors,middle,cx,y,cz,shaft.high()+2);
        stampTower(blocks,roomFloors,top,cx,shaft.high()+1,cz,shaft.high()+top.height()+1);
    }
    private static void stampTower(Map<BlockPos,BlockState> blocks,Set<BlockPos> roomFloors,Part part,int x,int y,int z,int ceiling){
        for(var v:part.blocks()){
            var p=v.pos();var q=new BlockPos(x+p.getX()-part.width()/2,y+p.getY(),z+p.getZ()-part.depth()/2);
            if(q.getY()>ceiling)continue;
            boolean room=false;
            for(int dy=-10;dy<=5;dy++)if(roomFloors.contains(q.offset(0,dy,0))){room=true;break;}
            if(!room)blocks.put(q,v.state());
        }
    }
    /** Anchor arch at the room entrance, oriented along the south-facing approach. */
    public static void entrance(Map<BlockPos,BlockState> blocks,Room room){
        var p=parts().get("bridge_end");int datum=floorLevel(p);
        int z=room.origin().getZ()+room.depth()-1;
        // Orient native bridge end so the interior runs into the room.
        for(var v:p.blocks()){
            var q=v.pos();
            var dest=new BlockPos(room.center().getX()+q.getX()-p.width()/2,
                room.floor()+q.getY()-datum,z+q.getZ());
            // The door and floor are deliberately owned by circulation, not the arch.
            if(dest.getY()>=room.floor()-2&&dest.getY()<=room.floor()+5)blocks.put(dest,v.state());
        }
    }
}
