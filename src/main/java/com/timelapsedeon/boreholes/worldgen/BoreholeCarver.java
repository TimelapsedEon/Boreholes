package com.timelapsedeon.boreholes.worldgen;

import java.util.List;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.CarvingMask;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.carver.CarverConfiguration;
import net.minecraft.world.level.levelgen.carver.CarvingContext;
import net.minecraft.world.level.levelgen.carver.WorldCarver;
import org.apache.commons.lang3.mutable.MutableBoolean;

public final class BoreholeCarver extends WorldCarver<CarverConfiguration> {
    public BoreholeCarver() { super(CarverConfiguration.CODEC.codec()); }

    @Override public boolean isStartChunk(CarverConfiguration config, RandomSource random) {
        return random.nextFloat() < config.probability;
    }

    @Override public boolean carve(CarvingContext context, CarverConfiguration config, ChunkAccess chunk,
            Function<BlockPos, Holder<Biome>> biomes, RandomSource random, Aquifer aquifer,
            ChunkPos source, CarvingMask mask) {
        NoiseBasedChunkGenerator generator = ((GeneratorAccess)(Object)context).boreholes$generator();
        int minY = context.getMinGenY();
        int maxY = minY + context.getGenDepth() - 1;
        List<Formation> formations = FormationPlanner.plan(source.getMiddleBlockX(),source.getMiddleBlockZ(),
            minY,generator.getSeaLevel(),random.nextLong(),
            (x,z) -> generator.getBaseHeight(x,z,Heightmap.Types.OCEAN_FLOOR_WG,chunk,context.randomState()),
            (x,z) -> {
                NoiseColumn column = generator.getBaseColumn(x,z,chunk,context.randomState());
                return y -> y >= minY && y <= maxY && column.getBlock(y).isAir();
            });
        boolean changed = false;
        for (Formation formation : formations) {
            boolean carved = carveFormation(context,config,chunk,biomes,aquifer,mask,formation,minY,maxY);
            changed |= carved;
            if (formation.giant() && formation.cenote()) fillBasin(chunk,formation,minY,maxY);
        }
        if (changed) for (Formation formation : formations) dress(chunk,formation,minY,maxY);
        return changed;
    }

    private record Bounds(int x0,int x1,int y0,int y1,int z0,int z1) {
        static Bounds of(ChunkAccess c, Formation f, int min, int max) {
            ChunkPos p = c.getPos();
            return new Bounds(Math.max(p.getMinBlockX(),(int)Math.floor(f.minX())),
                Math.min(p.getMaxBlockX(),(int)Math.ceil(f.maxX())),
                Math.max(min+(f.giant() && !f.cenote() ? 1 : 5),(int)Math.floor(f.minY())),
                Math.min(max-1,(int)Math.ceil(f.maxY())),
                Math.max(p.getMinBlockZ(),(int)Math.floor(f.minZ())),
                Math.min(p.getMaxBlockZ(),(int)Math.ceil(f.maxZ())));
        }
    }

    private boolean carveFormation(CarvingContext ctx, CarverConfiguration cfg, ChunkAccess chunk,
            Function<BlockPos,Holder<Biome>> biomes, Aquifer aquifer, CarvingMask mask,
            Formation f, int min, int max) {
        Bounds b = Bounds.of(chunk,f,min,max);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos tmp = new BlockPos.MutableBlockPos();
        boolean changed = false;
        for (int x=b.x0; x<=b.x1; x++) for (int z=b.z0; z<=b.z1; z++) {
            MutableBoolean grassy = new MutableBoolean(false);
            for (int y=b.y1; y>=b.y0; y--) {
                if (!f.contains(x+0.5,y+0.5,z+0.5)) continue;
                boolean core = f.giant() && !f.cenote() && f.openCore(x+0.5,y+0.5,z+0.5);
                if (!core && mask.get(x&15,y,z&15)) continue;
                pos.set(x,y,z);
                BlockState old = chunk.getBlockState(pos);
                if (old.is(Blocks.BEDROCK) || !canReplaceBlock(cfg,old)) continue;
                mask.set(x&15,y,z&15);
                if(core) {
                    // Aquifers may choose fluid or air, but not a solid barrier in the core.
                    // Already-present fluid and air are not replaceable and remain intact.
                    BlockState next=y<=cfg.lavaLevel.resolveY(ctx) ? Blocks.LAVA.defaultBlockState()
                        : aquifer.computeSubstance(new DensityFunction.SinglePointContext(x,y,z),-1.0);
                    if(next==null || (!next.isAir() && next.getFluidState().isEmpty()))
                        next=Blocks.CAVE_AIR.defaultBlockState();
                    chunk.setBlockState(pos,next,false);
                    chunk.markPosForPostprocessing(pos);
                    changed=true;
                } else changed |= carveBlock(ctx,cfg,chunk,biomes,mask,pos,tmp,aquifer,grassy);
            }
        }
        return changed;
    }

    /** Add a low lake only to air already present in the chamber. Existing water,
     * lava and solid aquifer barriers are left untouched. Boundary fluids receive
     * postprocessing so they can flow into connected caves.
     */
    private static void fillBasin(ChunkAccess chunk, Formation f, int min, int max) {
        Bounds b=Bounds.of(chunk,f,min,max);
        int waterline=Math.min(b.y1,f.poolLevel(min));
        BlockPos.MutableBlockPos pos=new BlockPos.MutableBlockPos();
        for(int x=b.x0;x<=b.x1;x++) for(int z=b.z0;z<=b.z1;z++)
            for(int y=b.y0;y<=waterline;y++) {
                double field=f.field(x+0.5,y+0.5,z+0.5);
                if(field>=0) continue;
                pos.set(x,y,z);
                if(!chunk.getBlockState(pos).isAir()) continue;
                chunk.setBlockState(pos,Blocks.WATER.defaultBlockState(),false);
                if(field>-2 || y==waterline || (x&15)==0 || (x&15)==15 || (z&15)==0 || (z&15)==15)
                    chunk.markPosForPostprocessing(pos);
            }
    }

