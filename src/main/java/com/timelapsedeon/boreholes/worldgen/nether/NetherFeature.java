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
            var plan=NetherPlan.candidate(level.getSeed(),k,Math.floorDiv(x0,k.cell),Math.floorDiv(z0,k.cell),gen,level,noise);
            if(plan==null||!plan.overlaps(x0,z0,x0+15,z0+15))continue;
            changed|=switch(k){
                case HEART->heart(chunk,plan,x0,z0);
                case GEODE->geode(chunk,plan,x0,z0,level.getMinBuildHeight()+5,
                     Math.min(level.getMaxBuildHeight(),gen.getMinY()+gen.getGenDepth())-5);
                case BRIDGE,SPINE->segments(chunk,plan,x0,z0,level.getMinBuildHeight()+5,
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
        if(d<0||d>1.6||Formation.hash01(x,y,z,salt^0x891L)>=0.44)return false;
        for(var dir:Direction.values())if(f.field(x+dir.getStepX()+.5,y+dir.getStepY()+.5,z+dir.getStepZ()+.5)<0)return true;
        return false;
    }
    private static Direction growthFace(Formation f,int x,int y,int z,long salt){
        Direction best=null;double score=-1;
        for(var dir:Direction.values()){
            int a=x+dir.getStepX(),b=y+dir.getStepY(),c=z+dir.getStepZ();
            if(f.field(a+.5,b+.5,c+.5)>=0)continue;
            double r=Formation.hash01(a,b,c,salt^0x771L);if(r>score){score=r;best=dir;}
        }
        return best;
    }
    private static boolean geode(ChunkAccess c,NetherPlan p,int x0,int z0,int min,int max){
        Formation f=p.geode();boolean changed=false;int pool=p.y()-(int)(p.extent()*.35);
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
                        next=p.variant()&&y<=pool?Blocks.LAVA.defaultBlockState():Blocks.CAVE_AIR.defaultBlockState();
                        // Inverse lookup makes the 40% per ore roll independent of chunk order.
                        if(next.isAir())for(var dir:Direction.values()){
                            int a=x+dir.getStepX(),b=y+dir.getStepY(),e=z+dir.getStepZ();
                            if(!ore(f,a,b,e,p.salt())||Formation.hash01(a,b,e,p.salt()^0x998L)>=chance||
                               growthFace(f,a,b,e,p.salt())!=dir.getOpposite())continue;
                            next=Blocks.QUARTZ_BLOCK.defaultBlockState();break;
                        }
                    }else{
                        if(old.isAir())continue; // preserve naturally intersecting cave openings
                        next=ore(f,x,y,z,p.salt())?Blocks.NETHER_QUARTZ_ORE.defaultBlockState():
                            (d<2.2?Blocks.BLACKSTONE.defaultBlockState():Blocks.BASALT.defaultBlockState());
                    }
                    set(c,pos,next);changed=true;
                }
        return changed;
    }
    private static boolean segments(ChunkAccess c,NetherPlan p,int x0,int z0,int min,int max){
        boolean changed=false;boolean bone=p.kind()==NetherPlan.Kind.SPINE;
        for(var seg:p.segments()){
            var a=seg.a();var b=seg.b();double dx=b.x()-a.x(),dy=b.y()-a.y(),dz=b.z()-a.z();
            double len2=dx*dx+dy*dy+dz*dz,pad=Math.max(seg.ra(),seg.rb())+0.5;
            int sx=Math.max(x0,(int)Math.floor(Math.min(a.x(),b.x())-pad)),
                ex=Math.min(x0+15,(int)Math.floor(Math.max(a.x(),b.x())+pad)),
                sz=Math.max(z0,(int)Math.floor(Math.min(a.z(),b.z())-pad)),
                ez=Math.min(z0+15,(int)Math.floor(Math.max(a.z(),b.z())+pad)),
                sy=Math.max(min,(int)Math.floor(Math.min(a.y(),b.y())-pad)),
                ey=Math.min(max,(int)Math.floor(Math.max(a.y(),b.y())+pad));
            Direction.Axis axis=Math.abs(dx)>=Math.abs(dy)&&Math.abs(dx)>=Math.abs(dz)?Direction.Axis.X:
                Math.abs(dy)>=Math.abs(dz)?Direction.Axis.Y:Direction.Axis.Z;
            for(int y=sy;y<=ey;y++)for(int z=sz;z<=ez;z++)for(int x=sx;x<=ex;x++){
                double d=SkeletalMath.distance(x+.5-a.x(),y+.5-a.y(),z+.5-a.z(),dx,dy,dz,len2,seg.ra(),seg.rb());
                if(d>1||d>.82&&Formation.hash01(x,y,z,p.salt())<.16)continue;
                var pos=new BlockPos(x,y,z);var old=c.getBlockState(pos);if(!writable(old))continue;
                // Buried bone stays buried; exposed portions remain visible in cavern air.
                double h=Formation.hash01(x/4,y/4,z/4,p.salt()^0x999L);
                BlockState next=bone?(h<.80?Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS,axis):
                    Blocks.CALCITE.defaultBlockState()):(h<.65?Blocks.BASALT.defaultBlockState():Blocks.BLACKSTONE.defaultBlockState());
                set(c,pos,next);changed=true;
            }
        }
        return changed;
    }
}
