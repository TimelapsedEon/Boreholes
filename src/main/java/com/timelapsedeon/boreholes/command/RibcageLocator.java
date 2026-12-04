package com.timelapsedeon.boreholes.command;

import com.timelapsedeon.boreholes.worldgen.fossil.RibcagePlan;
import com.timelapsedeon.boreholes.worldgen.fossil.RibcagePlacement;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;

final class RibcageLocator {
    private RibcageLocator() {}
    static int locate(CommandSourceStack source,String kind,int radius,NoiseBasedChunkGenerator generator,boolean teleport) {
        var level=source.getLevel();
        if(!level.dimension().equals(Level.OVERWORLD)) {
            source.sendFailure(Component.translatable("commands.boreholes.unsupported"));return 0;
        }
        var noise=level.getChunkSource().randomState();
        int x=(int)Math.floor(source.getPosition().x),z=(int)Math.floor(source.getPosition().z);
        int range=radius,cell=RibcagePlan.CELL;
        RibcagePlan nearest=null; int base=0;double best=Double.POSITIVE_INFINITY;
        for(int cx=Math.floorDiv(x-range,cell);cx<=Math.floorDiv(x+range,cell);cx++)
            for(int cz=Math.floorDiv(z-range,cell);cz<=Math.floorDiv(z+range,cell);cz++) {
                var plan=RibcagePlan.candidate(level.getSeed(),cx,cz);
                if(plan==null||(!kind.equals("ribcage")&&!kind.equals("ribcage_"+plan.pose().name().toLowerCase(java.util.Locale.ROOT)))) continue;
                double distance=Math.hypot(plan.x()-x,plan.z()-z);
                if(distance>range||distance>=best||!SearchHistory.eligible(source,kind,plan.x(),plan.z(),teleport)) continue;
                int b=RibcagePlacement.base(plan,level.getSeed(),generator,level,noise);
                if(b==Integer.MIN_VALUE) continue;
                nearest=plan;best=distance;base=b;
            }
        if(nearest==null) {source.sendFailure(Component.translatable("commands.boreholes.not_found",range));return 0;}
        return FormationArrival.report(source,kind,nearest.x(),nearest.model(base).top(),nearest.z(),(int)Math.round(best),teleport);
    }
}
