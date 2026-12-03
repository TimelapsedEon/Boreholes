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

    static {
        CARVERS.register("excavation", BoreholeCarver::new);
    }

    public Boreholes(IEventBus bus) {
        CARVERS.register(bus);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(this::registerCommands);
    }
    private void registerCommands(net.neoforged.neoforge.event.RegisterCommandsEvent event) {
        com.timelapsedeon.boreholes.command.BoreholeLocator.register(event.getDispatcher());
    }
}
