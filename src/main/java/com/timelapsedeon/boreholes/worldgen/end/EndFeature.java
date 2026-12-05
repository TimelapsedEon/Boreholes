package com.timelapsedeon.boreholes.worldgen.end;

import com.timelapsedeon.boreholes.worldgen.Formation;
import com.timelapsedeon.boreholes.worldgen.fossil.RibcagePlan;
import com.timelapsedeon.boreholes.worldgen.fossil.SkeletalMath;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

public final class EndFeature extends Feature<NoneFeatureConfiguration> {
    public EndFeature(){super(NoneFeatureConfiguration.CODEC);}
    private static final BlockState[] PALETTE={Blocks.OBSIDIAN.defaultBlockState(),Blocks.BLACKSTONE.defaultBlockState(),
        Blocks.DEEPSLATE.defaultBlockState(),Blocks.TUFF.defaultBlockState(),Blocks.WHITE_TERRACOTTA.defaultBlockState(),Blocks.END_STONE.defaultBlockState()};
    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx){
        var level=ctx.level();
        if(!level.getLevel().dimension().equals(Level.END)||!(ctx.chunkGenerator() instanceof NoiseBasedChunkGenerator gen))return false;
        var cp=new ChunkPos(ctx.origin());int x0=cp.getMinBlockX(),z0=cp.getMinBlockZ();
        var c=level.getChunk(cp.x,cp.z);
        // Conservatively leave referenced structure chunks alone, rather than suppress vanilla cities.
        if(!c.getAllReferences().isEmpty())return false;
        var terrain=new EndTerrain(level.getSeed(),gen,level,level.getLevel().getChunkSource().randomState());
        int min=terrain.min(),max=terrain.max()-1;boolean changed=false;
        int wcx=Math.floorDiv(x0,EndPlan.WHALE_CELL),wcz=Math.floorDiv(z0,EndPlan.WHALE_CELL);
        var model=terrain.whale(wcx,wcz);
        var clearance=model!=null&&model.harvest()!=null?HarvestSite.clearance(model.harvest().bounds()):null;
        var peaks=terrain.peaks(x0,z0,x0+15,z0+15);
        // RAW_GENERATION already has the local base terrain. Scan that terrain rather than
        // regenerating two noise queries per column. Remote source/locator queries remain predictive.
        if(!peaks.isEmpty())for(int x=x0;x<x0+16;x++)for(int z=z0;z<z0+16;z++){
            if(clearance!=null&&clearance.contains(x,z))continue;
            int b=localBase(c,x,z,min,Math.min(max,gen.getMinY()+gen.getGenDepth()-1));
            if(b==Integer.MIN_VALUE)continue;
            int bottom=terrain.lower(x,z,b,peaks);
            if(bottom>=b)continue;
            for(int y=b-1;y>=bottom;y--)changed|=air(c,x,y,z,terrain.mineral(x,y,z));
        }
        var blast=terrain.blast(Math.floorDiv(x0,EndPlan.BLAST_CELL),Math.floorDiv(z0,EndPlan.BLAST_CELL));
        if(blast!=null&&(clearance==null||!clearance.overlaps(blast.x()-EndPlan.BLAST_BOUND,blast.z()-EndPlan.BLAST_BOUND,blast.x()+EndPlan.BLAST_BOUND,blast.z()+EndPlan.BLAST_BOUND))&&Math.abs(x0+7-blast.x())<=EndPlan.BLAST_BOUND+8&&Math.abs(z0+7-blast.z())<=EndPlan.BLAST_BOUND+8){
            int pad=(int)Math.ceil(blast.radius()+2);
            for(int x=Math.max(x0,blast.x()-pad);x<=Math.min(x0+15,blast.x()+pad);x++)
                for(int z=Math.max(z0,blast.z()-pad);z<=Math.min(z0+15,blast.z()+pad);z++)
                    for(int y=Math.max(min,blast.y()-pad);y<=Math.min(max,blast.y()+pad);y++){
                        var p=new BlockPos(x,y,z);var old=c.getBlockState(p);
                        boolean natural=old.is(Blocks.END_STONE)||old.is(Blocks.OBSIDIAN)||old.is(Blocks.BLACKSTONE)||old.is(Blocks.TUFF)||old.is(Blocks.AMETHYST_BLOCK)||old.is(Blocks.OCHRE_FROGLIGHT);
                        if(blast.core(x+.5,y+.5,z+.5)&&(natural||old.isAir())){
                            c.setBlockState(p,Blocks.OBSIDIAN.defaultBlockState(),false);changed=true;
                        }else if(blast.cavity(x+.5,y+.5,z+.5)&&natural){
                            c.setBlockState(p,Blocks.AIR.defaultBlockState(),false);changed=true;
                        }else if(old.is(Blocks.END_STONE)){
                            double d=new EndPlan.V(x+.5-blast.x(),y+.5-blast.y(),z+.5-blast.z()).length();
                            if(d<=blast.radius()+1.6&&d>=blast.radius()){
                                c.setBlockState(p,terrain.mineral(x,y,z),false);changed=true;
                            }
                        }
                    }
            for(var shard:blast.shards()){
                var d=shard.destination();double r=shard.radius();
                int sx=Math.max(x0,(int)Math.floor(d.x()-r)),ex=Math.min(x0+15,(int)Math.ceil(d.x()+r));
                int sz=Math.max(z0,(int)Math.floor(d.z()-r)),ez=Math.min(z0+15,(int)Math.ceil(d.z()+r));
                if(sx>ex||sz>ez)continue;
                // Reject destinations near original land. This is a conservative sampled guard.
                boolean clear=true;
                for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++)if(terrain.solid((int)Math.floor(d.x()+i*(r+3)),(int)Math.floor(d.y()),(int)Math.floor(d.z()+j*(r+3))))clear=false;
                if(!clear)continue;
                for(int x=sx;x<=ex;x++)for(int z=sz;z<=ez;z++)
                    for(int y=Math.max(min,(int)Math.floor(d.y()-r));y<=Math.min(max,(int)Math.ceil(d.y()+r));y++){
                        if(!shard.contains(x+.5,y+.5,z+.5))continue;
                        var s=shard.sourceAt(x+.5,y+.5,z+.5);
                        int a=(int)Math.floor(s.x()),b=(int)Math.floor(s.y()),e=(int)Math.floor(s.z());
                        if(blast.cavity(s.x(),s.y(),s.z())&&!blast.core(s.x(),s.y(),s.z())&&terrain.solid(a,b,e))
                            changed|=air(c,x,y,z,terrain.sourceMaterial(a,b,e));
                    }
            }
        }
        // Clear native small island terrain only, after ordinary terrain processing and before camp placement.
        // Never touch a referenced structure chunk (guard above) or non-End-stone blocks.
        if(clearance!=null&&clearance.overlaps(x0,z0,x0+15,z0+15)){
            var pos=new BlockPos.MutableBlockPos();
            for(int x=x0;x<x0+16;x++)for(int z=z0;z<z0+16;z++){
                if(!clearance.contains(x,z))continue;
                for(int y=min;y<=max;y++){
                    pos.set(x,y,z);
                    if(c.getBlockState(pos).is(Blocks.END_STONE)){
                        c.setBlockState(pos,Blocks.AIR.defaultBlockState(),false);changed=true;
                    }
                }
            }
        }
        if(model!=null&&!model.bones(cp.x,cp.z).isEmpty()){
            var whale=model.whale();
            boolean[] wrote={false};
            // Choose the strongest bone contribution in each voxel, independent of segment order.
            var scores=new java.util.HashMap<BlockPos,Double>();
            var materials=new java.util.HashMap<BlockPos,BlockState>();
            for(var bone:model.bones(cp.x,cp.z)){
                var a=bone.a();var b=bone.b();
                var seg=new RibcagePlan.Segment(new RibcagePlan.Point(a.x(),a.y(),a.z()),new RibcagePlan.Point(b.x(),b.y(),b.z()),bone.ra(),bone.rb(),false,-1,0);
                SkeletalMath.rasterize(seg,x0,z0,min,max,(x,y,z,d,axis)->{
                    var pos=new BlockPos(x,y,z);
                    // The planned camp owns its explicit solid AND air voxels; no bone
                    // is placed there, so an intersecting path becomes an excavated passage.
                    if(model.harvest()!=null&&model.harvest().occupies(pos))return;
                    double g=Math.min(1,bone.dark()*.70+Math.sqrt(d)*.58);
                    double score=g+Math.sqrt(d)*.12;
                    if(score>=scores.getOrDefault(pos,Double.POSITIVE_INFINITY))return;
                    scores.put(pos,score);
                    var mat=PALETTE[EndPlan.palette(g,x,y,z,whale.salt())];
                    if(bone.core()&&d<.18&&Formation.hash01(x,y,z,whale.salt()^0x71L)<.20)mat=Blocks.OCHRE_FROGLIGHT.defaultBlockState();
                    // Sparse exposed inset nodules make internal lighting visible on large bones.
                    if(d>.70&&Formation.hash01(x/3,y/3,z/3,whale.salt()^0xA95L)<.035)mat=Blocks.OCHRE_FROGLIGHT.defaultBlockState();
                    materials.put(pos,mat);
                });
            }
            for(var entry:materials.entrySet()){
                var p=entry.getKey();wrote[0]|=air(c,p.getX(),p.getY(),p.getZ(),entry.getValue());
            }
            changed|=wrote[0];
        }
        if(model!=null&&model.harvest()!=null){
            // Block entities need WorldGenLevel placement (creates their deferred NBT).
            // Architecture is indexed by destination chunk; never load adjacent chunks.
            for(var voxel:model.harvest().voxels(cp.x,cp.z)){
                var pos=voxel.pos();var state=voxel.state();
                if(state.isAir()||pos.getY()<min||pos.getY()>max||!c.getBlockState(pos).isAir())continue;
                if(state.hasBlockEntity()){
                    if(level.setBlock(pos,state,2)&&state.is(Blocks.CHEST)){
                        // Vanilla End City loot is deferred until first player access.
                        net.minecraft.world.RandomizableContainer.setBlockEntityLootTable(level,
                            net.minecraft.util.RandomSource.create(model.whale().salt()^pos.asLong()),pos,
                            net.minecraft.world.level.storage.loot.BuiltInLootTables.END_CITY_TREASURE);
                    }
                }else {c.setBlockState(pos,state,false);c.markPosForPostprocessing(pos);}
                changed=true;
            }
        }
        var monument=terrain.monument(Math.floorDiv(x0,EndMonument.CELL),Math.floorDiv(z0,EndMonument.CELL));
        if(monument!=null&&monument.overlaps(x0,z0)){
            for(int x=Math.max(x0,monument.x()-monument.radius());x<=Math.min(x0+15,monument.x()+monument.radius());x++)
                for(int z=Math.max(z0,monument.z()-monument.radius());z<=Math.min(z0+15,monument.z()+monument.radius());z++)
                    for(int y=Math.max(min,monument.y()-monument.vertical());y<=Math.min(max,monument.y()+monument.vertical());y++){
                        var material=monument.material(x,y,z);
                        if(material==EndMonument.Material.NONE)continue;
                        var state=switch(material){
                            case END_STONE->Blocks.END_STONE.defaultBlockState();
                            case OBSIDIAN->Blocks.OBSIDIAN.defaultBlockState();
                            case CRYING_OBSIDIAN->Blocks.CRYING_OBSIDIAN.defaultBlockState();
                            case IRON->Blocks.IRON_BLOCK.defaultBlockState();
                            case AMETHYST->Blocks.AMETHYST_BLOCK.defaultBlockState();
                            case OCHRE->Blocks.OCHRE_FROGLIGHT.defaultBlockState();
                            case BRICK->Blocks.END_STONE_BRICKS.defaultBlockState();
                            case PURPUR->Blocks.PURPUR_BLOCK.defaultBlockState();
                            case PILLAR->Blocks.PURPUR_PILLAR.defaultBlockState();
                            case ROD->Blocks.END_ROD.defaultBlockState().setValue(net.minecraft.world.level.block.EndRodBlock.FACING,net.minecraft.core.Direction.UP);
                            default->throw new IllegalStateException();
                        };
                        changed|=air(c,x,y,z,state);
                    }
        }
        return changed;
    }
    private static int localBase(ChunkAccess c,int x,int z,int min,int max){
        var p=new BlockPos.MutableBlockPos();
        int y=max;
        while(y>=min&&c.getBlockState(p.set(x,y,z)).isAir())y--;
        if(y<min+4)return Integer.MIN_VALUE;
        while(y>min&&!c.getBlockState(p.set(x,y,z)).isAir())y--;
        return y+1;
    }
    private static boolean air(ChunkAccess c,int x,int y,int z,BlockState state){
        var p=new BlockPos(x,y,z);
        if(!c.getBlockState(p).isAir())return false;
        c.setBlockState(p,state,false);return true;
    }
}
