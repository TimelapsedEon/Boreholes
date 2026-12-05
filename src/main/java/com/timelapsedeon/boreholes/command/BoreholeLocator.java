package com.timelapsedeon.boreholes.command;

import com.timelapsedeon.boreholes.worldgen.terrain.TerrainQueries;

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
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.carver.ConfiguredWorldCarver;

public final class BoreholeLocator {
    private BoreholeLocator() {}
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        var root=Commands.literal("boreholes").requires(source->source.hasPermission(2));
        for(String action:List.of("locate","teleport")) {
            boolean teleport=action.equals("teleport");
            var command=Commands.literal(action);
            for(String kind:List.of("cenote","shaft","any","giant_cenote","giant_shaft","crater","caldera",
                "caldera_lava","caldera_dry","tepui","ribcage","ribcage_dorsal","ribcage_lateral","ribcage_ventral","ribcage_hillside","nether_heart","hell_geode","forsaken_causeway","nether_spine","underrange","stasis_explosion","void_cetacean","cetacean_harvest","cetacean_free","silent_orrery","fractured_halo")) {
                int defaultRadius=8192;
                command.then(Commands.literal(kind).executes(c->locate(c.getSource(),kind,defaultRadius,teleport))
                    .then(Commands.argument("radius",IntegerArgumentType.integer(51,16384))
                    .executes(c->locate(c.getSource(),kind,IntegerArgumentType.getInteger(c,"radius"),teleport))));
            }
            if(teleport) command.then(Commands.argument("x",IntegerArgumentType.integer(-30000000,30000000))
                .then(Commands.argument("y",IntegerArgumentType.integer(-2048,4096))
                .then(Commands.argument("z",IntegerArgumentType.integer(-30000000,30000000))
                .executes(c->FormationArrival.arrive(c.getSource(),IntegerArgumentType.getInteger(c,"x"),
                    IntegerArgumentType.getInteger(c,"y"),IntegerArgumentType.getInteger(c,"z"))))));
            root.then(command);
        }
        dispatcher.register(root);
    }
    private static boolean isNether(String kind){return kind.equals("nether_heart")||kind.equals("hell_geode")||kind.equals("forsaken_causeway")||kind.equals("nether_spine");}
    private record Entry(int index,ConfiguredWorldCarver<?> carver) {}
    private static int locate(CommandSourceStack source,String kind,int radius,boolean teleport) {
        ServerLevel level=source.getLevel();
        if(!(level.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator generator)) {
            source.sendFailure(Component.translatable("commands.boreholes.unsupported")); return 0;
        }
        if(isNether(kind)) return NetherLocator.locate(source,kind,radius,generator,teleport);
        if(List.of("underrange","stasis_explosion","void_cetacean","cetacean_harvest","cetacean_free","silent_orrery","fractured_halo").contains(kind)) return EndLocator.locate(source,kind,radius,generator,teleport);
        if(!level.dimension().equals(net.minecraft.world.level.Level.OVERWORLD)) {
            source.sendFailure(Component.translatable("commands.boreholes.unsupported"));return 0;
        }
        if(kind.startsWith("ribcage")) return RibcageLocator.locate(source,kind,radius,generator,teleport);
        if (kind.equals("crater") || kind.startsWith("caldera") || kind.equals("tepui"))
            return SurfaceFormationLocator.locate(source,kind,radius,generator,teleport);
        RandomState noise=level.getChunkSource().randomState();
        ChunkPos origin=new ChunkPos(net.minecraft.core.BlockPos.containing(source.getPosition()));
        WorldgenRandom random=new WorldgenRandom(new LegacyRandomSource(0L));
        Map<Holder<Biome>,List<Entry>> cache=new HashMap<>();
        long seed=level.getSeed();
        Formation nearest=null;
        double best=Double.POSITIVE_INFINITY;
        // The source can be outside the radius while an offset mouth is inside it.
        int sourceRadius=(radius+15)/16+2;
        for(int ring=0;ring<=sourceRadius;ring++) {
            for(int index=0;index<RingTraversal.size(ring);index++) {
                long offset=RingTraversal.offset(ring,index);
                int dx=(int)(offset>>32),dz=(int)offset;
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
                        (x,z)->TerrainQueries.height(generator,x,z,level,noise),
                        (x,z)->TerrainQueries.airColumn(generator,x,z,level,noise,
                            Math.max(level.getMinBuildHeight(),generator.getMinY()),
                            Math.min(level.getMaxBuildHeight(),generator.getMinY()+generator.getGenDepth())));
                    for(Formation f:shapes) {
                        double distance=Math.hypot(f.x()-source.getPosition().x,f.z()-source.getPosition().z);
                        if(distance<=radius&&distance<best&&SearchHistory.eligible(source,kind,(int)Math.floor(f.x()),(int)Math.floor(f.z()),teleport)) { best=distance; nearest=f; }
                    }
                }
            }
            // Triple-shaft mouths may be offset by up to 25 blocks from their source.
            // Continue until the next ring cannot contain a closer mouth.
            if(nearest!=null&&best<=Math.max(0,(ring+1)*16-16-26)) break;
        }
        if(nearest!=null) {
            int x=(int)Math.floor(nearest.x()),z=(int)Math.floor(nearest.z());
            int y=TerrainQueries.height(generator,x,z,level,noise);
            return FormationArrival.report(source,kind,x,y,z,(int)Math.round(best),teleport);
        }
        source.sendFailure(Component.translatable("commands.boreholes.not_found",radius)); return 0;
    }
}
