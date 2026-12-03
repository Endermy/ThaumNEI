package com.mumu.thaumnei.client;

import net.minecraft.client.gui.inventory.GuiContainer;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.client.event.GuiScreenEvent;

/**
 * 不依赖 NEI 的绘制兜底：{@code DrawScreenEvent.Post} 每个 GUI 都会触发。
 * 如果 NEI 的 IContainerDrawHandler 因为版本差异没被调用，按钮照样能画出来。
 */
public class ButtonOverlay {

    @SubscribeEvent
    public void onDraw(GuiScreenEvent.DrawScreenEvent.Post event) {
        if (!(event.gui instanceof GuiContainer)) return;
        try {
            ItemPanelButton.render((GuiContainer) event.gui, event.mouseX, event.mouseY, "forge.DrawScreenEvent.Post");
        } catch (Throwable t) {
            // 忽略
        }
    }
}
