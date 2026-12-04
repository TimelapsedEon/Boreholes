package com.timelapsedeon.boreholes.worldgen;

/** Deterministic sparse ore pockets; independent of worldgen RNG and chunk order. */
public final class WallOres {
    private WallOres() {}
    public enum Ore { NONE, COAL, COPPER, IRON, GOLD, LAPIS, REDSTONE, DIAMOND }
    public static Ore select(int x, int y, int z, long salt) {
        int cx=Math.floorDiv(x,3), cy=Math.floorDiv(y,3), cz=Math.floorDiv(z,3);
        if (Formation.hash01(cx,cy,cz,salt^0x0E5A31L)>=0.025) return Ore.NONE;
        if (Formation.hash01(x,y,z,salt^0x11A07L)>=0.65) return Ore.NONE;
        double r=Formation.hash01(cx,cy,cz,salt^0xABC79L);
        if(y<=-16 && r<0.025) return Ore.DIAMOND;
        if(y<=16 && r<0.12) return Ore.REDSTONE;
        if(y<=32 && r<0.23) return Ore.GOLD;
        if(y>=-32 && y<=64 && r<0.33) return Ore.LAPIS;
        if(y>=-16 && y<=112 && r<0.59) return Ore.COPPER;
        if(y>=0 && r<0.84) return Ore.COAL;
        return Ore.IRON;
    }
}
