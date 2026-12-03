package com.mumu.thaumnei;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.SidedProxy;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;

@Mod(
    modid = ThaumNEI.MODID,
    name = ThaumNEI.NAME,
    version = ThaumNEI.VERSION,
    acceptedMinecraftVersions = "[1.7.10]",
    dependencies = "required-after:Thaumcraft; after:NotEnoughItems")
public class ThaumNEI {

    public static final String MODID = "thaumnei";
    public static final String NAME = "ThaumNEI Bridge";
    public static final String VERSION = "1.0.3";
    public static final Logger LOG = LogManager.getLogger(MODID);

    @SidedProxy(clientSide = "com.mumu.thaumnei.ClientProxy", serverSide = "com.mumu.thaumnei.CommonProxy")
    public static CommonProxy proxy;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        proxy.preInit(event);
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        proxy.init(event);
    }

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        proxy.postInit(event);
    }
}
