package com.timelapsedeon.boreholes.command;

import com.timelapsedeon.boreholes.worldgen.nether.NetherPlan;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;

final class NetherLocator {
    private NetherLocator(){}
    static int locate(CommandSourceStack source,String kind,int radius,NoiseBasedChunkGenerator generator,boolean teleport){
        var level=source.getLevel();
        if(!level.dimension().equals(Level.NETHER)){
            source.sendFailure(Component.translatable("commands.boreholes.unsupported"));return 0;
        }
        NetherPlan.Kind k=null;
        for(var option:NetherPlan.Kind.values())if(option.id.equals(kind))k=option;
        if(k==null)return 0;
        int x=(int)Math.floor(source.getPosition().x),z=(int)Math.floor(source.getPosition().z),range=radius*16;
        var noise=level.getChunkSource().randomState();NetherPlan best=null;double distance=Double.POSITIVE_INFINITY;
        for(int cx=Math.floorDiv(x-range,k.cell);cx<=Math.floorDiv(x+range,k.cell);cx++)
            for(int cz=Math.floorDiv(z-range,k.cell);cz<=Math.floorDiv(z+range,k.cell);cz++){
                var p=NetherPlan.candidate(level.getSeed(),k,cx,cz,generator,level,noise);
                if(p==null)continue;
                double d=Math.hypot(x-p.x(),z-p.z());
                if(d<=range&&d<distance){best=p;distance=d;}
            }
        if(best==null){source.sendFailure(Component.translatable("commands.boreholes.not_found",range));return 0;}
        final var p=best;
        source.sendSuccess(()->Component.translatable("commands.boreholes.nether_found",p.x(),p.y(),p.z()),false);
        if(teleport){
            var player=source.getPlayer();
            if(player==null||!player.isSpectator()){
                source.sendFailure(Component.translatable("commands.boreholes.nether_spectator"));return 0;
            }
            if(!level.getWorldBorder().isWithinBounds(new net.minecraft.core.BlockPos(p.x(),p.y(),p.z())))return 0;
            level.getChunk(p.x()>>4,p.z()>>4);
            player.teleportTo(p.x()+.5,p.y()+.5,p.z()+.5);
        }
        return 1;
    }
}
