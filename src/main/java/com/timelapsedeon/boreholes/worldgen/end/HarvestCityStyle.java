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
    private static final List<String> NAMES=List.of("base_floor","base_roof","second_roof","bridge_piece","bridge_end","tower_top");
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
    private static boolean masonry(BlockState s){return s.is(Blocks.PURPUR_BLOCK)||s.is(Blocks.END_STONE_BRICKS)||s.is(Blocks.PURPUR_PILLAR);}
    /** The protected set includes every existing reachable foot/head and floor,
     * plus the explicit route/shaft mask. Do not replace furniture or its supports. */
    private static final class Editor {
        final Map<BlockPos,BlockState> blocks;
        final Set<BlockPos> protectedCells;
        final HarvestSite.Bounds bounds;
        Editor(Map<BlockPos,BlockState> blocks,Set<BlockPos> reserved,HarvestSite.Model baseline){
            this.blocks=blocks;bounds=baseline.bounds();protectedCells=new HashSet<>(reserved);
            for(var q:baseline.reachable()){
                protectedCells.add(q);protectedCells.add(q.above());protectedCells.add(q.below());
            }
            for(var e:blocks.entrySet())if(!e.getValue().isAir()&&!masonry(e.getValue())){
                protectedCells.add(e.getKey());protectedCells.add(e.getKey().below());
            }
        }
        boolean put(BlockPos p,BlockState s,boolean replace){
            if(p.getX()<bounds.minX()||p.getX()>bounds.maxX()||p.getY()<bounds.minY()||p.getY()>bounds.maxY()
                ||p.getZ()<bounds.minZ()||p.getZ()>bounds.maxZ()||protectedCells.contains(p))return false;
            var old=blocks.getOrDefault(p,AIR);
            if(!old.isAir()&&(!replace||!masonry(old)))return false;
            blocks.put(p,s);return true;
        }
        void stamp(String name,BlockPos center,Rotation rotation,int low,int high,boolean replace){
            var part=parts().get(name);
            for(var v:part.blocks()){
                var p=v.pos();
                if(p.getY()<low||p.getY()>high)continue;
                int x=p.getX()-part.width()/2,z=p.getZ()-part.depth()/2;
                int tx=x,tz=z;
                switch(rotation){
                    case CLOCKWISE_90 -> {tx=-z;tz=x;}
                    case CLOCKWISE_180 -> {tx=-x;tz=-z;}
                    case COUNTERCLOCKWISE_90 -> {tx=z;tz=-x;}
                    default -> {}
                }
                put(center.offset(tx,p.getY()-low,tz),v.state().rotate(rotation),replace);
            }
        }
        void hut(BlockPos center){
            // Reuse real base-floor facade above the deck. Preserve doors,
            // furniture and usable room air rather than importing entity markers.
            var base=parts().get("base_floor");
            for(var v:base.blocks()){
                var p=v.pos();int x=p.getX()-base.width()/2,z=p.getZ()-base.depth()/2;
                if(p.getY()<1||p.getY()>4)continue;
                if(Math.abs(x)<3&&Math.abs(z)<3)continue;
                if(z>=3&&Math.abs(x)<=1)continue;
                var dest=center.offset(x,p.getY(),z);
                if(!masonry(blocks.getOrDefault(dest,AIR)))continue;
                put(dest,v.state(),true);
            }
            // Existing side openings use the canonical city glazing rather than bars.
            for(int x:new int[]{-4,4})for(int z=-2;z<=2;z++)for(int y=2;y<=3;y++){
                var dest=center.offset(x,y,z);
                if(blocks.getOrDefault(dest,AIR).is(Blocks.IRON_BARS)&&!protectedCells.contains(dest))
                    blocks.put(dest,Blocks.MAGENTA_STAINED_GLASS.defaultBlockState());
            }
            // Full vanilla roof, centered over the existing room.
            stamp("base_roof",center.above(5),Rotation.NONE,0,parts().get("base_roof").height()-1,true);
        }
        void underDeck(HarvestSite.Node n){
            // Tiered End City plinths and inverted stair eaves. Open undersides
            // keep the extraction platform distinct from the whale.
            var c=n.center();
            for(int u=-n.rx()+1;u<=n.rx()-1;u++)for(int side:new int[]{-1,1}){
                int v=side*n.rz();
                var dir=side<0?Direction.SOUTH:Direction.NORTH;
                put(c.offset(u,-1,v),PURPUR,true);
                put(c.offset(u,-2,v),Blocks.PURPUR_STAIRS.defaultBlockState().setValue(StairBlock.FACING,dir).setValue(StairBlock.HALF,Half.TOP),true);
                if(Math.floorMod(u,4)==0){
                    put(c.offset(u,-3,v-side),PILLAR,true);
                    put(c.offset(u,-4,v-side*2),BRICK,false);
                }
            }
            for(int v=-n.rz()+1;v<=n.rz()-1;v++)for(int side:new int[]{-1,1}){
                int u=side*n.rx();
                var dir=side<0?Direction.EAST:Direction.WEST;
                put(c.offset(u,-1,v),PURPUR,true);
                put(c.offset(u,-2,v),Blocks.PURPUR_STAIRS.defaultBlockState().setValue(StairBlock.FACING,dir).setValue(StairBlock.HALF,Half.TOP),true);
                if(Math.floorMod(v,4)==0){
                    put(c.offset(u-side,-3,v),PILLAR,true);
                    put(c.offset(u-side*2,-4,v),BRICK,false);
                }
            }
        }
        void bridgeSkin(Set<BlockPos> walk){
            // Borrow the actual bridge piece's masonry cross-section. Existing
            // protected walking surfaces are not touched. Exterior repeated
            // sections are adapted to arbitrary lengths and right-angle joins.
            var part=parts().get("bridge_piece");
            for(var floor:walk)for(var dir:Direction.Plane.HORIZONTAL){
                var edge=floor.relative(dir);
                if(walk.contains(edge))continue;
                if(!masonry(blocks.getOrDefault(edge,AIR)))continue;
                int phase=Math.floorMod(dir.getAxis()==Direction.Axis.X?edge.getZ():edge.getX(),part.depth());
                for(var v:part.blocks()){
                    var p=v.pos();
                    if(p.getZ()!=phase||p.getX()!=0&&p.getX()!=part.width()-1||p.getY()>1)continue;
                    Rotation r=dir.getAxis()==Direction.Axis.X?Rotation.NONE:Rotation.CLOCKWISE_90;
                    put(edge.below(1+p.getY()),v.state().rotate(r),true);
                }
            }
        }
        void shaftTrim(HarvestSite.Shaft s){
            // End City tower proportions applied around, never inside, a continuous ladder.
            for(int y=s.low();y<=s.high();y++){
                for(int z:new int[]{-2,2}){
                    put(new BlockPos(s.x()+2,y,s.z()+z),Math.floorMod(y-s.low(),6)==0?PURPUR:PILLAR,false);
                    if(Math.floorMod(y-s.low(),6)==0)
                        put(new BlockPos(s.x()+1,y,s.z()+z),PURPUR,true);
                }
            }
            var top=parts().get("tower_top");
            // Actual tower crown above the ladder, with its lower slice omitted
            // if it would interfere with the headroom of the top landing.
            stamp("tower_top",new BlockPos(s.x()+1,s.high()+3,s.z()),Rotation.NONE,Math.max(0,top.height()-4),top.height()-1,false);
        }
    }
    public static void apply(Map<BlockPos,BlockState> blocks,Set<BlockPos> reserved,HarvestSite.Model baseline){
        var ed=new Editor(blocks,reserved,baseline);
        for(var n:baseline.nodes()){
            var c=n.center();ed.underDeck(n);
            if(n.role()==HarvestSite.Role.CAMP){
                ed.hut(c.offset(-7,0,-4));ed.hut(c.offset(7,0,-4));
            }else if(n.role()==HarvestSite.Role.SKULL||n.role()==HarvestSite.Role.RIB||n.role()==HarvestSite.Role.TAIL){
                // Canopies: borrow the roof silhouette directly over workspaces,
                // and add local pillars instead of enclosing the specimen in a tower.
                var center=c.offset(-1,0,-2);
                for(int x:new int[]{-3,3})for(int z:new int[]{-3,3})for(int y=1;y<=4;y++)
                    ed.put(center.offset(x,y,z),PILLAR,false);
                ed.stamp(n.role()==HarvestSite.Role.SKULL?"second_roof":"base_roof",center.above(5),Rotation.NONE,0,3,false);
            }
            // Vanilla entrance arch pieces framing major platform access. Only
            // upper/side voxels outside the established passage can be placed.
            if(n.role()==HarvestSite.Role.CAMP||n.role()==HarvestSite.Role.SKULL||n.role()==HarvestSite.Role.TAIL)
                ed.stamp("bridge_end",c.offset(0,1,n.rz()-1),Rotation.NONE,0,parts().get("bridge_end").height()-1,false);
        }
        ed.bridgeSkin(baseline.walk());
        for(var s:baseline.shafts())ed.shaftTrim(s);
    }
}
