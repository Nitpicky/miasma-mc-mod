package com.nitpicky.miasma;

import com.nitpicky.miasma.command.MiasmaCommands;
import com.nitpicky.miasma.miasma.MiasmaServer;
import com.nitpicky.miasma.net.Net;

import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;

@Mod(MiasmaMod.MODID)
public class MiasmaMod {
    public static final String MODID = "miasma";

    public MiasmaMod(IEventBus modBus, ModContainer container) {
        ModReg.register(modBus);
        container.registerConfig(ModConfig.Type.SERVER, MiasmaConfig.SPEC);
        modBus.addListener(Net::register);
        modBus.addListener(MiasmaMod::tabs);
        MiasmaServer.init(NeoForge.EVENT_BUS);
        NeoForge.EVENT_BUS.addListener(MiasmaCommands::register);
        if (FMLEnvironment.dist == Dist.CLIENT) com.nitpicky.miasma.client.ClientMiasma.init(modBus);
    }

    private static void tabs(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() == CreativeModeTabs.BUILDING_BLOCKS) {
            e.accept(ModReg.HARDSTONE_ITEM.get());
            e.accept(ModReg.DEEPROCK_ITEM.get());
            e.accept(ModReg.ABYSSAL_ROCK_ITEM.get());
        }
        if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            e.accept(ModReg.LANTERN_ITEM.get());
            e.accept(ModReg.SHRINE_ITEM.get());
        }
    }
}
