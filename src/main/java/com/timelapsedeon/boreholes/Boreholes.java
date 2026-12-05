package com.timelapsedeon.boreholes;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.carver.WorldCarver;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredRegister;
import com.timelapsedeon.boreholes.worldgen.BoreholeCarver;

@Mod(Boreholes.MOD_ID)
public final class Boreholes {
    public static final String MOD_ID = "boreholes";
    private static final DeferredRegister<WorldCarver<?>> CARVERS =
        DeferredRegister.create(Registries.CARVER, MOD_ID);

    private static final DeferredRegister<net.minecraft.world.level.levelgen.feature.Feature<?>> FEATURES =
        DeferredRegister.create(Registries.FEATURE, MOD_ID);

    static {
        CARVERS.register("excavation", BoreholeCarver::new);
        FEATURES.register("surface_formation", com.timelapsedeon.boreholes.worldgen.SurfaceFormationFeature::new);
        FEATURES.register("nether_formation", com.timelapsedeon.boreholes.worldgen.nether.NetherFeature::new);
        FEATURES.register("end_formation", com.timelapsedeon.boreholes.worldgen.end.EndFeature::new);
        FEATURES.register("ribcage", com.timelapsedeon.boreholes.worldgen.fossil.RibcageFeature::new);
    }

    public Boreholes(IEventBus bus, net.neoforged.fml.ModContainer container) {
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.COMMON, com.timelapsedeon.boreholes.worldgen.nether.NetherConfig.SPEC);
        CARVERS.register(bus);
        FEATURES.register(bus);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(this::registerCommands);
    }
    private void registerCommands(net.neoforged.neoforge.event.RegisterCommandsEvent event) {
        com.timelapsedeon.boreholes.command.BoreholeLocator.register(event.getDispatcher());
    }
}
