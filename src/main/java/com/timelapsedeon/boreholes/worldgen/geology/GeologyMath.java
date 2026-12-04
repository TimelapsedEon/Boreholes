package com.timelapsedeon.boreholes.worldgen.geology;

import com.timelapsedeon.boreholes.worldgen.Formation;
import com.timelapsedeon.boreholes.worldgen.SurfaceFormation;

/** Pure geological policy: no Minecraft runtime dependencies. */
public final class GeologyMath {
    private GeologyMath() {}
    public enum Layer { STONE, ANDESITE, DIORITE, GRANITE, BASALT, TUFF }
    public static int layerIndex(int x,int y,int z,int uplift,long salt) {
        // Tilt and warp gently; taper the displacement toward the surrounding ground.
        double warp=4.0*SurfaceFormation.noise(x/45.0,z/45.0,salt)
            +1.5*SurfaceFormation.noise(x/17.0,z/17.0,salt^0x7BL);
        double tilted=y-uplift*0.45+warp;
        return (int)Math.floor(tilted/5.5);
    }
    public static Layer layer(int index,long salt,boolean volcanic) {
        double roll=Formation.hash01(0,index,0,salt^0xB4A9L);
        if(volcanic && roll<0.22) return Layer.BASALT;
        if(volcanic && roll<0.40) return Layer.TUFF;
        if(roll<0.53) return Layer.STONE;
        if(roll<0.70) return Layer.ANDESITE;
        if(roll<0.85) return Layer.DIORITE;
        return Layer.GRANITE;
    }
    public static int deficit(int referenceOre,int referenceRock,int targetRock,int existing) {
        if(referenceRock<=0||targetRock<=0) return 0;
        return Math.max(0,(int)Math.round((double)referenceOre*targetRock/referenceRock)-existing);
    }
}
