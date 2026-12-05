package com.timelapsedeon.boreholes.command;
import com.timelapsedeon.boreholes.worldgen.end.EndPlan;
import com.timelapsedeon.boreholes.worldgen.end.EndTerrain;
import com.timelapsedeon.boreholes.worldgen.end.EndMonument;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;

final class EndLocator {
    static int locate(CommandSourceStack source,String kind,int radius,NoiseBasedChunkGenerator gen,boolean teleport){
        var level=source.getLevel();
        if(!level.dimension().equals(Level.END)){source.sendFailure(Component.translatable("commands.boreholes.unsupported"));return 0;}
        int x=(int)Math.floor(source.getPosition().x),z=(int)Math.floor(source.getPosition().z);
        var terrain=new EndTerrain(level.getSeed(),gen,level,level.getChunkSource().randomState());
        boolean whaleKind=kind.equals("void_cetacean")||kind.equals("cetacean_harvest")||kind.equals("cetacean_free");
        boolean monumentKind=kind.equals("silent_orrery")||kind.equals("fractured_halo");
        int cell=whaleKind?EndPlan.WHALE_CELL:monumentKind?EndMonument.CELL:kind.equals("stasis_explosion")?EndPlan.BLAST_CELL:128;
        double best=Double.POSITIVE_INFINITY;int bx=0,by=0,bz=0;
        record Cell(int x,int z,double distance){}
        var cells=new java.util.ArrayList<Cell>();
        for(int cx=Math.floorDiv(x-radius,cell);cx<=Math.floorDiv(x+radius,cell);cx++)for(int cz=Math.floorDiv(z-radius,cell);cz<=Math.floorDiv(z+radius,cell);cz++){
            int a=cx*cell,b=cz*cell;
            double d=Math.hypot(Math.max(0,Math.max(a-x,x-a-cell+1)),Math.max(0,Math.max(b-z,z-b-cell+1)));
            if(d<=radius)cells.add(new Cell(cx,cz,d));
        }
        cells.sort(java.util.Comparator.comparingDouble(Cell::distance));
        for(var q:cells){
            if(q.distance()>best)break;
            int px,py,pz;
            if(whaleKind){
                var model=terrain.whale(q.x(),q.z());
                if(model==null)continue;var w=model.whale();
                if(kind.equals("cetacean_harvest")&&!w.harvest()||kind.equals("cetacean_free")&&w.harvest())continue;
                px=w.x();py=w.y();pz=w.z();
            }else if(monumentKind){
                var p=terrain.monument(q.x(),q.z());
                if(p==null||p.kind()!=(kind.equals("silent_orrery")?EndMonument.Kind.ORRERY:EndMonument.Kind.HALO))continue;
                px=p.x();py=p.y();pz=p.z();
            }else if(kind.equals("stasis_explosion")){
                var b=terrain.blast(q.x(),q.z());if(b==null)continue;px=b.x();py=b.y();pz=b.z();
            }else{
                int a=q.x()*cell,b=q.z()*cell;
                var peaks=terrain.peaks(a,b,a+cell-1,b+cell-1);
                for(var p:peaks){
                    if(p.x()<a||p.x()>=a+cell||p.z()<b||p.z()>=b+cell)continue;
                    double d=Math.hypot(p.x()-x,p.z()-z);
                    if(d<=radius&&d<best&&SearchHistory.eligible(source,kind,p.x(),p.z(),teleport)){best=d;bx=p.x();by=p.base()-p.depth()/2;bz=p.z();}
                }continue;
            }
            double d=Math.hypot(px-x,pz-z);
            if(d<=radius&&d<best&&SearchHistory.eligible(source,kind,px,pz,teleport)){best=d;bx=px;by=py;bz=pz;}
        }
        if(!Double.isFinite(best)){source.sendFailure(Component.translatable("commands.boreholes.not_found",radius));return 0;}
        return FormationArrival.report(source,kind,bx,by,bz,(int)Math.round(best),teleport);
    }
}
