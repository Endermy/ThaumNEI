package com.mumu.thaumnei;

import com.mumu.thaumnei.client.ButtonOverlay;
import com.mumu.thaumnei.client.NeiHooks;
import com.mumu.thaumnei.client.ResearchOverlay;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.common.MinecraftForge;

public class ClientProxy extends CommonProxy {

    @Override
    public void preInit(FMLPreInitializationEvent event) {
        super.preInit(event);
    }

    @Override
    public void init(FMLInitializationEvent event) {
        super.init(event);
        MinecraftForge.EVENT_BUS.register(new ResearchOverlay());
        MinecraftForge.EVENT_BUS.register(new ButtonOverlay());
    }

    @Override
    public void postInit(FMLPostInitializationEvent event) {
        super.postInit(event);

        if (!Loader.isModLoaded("NotEnoughItems")) {
            ThaumNEI.LOG.warn("[ThaumNEI] 没装 NEI，书本按钮不会出现");
            return;
        }
        try {
            if (!NeiHooks.isInstalled()) {
                NeiHooks.install();
                ThaumNEI.LOG.info("[ThaumNEI] 已在 postInit 兜底注册 NEI 挂钩");
            }
        } catch (Throwable t) {
            ThaumNEI.LOG.error("[ThaumNEI] 兜底注册 NEI 挂钩失败", t);
        }
    }
}
