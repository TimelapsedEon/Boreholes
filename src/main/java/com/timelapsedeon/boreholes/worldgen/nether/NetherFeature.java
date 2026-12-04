package com.timelapsedeon.boreholes.worldgen.nether;

import com.timelapsedeon.boreholes.worldgen.Formation;
import com.timelapsedeon.boreholes.worldgen.fossil.SkeletalMath;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Prototype: exclusively chunk-local writes; never loads neighboring chunks. */
public final class NetherFeature extends Feature<NoneFeatureConfiguration> {
    public NetherFeature(){super(NoneFeatureConfiguration.CODEC);}
    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        var level=ctx.level();
        if(!level.getLevel().dimension().equals(Level.NETHER)||
           !(ctx.chunkGenerator() instanceof NoiseBasedChunkGenerator gen))return false;
        var cp=new ChunkPos(ctx.origin());int x0=cp.getMinBlockX(),z0=cp.getMinBlockZ();
        var chunk=level.getChunk(cp.x,cp.z);
        var noise=level.getLevel().getChunkSource().randomState();
        boolean changed=false;
        for(var k:NetherPlan.Kind.values()) {
            // All bounds are strictly smaller than the candidate cell margin.
            var plan=NetherPlan.candidate(level.getSeed(),k,Math.floorDiv(x0,k.cell),Math.floorDiv(z0,k.cell),gen,level,noise,x0,z0);
            if(plan==null||!plan.overlaps(x0,z0,x0+15,z0+15))continue;
            changed|=switch(k){
                case HEART->heart(chunk,plan,x0,z0);
                case GEODE->geode(chunk,plan,x0,z0,level.getMinBuildHeight()+5,
                     Math.min(level.getMaxBuildHeight(),gen.getMinY()+gen.getGenDepth())-5,
                     GeodeFluid.level(plan,gen,level,noise));
                case BRIDGE->causeway(chunk,plan,x0,z0,level.getMinBuildHeight()+5,
                     Math.min(level.getMaxBuildHeight(),gen.getMinY()+gen.getGenDepth())-5);
                case SPINE->spine(chunk,plan,x0,z0,level.getMinBuildHeight()+5,
                     Math.min(level.getMaxBuildHeight(),gen.getMinY()+gen.getGenDepth())-5);
            };
        }
        return changed;
    }
    private static boolean natural(BlockState s){
        return s.is(Blocks.NETHERRACK)||s.is(Blocks.BASALT)||s.is(Blocks.BLACKSTONE)||
            s.is(Blocks.SOUL_SAND)||s.is(Blocks.SOUL_SOIL)||s.is(Blocks.GRAVEL)||
            s.is(Blocks.MAGMA_BLOCK)||s.is(Blocks.NETHER_QUARTZ_ORE)||s.is(Blocks.NETHER_GOLD_ORE)||
            s.is(Blocks.CRIMSON_NYLIUM)||s.is(Blocks.WARPED_NYLIUM);
    }
    private static boolean writable(BlockState s){
        return !s.hasBlockEntity()&&!s.is(Blocks.BEDROCK)&&!s.is(Blocks.ANCIENT_DEBRIS)&&
            s.getFluidState().isEmpty()&&(s.isAir()||natural(s));
    }
    private static void set(ChunkAccess c,BlockPos p,BlockState state){
        c.setBlockState(p,state,false);
        if(!state.getFluidState().isEmpty())c.markPosForPostprocessing(p);
    }
    private static boolean heart(ChunkAccess c,NetherPlan p,int x0,int z0){
        var s=p.heartSize();int[] drip=p.drip();boolean changed=false;
        for(int x=Math.max(x0,p.x()-s.width/2);x<=Math.min(x0+15,p.x()+s.width/2);x++)
            for(int z=Math.max(z0,p.z()-s.depth/2);z<=Math.min(z0+15,p.z()+s.depth/2);z++)
                for(int y=p.y()-s.height/2;y<=p.y()+s.height/2;y++){
                    int dx=x-p.x(),dy=y-p.y(),dz=z-p.z();
                    if(!p.heart(dx,dy,dz))continue;
                    var pos=new BlockPos(x,y,z);if(!writable(c.getBlockState(pos)))continue;
                    BlockState next;
                    if(dx==drip[0]&&dy==drip[1]&&dz==drip[2])next=Blocks.LAVA.defaultBlockState();
                    else if(dy==0&&dz==0&&(dx==0||dx==1||(!p.variant()&&dx==-1)))
                        next=p.variant()&&dx==1?Blocks.ANCIENT_DEBRIS.defaultBlockState():Blocks.GOLD_BLOCK.defaultBlockState();
                    else next=(dx+2*dz+dy/3)%5==0||dx<0&&Math.abs(dz)<2?
                        Blocks.POLISHED_BLACKSTONE.defaultBlockState():Blocks.NETHER_BRICKS.defaultBlockState();
                    set(c,pos,next);changed=true;
                }
        return changed;
    }
    private static boolean ore(Formation f,int x,int y,int z,long salt){
        double d=f.field(x+.5,y+.5,z+.5);
        if(d<0||d>1.6||Formation.hash01(x,y,z,salt^0x891L)>=(Formation.hash01(Math.floorDiv(x,4),Math.floorDiv(y,4),Math.floorDiv(z,4),salt^0xE61L)<.4?.48:.13))return false;
        for(var dir:Direction.values())if(f.field(x+dir.getStepX()+.5,y+dir.getStepY()+.5,z+dir.getStepZ()+.5)<0)return true;
        return false;
    }
    private static Direction growthFace(Formation f,int x,int y,int z,long salt,int minY){
        Direction best=null;double score=-1;
        for(var dir:Direction.values()){
            int a=x+dir.getStepX(),b=y+dir.getStepY(),c=z+dir.getStepZ();
            if(b<minY||f.field(a+.5,b+.5,c+.5)>=0)continue;
            double r=Formation.hash01(a,b,c,salt^0x771L);if(r>score){score=r;best=dir;}
        }
        return best;
    }
    private static boolean geode(ChunkAccess c,NetherPlan p,int x0,int z0,int min,int max,int lakeLevel){
        Formation f=p.geode();boolean changed=false;
        int pool=GeodeFluid.poolLevel(p.y(),p.extent(),p.variant(),lakeLevel);
        double chance=NetherConfig.QUARTZ_GROWTH.get();
        int pad=p.extent()+6;
        for(int x=Math.max(x0,p.x()-pad);x<=Math.min(x0+15,p.x()+pad);x++)
            for(int z=Math.max(z0,p.z()-pad);z<=Math.min(z0+15,p.z()+pad);z++)
                for(int y=Math.max(min,p.y()-pad);y<=Math.min(max,p.y()+pad);y++){
                    double d=f.field(x+.5,y+.5,z+.5);if(d>4)continue;
                    var pos=new BlockPos(x,y,z);var old=c.getBlockState(pos);
                    if(!writable(old))continue;
                    BlockState next;
                    if(d<0){
                        next=y<=pool?Blocks.LAVA.defaultBlockState():Blocks.CAVE_AIR.defaultBlockState();
                    }else{
                        if(old.isAir())continue; // never construct a shell across a pre-existing opening
                        next=ore(f,x,y,z,p.salt())?Blocks.NETHER_QUARTZ_ORE.defaultBlockState():
                            (d<2.2?Blocks.BLACKSTONE.defaultBlockState():Blocks.BASALT.defaultBlockState());
                    }
                    set(c,pos,next);changed=true;
                }
        // After carving and wall placement, roll once for each eligible quartz ore.
        // Only actual verified supports; skip cross-chunk growth rather than inventing a support.
        int lowestGrowth=lakeLevel!=Integer.MIN_VALUE?min:Math.max(min,pool==Integer.MIN_VALUE?min:pool+1);
        for(int x=Math.max(x0,p.x()-pad);x<=Math.min(x0+15,p.x()+pad);x++)
            for(int z=Math.max(z0,p.z()-pad);z<=Math.min(z0+15,p.z()+pad);z++)
                for(int y=Math.max(lowestGrowth,p.y()-pad);y<=Math.min(max,p.y()+pad);y++){
                    if(f.field(x+.5,y+.5,z+.5)>=0)continue;
                    var pos=new BlockPos(x,y,z);var old=c.getBlockState(pos);
                    if(!old.isAir()&&!(lakeLevel!=Integer.MIN_VALUE&&y<=pool&&old.is(Blocks.LAVA)))continue;
                    for(var dir:Direction.values()){
                        int a=x+dir.getStepX(),b=y+dir.getStepY(),e=z+dir.getStepZ();
                        if(!ore(f,a,b,e,p.salt())||Formation.hash01(a,b,e,p.salt()^0x998L)>=chance||
                           growthFace(f,a,b,e,p.salt(),lowestGrowth)!=dir.getOpposite())continue;
                        if(a<x0||a>=x0+16||e<z0||e>=z0+16)continue;
                        if(!c.getBlockState(new BlockPos(a,b,e)).is(Blocks.NETHER_QUARTZ_ORE))continue;
                        set(c,pos,Blocks.QUARTZ_BLOCK.defaultBlockState());changed=true;break;
                    }
                }
        return changed;
    }
    private static boolean spine(ChunkAccess c,NetherPlan p,int x0,int z0,int min,int max){
        boolean[] changed={false};
        // Thin connecting bodies lie below the canal, leaving the vertebrae distinct.
        for(var seg:p.segments())SkeletalMath.rasterize(seg,x0,z0,min,max,(x,y,z,d,axis)->{
            var pos=new BlockPos(x,y,z);if(!writable(c.getBlockState(pos)))return;
            set(c,pos,Blocks.BASALT.defaultBlockState().setValue(RotatedPillarBlock.AXIS,axis==1?Direction.Axis.X:axis==2?Direction.Axis.Y:Direction.Axis.Z));changed[0]=true;
        });
        for(var v:SpineAnatomy.model(p)){
            var center=v.center();int pad=19;
            int sx=Math.max(x0,(int)Math.floor(center.x()-pad)),ex=Math.min(x0+15,(int)Math.ceil(center.x()+pad));
            int sz=Math.max(z0,(int)Math.floor(center.z()-pad)),ez=Math.min(z0+15,(int)Math.ceil(center.z()+pad));
            if(sx>ex||sz>ez)continue;
            int sy=Math.max(min,(int)Math.floor(center.y()-pad)),ey=Math.min(max,(int)Math.ceil(center.y()+pad));
            int dripX=(int)Math.floor(center.x()),dripZ=(int)Math.floor(center.z());
            int dripY=Integer.MIN_VALUE;
            if(v.drip()&&dripX>=sx&&dripX<=ex&&dripZ>=sz&&dripZ<=ez){
                for(int y=sy+1;y<=ey;y++)if(v.contains(dripX+.5,y+.5,dripZ+.5)&&
                    !v.contains(dripX+.5,y-.5,dripZ+.5)){
                    if(c.getBlockState(new BlockPos(dripX,y-1,dripZ)).isAir())dripY=y;
                    break;
                }
            }
            // Top cap thickness is selected once per vertebra. Use the highest dorsal voxel
            // in each world-vertical column so the cap follows the existing anatomical surface.
            int[] dorsalTop=new int[256];java.util.Arrays.fill(dorsalTop,Integer.MIN_VALUE);
            int depth=v.capDepth();
            for(int z=sz;z<=ez;z++)for(int x=sx;x<=ex;x++)
                for(int y=ey;y>=sy;y--){
                    double wx=x+.5,wy=y+.5,wz=z+.5;
                    if(v.dorsal(v.along(wx,wy,wz),v.up(wx,wy,wz),v.across(wx,wy,wz))){
                        dorsalTop[(z-z0)*16+x-x0]=y;break;
                    }
                }
            for(int y=sy;y<=ey;y++)for(int z=sz;z<=ez;z++)for(int x=sx;x<=ex;x++){
                double wx=x+.5,wy=y+.5,wz=z+.5;
                double along=v.along(wx,wy,wz),up=v.up(wx,wy,wz),across=v.across(wx,wy,wz);
                if(!v.shape(along,up,across))continue;
                var pos=new BlockPos(x,y,z);if(!writable(c.getBlockState(pos)))continue;
                double patch=Formation.hash01(Math.floorDiv(x,3),Math.floorDiv(y,3),Math.floorDiv(z,3),v.salt());
                int top=dorsalTop[(z-z0)*16+x-x0];
                BlockState next;
                if(x==dripX&&y==dripY&&z==dripZ)next=Blocks.LAVA.defaultBlockState();
                else if(top!=Integer.MIN_VALUE&&y<=top&&y>top-depth&&v.dorsal(along,up,across))
                    next=Blocks.GILDED_BLACKSTONE.defaultBlockState();
                else if(v.canalLining(up,across))next=Blocks.POLISHED_BLACKSTONE.defaultBlockState();
                else if(patch<.50)next=Blocks.BONE_BLOCK.defaultBlockState().setValue(
                    RotatedPillarBlock.AXIS,up>5*v.scale()?Direction.Axis.Y:
                    Math.abs(v.tx())>Math.abs(v.tz())?Direction.Axis.X:Direction.Axis.Z);
                else next=Blocks.BLACKSTONE.defaultBlockState();
                set(c,pos,next);changed[0]=true;
            }
        }
        return changed[0];
    }
    private static boolean masonry(ChunkAccess c,BlockPos pos,BlockState state,boolean allowLava){
        var old=c.getBlockState(pos);
        if(!writable(old)&&!(allowLava&&old.is(Blocks.LAVA)))return false;
        set(c,pos,state);return true;
    }
    private static boolean causeway(ChunkAccess c,NetherPlan p,int x0,int z0,int min,int max){
        int dx=(int)Math.round(Math.cos(p.yaw())),dz=(int)Math.round(Math.sin(p.yaw()));
        int half=CausewayGeometry.width(p.salt())/2;boolean changed=false;
        for(int x=x0;x<x0+16;x++)for(int z=z0;z<z0+16;z++){
            int u=(x-p.x())*dx+(z-p.z())*dz,v=-(x-p.x())*dz+(z-p.z())*dx;
            if(u<-3||u>CausewayGeometry.lastSupport(p.extent())+1||Math.abs(v)>half)continue;
            int y=p.y()+CausewayGeometry.rise(u);
            // 3x3 piers continue past the break, descending into lava to solid rock.
            int pier=(int)Math.round(u/10.0)*10;
            if(pier>=0&&pier<=CausewayGeometry.lastSupport(p.extent())&&Math.abs(u-pier)<=1&&Math.abs(v)<=1){
                boolean orphan=pier>p.extent();
                int cap=Math.min(max,p.y()+CausewayGeometry.rise(pier)-2-
                    (orphan?(int)(Formation.hash01(pier,0,0,p.salt())*5):0));
                for(int py=cap;py>=min;py--){
                    var pos=new BlockPos(x,py,z);var old=c.getBlockState(pos);
                    if(!old.isAir()&&!old.is(Blocks.LAVA)){
                        if(natural(old))changed|=masonry(c,pos,Blocks.POLISHED_BLACKSTONE.defaultBlockState(),false);
                        break;
                    }
                    BlockState stone=py==cap?Blocks.POLISHED_BLACKSTONE.defaultBlockState():
                        Math.floorMod(py,6)==0?Blocks.RED_NETHER_BRICKS.defaultBlockState():
                        Math.floorMod(py,6)==1?Blocks.BASALT.defaultBlockState():Blocks.POLISHED_BLACKSTONE.defaultBlockState();
                    changed|=masonry(c,pos,stone,true);
                }
            }
            if(!CausewayGeometry.deck(p,u,v)||y-2<min||y+1>max)continue;
            changed|=masonry(c,new BlockPos(x,y-1,z),
                (Math.floorMod(u,5)==0?Blocks.BASALT:Blocks.POLISHED_BLACKSTONE).defaultBlockState(),true);
            BlockState top=Math.abs(v)==half?Blocks.POLISHED_BLACKSTONE_SLAB.defaultBlockState():
                (v==0||Math.floorMod(u,6)==0?Blocks.RED_NETHER_BRICKS:Blocks.POLISHED_BLACKSTONE).defaultBlockState();
            changed|=masonry(c,new BlockPos(x,y,z),top,true);
            if(CausewayGeometry.rail(p,u,v)){
                var pos=new BlockPos(x,y+1,z);
                var fence=Blocks.NETHER_BRICK_FENCE.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.FenceBlock.NORTH,dz!=0&&CausewayGeometry.rail(p,u-dz,v)&&CausewayGeometry.rise(u)==CausewayGeometry.rise(u-dz))
                    .setValue(net.minecraft.world.level.block.FenceBlock.SOUTH,dz!=0&&CausewayGeometry.rail(p,u+dz,v)&&CausewayGeometry.rise(u)==CausewayGeometry.rise(u+dz))
                    .setValue(net.minecraft.world.level.block.FenceBlock.WEST,dx!=0&&CausewayGeometry.rail(p,u-dx,v)&&CausewayGeometry.rise(u)==CausewayGeometry.rise(u-dx))
                    .setValue(net.minecraft.world.level.block.FenceBlock.EAST,dx!=0&&CausewayGeometry.rail(p,u+dx,v)&&CausewayGeometry.rise(u)==CausewayGeometry.rise(u+dx));
                if(masonry(c,pos,fence,false)){changed=true;c.markPosForPostprocessing(pos);}
            }
        }
        return changed;
    }
}
