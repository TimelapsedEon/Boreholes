package com.timelapsedeon.boreholes.command;

import com.timelapsedeon.boreholes.worldgen.terrain.TerrainQueries;

import com.timelapsedeon.boreholes.worldgen.SurfaceFormation;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;

final class SurfaceFormationLocator {
    private SurfaceFormationLocator() {}
    static int locate(CommandSourceStack source,String kind,int radius,NoiseBasedChunkGenerator generator,boolean teleport) {
        ServerLevel level=source.getLevel();
        if(!level.dimension().equals(Level.OVERWORLD)) {
            source.sendFailure(Component.translatable("commands.boreholes.unsupported")); return 0;
        }
        var noise=level.getChunkSource().randomState();
        int sx=(int)Math.floor(source.getPosition().x),sz=(int)Math.floor(source.getPosition().z);
        int range=radius, cell=SurfaceFormation.CELL;
        SurfaceFormation.Kind wanted=switch(kind) {
            case "crater" -> SurfaceFormation.Kind.IMPACT;
            case "caldera","caldera_lava","caldera_dry" -> SurfaceFormation.Kind.CALDERA;
            default -> SurfaceFormation.Kind.TEPUI;
        };
        SurfaceFormation best=null;
        double dist=Double.POSITIVE_INFINITY;
        int height=0;
        for(int cx=Math.floorDiv(sx-range,cell);cx<=Math.floorDiv(sx+range,cell);cx++)
            for(int cz=Math.floorDiv(sz-range,cell);cz<=Math.floorDiv(sz+range,cell);cz++) {
                var plan=SurfaceFormation.candidate(level.getSeed(),cx,cz);
                if(plan==null || plan.kind()!=wanted) continue;
                if(kind.equals("caldera_lava")&&!plan.lava() || kind.equals("caldera_dry")&&plan.lava()) continue;
                double d=Math.hypot(plan.x()-sx,plan.z()-sz);
                if(d>range || d>=dist || !SearchHistory.eligible(source,kind,plan.x(),plan.z(),teleport)) continue;
                var terrain=plan.terrain((x,z)->TerrainQueries.height(generator,x,z,level,noise));
                if(!plan.eligible(terrain,generator.getSeaLevel(),level.getMinBuildHeight(),level.getMaxBuildHeight())) continue;
                int base=plan.reference(terrain);
                best=plan; dist=d; height=plan.target(plan.x(),plan.z(),base,terrain.center());
                if(plan.lavaColumn(plan.x(),plan.z())) height=Math.max(height,plan.poolLevel(base)+1);
            }
        if(best==null) {
            source.sendFailure(Component.translatable("commands.boreholes.not_found",range)); return 0;
        }
        int x=best.x(),z=best.z(),y=height,blocks=(int)Math.round(dist);
        return FormationArrival.report(source,kind,x,y,z,blocks,teleport);
    }
}