    private static boolean rock(BlockState s) {
        return s.is(Blocks.STONE) || s.is(Blocks.COBBLESTONE) || s.is(Blocks.ANDESITE)
            || s.is(Blocks.GRANITE) || s.is(Blocks.DIORITE) || s.is(Blocks.DEEPSLATE)
            || s.is(Blocks.TUFF);
    }

    private static boolean inChunk(ChunkAccess c, BlockPos p) {
        return (p.getX() >> 4) == c.getPos().x && (p.getZ() >> 4) == c.getPos().z;
    }

    private static boolean exposeOre(ChunkAccess chunk, Formation f, BlockPos pos, BlockState state, int min, int max) {
        // Keep the surface rim predominantly natural; only dress underground exposed stone.
        double entranceY=f.cenote()? f.y()+f.radius()*0.62 : f.y();
        if(pos.getY()>entranceY-5) return false;
        WallOres.Ore ore=WallOres.select(pos.getX(),pos.getY(),pos.getZ(),f.salt());
        if(ore==WallOres.Ore.NONE) return false;
        for(Direction dir:Direction.values()) {
            BlockPos n=pos.relative(dir);
            if(!inChunk(chunk,n) || n.getY()<min || n.getY()>max) continue;
            if(!f.contains(n.getX()+0.5,n.getY()+0.5,n.getZ()+0.5) || !chunk.getBlockState(n).isAir()) continue;
            boolean deep=state.is(Blocks.DEEPSLATE);
            BlockState result=switch(ore) {
                case COAL -> (deep?Blocks.DEEPSLATE_COAL_ORE:Blocks.COAL_ORE).defaultBlockState();
                case COPPER -> (deep?Blocks.DEEPSLATE_COPPER_ORE:Blocks.COPPER_ORE).defaultBlockState();
                case IRON -> (deep?Blocks.DEEPSLATE_IRON_ORE:Blocks.IRON_ORE).defaultBlockState();
                case GOLD -> (deep?Blocks.DEEPSLATE_GOLD_ORE:Blocks.GOLD_ORE).defaultBlockState();
                case LAPIS -> (deep?Blocks.DEEPSLATE_LAPIS_ORE:Blocks.LAPIS_ORE).defaultBlockState();
                case REDSTONE -> (deep?Blocks.DEEPSLATE_REDSTONE_ORE:Blocks.REDSTONE_ORE).defaultBlockState();
                case DIAMOND -> (deep?Blocks.DEEPSLATE_DIAMOND_ORE:Blocks.DIAMOND_ORE).defaultBlockState();
                case NONE -> state;
            };
            chunk.setBlockState(pos,result,false);
            return true;
        }
        return false;
    }

    private static void dress(ChunkAccess chunk, Formation f, int min, int max) {
        Bounds b = Bounds.of(chunk,f,min,max);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        double mossRate = f.giant() && f.cenote() ? 0.28 : f.cenote() ? 0.21 : 0.085;
        double vineRate = f.giant() && f.cenote() ? 0.17 : f.cenote() ? 0.12 : 0.035;
        for (int x=b.x0; x<=b.x1; x++) for (int z=b.z0; z<=b.z1; z++)
            for (int y=b.y1; y>=b.y0; y--) {
                double d = f.field(x+0.5,y+0.5,z+0.5);
                if (Math.abs(d)>2.5) continue;
                pos.set(x,y,z);
                BlockState state = chunk.getBlockState(pos);
                double roll = Formation.hash01(x,y,z,f.salt());
                if (d>=0 && (state.is(Blocks.STONE) || state.is(Blocks.DEEPSLATE)) && exposeOre(chunk,f,pos,state,min,max)) continue;
                if (rock(state) && d>=0 && roll<mossRate) {
                    for (Direction dir : Direction.values()) {
                        BlockPos n = pos.relative(dir);
                        if (!inChunk(chunk,n) || n.getY()<min || n.getY()>max) continue;
                        if (f.contains(n.getX()+0.5,n.getY()+0.5,n.getZ()+0.5)
                                && chunk.getBlockState(n).isAir()) {
                            chunk.setBlockState(pos,(roll<mossRate*0.33 || state.is(Blocks.DEEPSLATE)
                                ? Blocks.MOSS_BLOCK : Blocks.MOSSY_COBBLESTONE).defaultBlockState(),false);
                            break;
                        }
                    }
                } else if (state.isAir() && d<0 && roll<vineRate) {
                    for (Direction dir : Direction.Plane.HORIZONTAL) {
                        BlockPos n = pos.relative(dir);
                        if (!inChunk(chunk,n)) continue;
                        BlockState support = chunk.getBlockState(n);
                        if (!rock(support) && !support.is(Blocks.MOSSY_COBBLESTONE)
                                && !support.is(Blocks.MOSS_BLOCK)) continue;
                        BlockState vine = Blocks.VINE.defaultBlockState().setValue(VineBlock.getPropertyForFace(dir),true);
                        int length = 2 + (int)(Formation.hash01(x,y,z,f.salt()^123L)*(f.cenote()?8:4));
                        for (int i=0;i<length && y-i>min+5;i++) {
                            BlockPos at = new BlockPos(x,y-i,z);
                            if (!f.contains(x+0.5,y-i+0.5,z+0.5) || !chunk.getBlockState(at).isAir()) break;
                            chunk.setBlockState(at,vine,false);
                        }
                        break;
                    }
                }
            }
    }
}
