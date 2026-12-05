package com.timelapsedeon.boreholes.command;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

/** One arrival policy for clickable locator results and direct teleport commands. */
final class FormationArrival {
    private FormationArrival() {}
    static int report(CommandSourceStack source,String kind,int x,int y,int z,int blocks,boolean teleport) {
        if(teleport){
            int result=arrive(source,x,y,z);
            if(result>0)SearchHistory.remember(source,kind,x,z,true);
            return result;
        }
        SearchHistory.remember(source,kind,x,z,false);
        String command="/execute in "+source.getLevel().dimension().location()+" run boreholes teleport "+x+" "+y+" "+z;
        var coords=Component.literal("["+x+", "+y+", "+z+"]").withStyle(style->style
            .withUnderlined(true).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,command))
            .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,Component.translatable("commands.boreholes.click"))));
        source.sendSuccess(()->Component.translatable("commands.boreholes.clickable_found",coords,blocks),false);
        return Math.max(1,blocks);
    }
    static int arrive(CommandSourceStack source,int x,int predictedY,int z) {
        ServerPlayer player=source.getPlayer();
        var level=source.getLevel();
        if(player==null||player.level()!=level) {
            source.sendFailure(Component.translatable("commands.boreholes.player_only"));return 0;
        }
        if(!level.getWorldBorder().isWithinBounds(new BlockPos(x,0,z))) {
            source.sendFailure(Component.translatable("commands.boreholes.no_arrival"));return 0;
        }
        if(level.dimension().equals(Level.NETHER)||level.dimension().equals(Level.END)){
            if(!player.isSpectator()){
                source.sendFailure(Component.translatable(level.dimension().equals(Level.END)?"commands.boreholes.end_spectator":"commands.boreholes.nether_spectator"));return 0;
            }
            level.getChunk(x>>4,z>>4);
            player.teleportTo(x+.5,Math.max(level.getMinBuildHeight()+1,
                Math.min(level.getMaxBuildHeight()-2,predictedY))+.5,z+.5);
            source.sendSuccess(()->Component.translatable("commands.boreholes.arrived",x,z),false);
            return 1;
        }
        if(!level.dimension().equals(Level.OVERWORLD)){
            source.sendFailure(Component.translatable("commands.boreholes.unsupported"));return 0;
        }
        // Generate the arrival chunk on demand. No player is sent to an unverified solid block.
        level.getChunk(x>>4,z>>4);
        if(player.isCreative()||player.isSpectator()) {
            int top=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z);
            int y=Math.max(predictedY+18,top+18);
            if(player.isCreative()) {player.getAbilities().flying=true;player.onUpdateAbilities();}
            player.teleportTo(x+0.5,Math.min(level.getMaxBuildHeight()+32,y),z+0.5);
            source.sendSuccess(()->Component.translatable("commands.boreholes.arrived",x,z),false);return 1;
        }
        // Survival arrivals use a verified dry, supported landing rather than an aerial drop.
        for(int radius:new int[]{0,16,32,64,96}) {
            int count=radius==0?1:8;
            for(int i=0;i<count;i++) {
                int px=x+(int)Math.round(radius*Math.cos(i*Math.PI/4));
                int pz=z+(int)Math.round(radius*Math.sin(i*Math.PI/4));
                if(!level.getWorldBorder().isWithinBounds(new BlockPos(px,0,pz))) continue;
                level.getChunk(px>>4,pz>>4);
                int y=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,px,pz);
                var pos=new BlockPos(px,y,pz); var floor=pos.below();var block=level.getBlockState(floor);
                if(y<=level.getMinBuildHeight()||y+1>=level.getMaxBuildHeight()
                    ||!block.isFaceSturdy(level,floor,Direction.UP)||!block.getFluidState().isEmpty()
                    ||block.is(Blocks.MAGMA_BLOCK)||block.is(Blocks.CACTUS)||block.is(Blocks.CAMPFIRE)
                    ||block.is(Blocks.SOUL_CAMPFIRE)||block.is(Blocks.POWDER_SNOW)
                    ||!level.getBlockState(pos).isAir()||!level.getBlockState(pos.above()).isAir()) continue;
                player.teleportTo(px+0.5,y,pz+0.5);
                source.sendSuccess(()->Component.translatable("commands.boreholes.arrived",px,pz),false);return 1;
            }
        }
        source.sendFailure(Component.translatable("commands.boreholes.no_arrival"));return 0;
    }
}
