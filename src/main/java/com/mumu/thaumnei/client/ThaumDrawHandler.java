package com.mumu.thaumnei.client;

import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.inventory.Slot;

import codechicken.nei.guihook.IContainerDrawHandler;

public class ThaumDrawHandler implements IContainerDrawHandler {

    @Override
    public void onPreDraw(GuiContainer gui) {}

    @Override
    public void renderObjects(GuiContainer gui, int mousex, int mousey) {
        try {
            ItemPanelButton.update(gui, mousex, mousey);
            ItemPanelButton.draw(gui, mousex, mousey);
        } catch (Throwable t) {
            // 任何异常都不能把 NEI 的绘制流程带崩
        }
    }

    @Override
    public void postRenderObjects(GuiContainer gui, int mousex, int mousey) {}

    @Override
    public void renderSlotUnderlay(GuiContainer gui, Slot slot) {}

    @Override
    public void renderSlotOverlay(GuiContainer gui, Slot slot) {}
}
