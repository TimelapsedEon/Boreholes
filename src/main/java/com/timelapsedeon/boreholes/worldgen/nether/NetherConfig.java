package com.timelapsedeon.boreholes.worldgen.nether;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class NetherConfig {
    public enum HeartSize {
        SMALL(11,15,9), MEDIUM(19,23,15), LARGE(27,33,21);
        public final int width,height,depth;
        HeartSize(int width,int height,int depth) {this.width=width;this.height=height;this.depth=depth;}
    }
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.EnumValue<HeartSize> HEART_SIZE;
    public static final ModConfigSpec.DoubleValue QUARTZ_GROWTH, GEODE_LAVA;
    static {
        var b=new ModConfigSpec.Builder();
        HEART_SIZE=b.comment("Fixed heart model size. Change before exploring new chunks; no retrogen.")
            .defineEnum("heartSize",HeartSize.MEDIUM);
        QUARTZ_GROWTH=b.defineInRange("quartzGrowthChance",0.20,0.0,1.0);
        GEODE_LAVA=b.defineInRange("geodeLavaChance",0.75,0.0,1.0);
        SPEC=b.build();
    }
    private NetherConfig() {}
}
