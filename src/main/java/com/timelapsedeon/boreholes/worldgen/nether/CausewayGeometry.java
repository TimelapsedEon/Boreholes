package com.timelapsedeon.boreholes.worldgen.nether;

import com.timelapsedeon.boreholes.worldgen.Formation;

/** Cardinal, rising deck, patterned piers and incomplete continuation. */
public final class CausewayGeometry {
    private CausewayGeometry(){}
    public static int width(long salt){return 7+2*(int)(3*Formation.hash01(0,0,0,salt));}
    public static int rise(int u){int a=Math.max(0,u);return (int)Math.floor(.15*a+.0015*a*a);}
    public static int lastSupport(int span){return (span/10+2)*10;}
    public static boolean deck(NetherPlan p,int u,int v){
        if(u<-3||u>p.extent()||Math.abs(v)>width(p.salt())/2)return false;
        if(!p.variant())return u<p.extent()||Math.abs(v)<width(p.salt())/2;
        if(u<p.extent()*.66)return true;
        double damage=.10+.62*(u-p.extent()*.66)/(p.extent()*.34);
        return Formation.hash01(u,0,v,p.salt()^0xE2A1L)>=damage;
    }
    public static boolean rail(NetherPlan p,int u,int v){
        return Math.abs(v)==width(p.salt())/2&&deck(p,u,v)&&
            (u<p.extent()*.55||Formation.hash01(u,1,v,p.salt()^0x41EL)>(p.variant()?.55:.15));
    }
}
