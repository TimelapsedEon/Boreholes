package com.timelapsedeon.boreholes.worldgen.fossil;

import com.timelapsedeon.boreholes.worldgen.geology.Strata;
import com.timelapsedeon.boreholes.worldgen.terrain.HybridDeformation;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Rasterizes tapered spline segments into only the generating chunk. */
public final class RibcageFeature extends Feature<NoneFeatureConfiguration> {
    public RibcageFeature() { super(NoneFeatureConfiguration.CODEC); }
    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        var level=ctx.level();
        if(!level.getLevel().dimension().equals(Level.OVERWORLD)
            ||!(ctx.chunkGenerator() instanceof NoiseBasedChunkGenerator generator)) return false;
        var cp=new ChunkPos(ctx.origin()); int x0=cp.getMinBlockX(),z0=cp.getMinBlockZ();
        var plan=RibcagePlan.candidate(level.getSeed(),Math.floorDiv(x0,RibcagePlan.CELL),Math.floorDiv(z0,RibcagePlan.CELL));
        if(plan==null||!plan.overlaps(x0,z0,x0+15,z0+15)) return false;
        var noise=level.getLevel().getChunkSource().randomState();
        int base=RibcagePlacement.base(plan,level.getSeed(),generator,level,noise);
        if(base==Integer.MIN_VALUE) return false;
        var model=plan.model(base);
        int low=Math.max(level.getMinBuildHeight()+1,base-plan.height()-25);
        int high=Math.min(level.getMaxBuildHeight()-1,model.top());
        if(high<low) return false;
        int size=(high-low+1)*256;
        float[] distance=new float[size]; Arrays.fill(distance,Float.POSITIVE_INFINITY);
        byte[] material=new byte[size]; // 0 empty, 1-3 bone axes, 4 calcite, 5 diorite; luminous core tracked separately
        boolean[] core=new boolean[size];
        // A rib's centerline is discretized into actual block positions. Each new
        // center voxel advances the phase exactly once, including at chunk edges.
        int lastId=-1,lastX=0,lastY=0,lastZ=0,phase=0;
        for(var seg:model.segments()) {
            var a=seg.a(); var b=seg.b();
            double dx=b.x()-a.x(),dy=b.y()-a.y(),dz=b.z()-a.z();
            double len2=dx*dx+dy*dy+dz*dz;
            double pad=Math.max(seg.ra(),seg.rb())+0.5;
            int sx=Math.max(x0,(int)Math.floor(Math.min(a.x(),b.x())-pad));
            int ex=Math.min(x0+15,(int)Math.floor(Math.max(a.x(),b.x())+pad));
            int sz=Math.max(z0,(int)Math.floor(Math.min(a.z(),b.z())-pad));
            int ez=Math.min(z0+15,(int)Math.floor(Math.max(a.z(),b.z())+pad));
            int sy=Math.max(low,(int)Math.floor(Math.min(a.y(),b.y())-pad));
            int ey=Math.min(high,(int)Math.floor(Math.max(a.y(),b.y())+pad));
            byte axis=(byte)(Math.abs(dx)>=Math.abs(dy)&&Math.abs(dx)>=Math.abs(dz)?1:Math.abs(dy)>=Math.abs(dz)?2:3);
            if(sx<=ex&&sz<=ez) for(int y=sy;y<=ey;y++) for(int z=sz;z<=ez;z++) for(int x=sx;x<=ex;x++) {
                double ax=x+0.5-a.x(),ay=y+0.5-a.y(),az=z+0.5-a.z();
                double along=len2==0?0:Math.max(0,Math.min(1,(ax*dx+ay*dy+az*dz)/len2));
                double rx=ax-dx*along,ry=ay-dy*along,rz=az-dz*along;
                double radius=seg.ra()+(seg.rb()-seg.ra())*along;
                double d=(rx*rx+ry*ry+rz*rz)/(radius*radius);
                if(d>1) continue;
                int index=(y-low)*256+(z-z0)*16+x-x0;
                if(d>=distance[index]) continue;
                distance[index]=(float)d;
                material[index]=switch(plan.material(x,y,z,base)) { case BONE -> axis; case CALCITE -> 4; case DIORITE -> 5; };
            }
            if(!seg.rib()) {lastId=-1;continue;}
            if(seg.id()!=lastId) {lastId=seg.id();phase=seg.id()&1;lastX=Integer.MIN_VALUE;}
            int steps=Math.max(1,(int)Math.ceil(Math.sqrt(len2)*5));
            for(int i=0;i<=steps;i++) {
                double u=i/(double)steps;
                int x=(int)Math.floor(a.x()+dx*u),y=(int)Math.floor(a.y()+dy*u),z=(int)Math.floor(a.z()+dz*u);
                if(x==lastX&&y==lastY&&z==lastZ) continue;
                lastX=x;lastY=y;lastZ=z;
                boolean glow=RibcagePlan.glowing(phase++);
                if(glow&&x>=x0&&x<x0+16&&z>=z0&&z<z0+16&&y>=low&&y<=high)
                    core[(y-low)*256+(z-z0)*16+x-x0]=true;
            }
        }
        ChunkAccess chunk=level.getChunk(cp.x,cp.z);
        var pos=new BlockPos.MutableBlockPos();
        int[] surface=new int[256];
        for(int i=0;i<256;i++) surface[i]=level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG,x0+i%16,z0+i/16);
        boolean changed=false;
        for(int index=0;index<size;index++) {
            byte m=material[index];
            if(m==0&&!core[index]) continue;
            int col=index%256,x=x0+col%16,z=z0+col/16,y=low+index/256;
            pos.set(x,y,z);var old=chunk.getBlockState(pos);
            // Keep caves/fluids and block entities intact. Above ground, ribs occupy air;
            // buried portions replace actual rock and sediment, not open cave passages.
            if(old.hasBlockEntity()||!old.getFluidState().isEmpty()||old.is(Blocks.BEDROCK)
                ||(old.isAir()&&y<surface[col])||(!old.isAir()&&!Strata.natural(old))) continue;
            var next=core[index]?Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState():switch(m) {
                case 1,2,3 -> Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS,
                    m==1?Direction.Axis.X:m==2?Direction.Axis.Y:Direction.Axis.Z);
                case 4 -> Blocks.CALCITE.defaultBlockState();
                default -> Blocks.DIORITE.defaultBlockState();
            };
            HybridDeformation.replace(chunk,pos,next);changed=true;
        }
        return changed;
    }
}
