package com.timelapsedeon.boreholes.command;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;

/** Command-only state; bounded and ephemeral. Never used by worldgen. */
public final class SearchHistory {
    private SearchHistory(){}
    private record Key(String dimension,String kind,boolean teleport){}
    private record Position(int x,int z){}
    private static final Map<ServerPlayer,Map<Key,LinkedHashSet<Position>>> HISTORY=new WeakHashMap<>();
    private static final int LIMIT=128;
    public static boolean outsideExclusion(double x,double z,int px,int pz){
        return Math.hypot(x-px,z-pz)>50;
    }
    private static Key key(CommandSourceStack s,String kind,boolean teleport){
        return new Key(s.getLevel().dimension().location().toString(),kind,teleport);
    }
    static boolean eligible(CommandSourceStack s,String kind,int x,int z,boolean teleport){
        if(!outsideExclusion(s.getPosition().x,s.getPosition().z,x,z))return false;
        if(!(s.getEntity() instanceof ServerPlayer p))return true;
        var map=HISTORY.get(p);
        if(map==null)return true;
        var recent=map.get(key(s,kind,teleport));
        return recent==null||!recent.contains(new Position(x,z));
    }
    static void remember(CommandSourceStack s,String kind,int x,int z,boolean teleport){
        if(!(s.getEntity() instanceof ServerPlayer p))return;
        var recent=HISTORY.computeIfAbsent(p,k->new HashMap<>())
            .computeIfAbsent(key(s,kind,teleport),k->new LinkedHashSet<>());
        recent.add(new Position(x,z));
        if(recent.size()>LIMIT)recent.remove(recent.iterator().next());
    }
}
