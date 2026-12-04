package com.timelapsedeon.boreholes.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.timelapsedeon.boreholes.worldgen.BoreholeCarver;
import com.timelapsedeon.boreholes.worldgen.Formation;
import com.timelapsedeon.boreholes.worldgen.FormationPlanner;
import java.util.List;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.Map;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.carver.ConfiguredWorldCarver;

public final class BoreholeLocator {
    private BoreholeLocator() {}
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        var locate=Commands.literal("locate");
        for(String kind:List.of("cenote","shaft","any","giant_cenote","giant_shaft","crater","caldera","caldera_lava","caldera_dry","tepui")) {
            locate.then(Commands.literal(kind)
                .executes(c->locate(c.getSource(),kind,kind.startsWith("giant_") || kind.equals("crater") || kind.startsWith("caldera") || kind.equals("tepui") ? 192 : 64))
                .then(Commands.argument("radius",IntegerArgumentType.integer(1,256))
                    .executes(c->locate(c.getSource(),kind,IntegerArgumentType.getInteger(c,"radius")))));
        }
        dispatcher.register(Commands.literal("boreholes").requires(s->s.hasPermission(2)).then(locate));
    }
    private record Entry(int index,ConfiguredWorldCarver<?> carver) {}
    private static int locate(CommandSourceStack source,String kind,int radius) {
        ServerLevel level=source.getLevel();
        if(!(level.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator generator)) {
            source.sendFailure(Component.translatable("commands.boreholes.unsupported")); return 0;
        }
        if (kind.equals("crater") || kind.startsWith("caldera") || kind.equals("tepui"))
            return SurfaceFormationLocator.locate(source,kind,radius,generator);
        RandomState noise=level.getChunkSource().randomState();
        ChunkPos origin=new ChunkPos(net.minecraft.core.BlockPos.containing(source.getPosition()));
        WorldgenRandom random=new WorldgenRandom(new LegacyRandomSource(0L));
        Map<Holder<Biome>,List<Entry>> cache=new HashMap<>();
        long seed=level.getSeed();
        for(int ring=0;ring<=radius;ring++) {
            Formation nearest=null;
            double best=Double.POSITIVE_INFINITY;
            for(int dx=-ring;dx<=ring;dx++) for(int dz=-ring;dz<=ring;dz++) {
                if(Math.max(Math.abs(dx),Math.abs(dz))!=ring) continue;
                ChunkPos pos=new ChunkPos(origin.x+dx,origin.z+dz);
                Holder<Biome> biome=generator.getBiomeSource().getNoiseBiome(
                    QuartPos.fromBlock(pos.getMinBlockX()),0,QuartPos.fromBlock(pos.getMinBlockZ()),noise.sampler());
                List<Entry> entries=cache.computeIfAbsent(biome,b->{
                    List<Entry> out=new ArrayList<>(); int i=0;
                    for(var holder:generator.getBiomeGenerationSettings(b).getCarvers(GenerationStep.Carving.AIR)) {
                        var configured=holder.value();
                        if(configured.worldCarver() instanceof BoreholeCarver) out.add(new Entry(i,configured));
                        i++;
                    }
                    return out;
                });
                for(Entry entry:entries) {
                    random.setLargeFeatureSeed(seed+entry.index(),pos.x,pos.z);
                    if(!entry.carver().isStartChunk(random)) continue;
                    long shapeSeed=random.nextLong();
                    FormationPlanner.Kind candidate=FormationPlanner.kind(shapeSeed);
                    boolean cenote=candidate==FormationPlanner.Kind.CENOTE || candidate==FormationPlanner.Kind.GIANT_CENOTE;
                    if(kind.equals("cenote")&&!cenote || kind.equals("shaft")&&cenote
                        || kind.equals("giant_cenote")&&candidate!=FormationPlanner.Kind.GIANT_CENOTE
                        || kind.equals("giant_shaft")&&candidate!=FormationPlanner.Kind.GIANT_SHAFT) continue;
                    List<Formation> shapes=FormationPlanner.plan(pos.getMiddleBlockX(),pos.getMiddleBlockZ(),
                        Math.max(level.getMinBuildHeight(),generator.getMinY()),generator.getSeaLevel(),shapeSeed,
                        (x,z)->generator.getBaseHeight(x,z,Heightmap.Types.OCEAN_FLOOR_WG,level,noise),
                        (x,z)->{
                            NoiseColumn column=generator.getBaseColumn(x,z,level,noise);
                            return y->y>=Math.max(level.getMinBuildHeight(),generator.getMinY())
                                && y<Math.min(level.getMaxBuildHeight(),generator.getMinY()+generator.getGenDepth())
                                && column.getBlock(y).isAir();
                        });
                    for(Formation f:shapes) {
                        double distance=Math.hypot(f.x()-source.getPosition().x,f.z()-source.getPosition().z);
                        if(distance<best) { best=distance; nearest=f; }
                    }
                }
            }
            if(nearest!=null) {
                int x=(int)Math.floor(nearest.x()),z=(int)Math.floor(nearest.z());
                int y=generator.getBaseHeight(x,z,Heightmap.Types.OCEAN_FLOOR_WG,level,noise);
                int distance=(int)Math.round(best);
                source.sendSuccess(()->Component.translatable("commands.boreholes.found",x,y,z,distance),false);
                return distance;
            }
        }
        source.sendFailure(Component.translatable("commands.boreholes.not_found",radius*16)); return 0;
    }
}
