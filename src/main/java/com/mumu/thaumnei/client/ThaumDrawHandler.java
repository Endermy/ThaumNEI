package com.mumu.thaumnei.client;

import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.inventory.Slot;

import codechicken.nei.guihook.IContainerDrawHandler;

public class ThaumDrawHandler implements IContainerDrawHandler {

    @Override
    public void onPreDraw(GuiContainer gui) {}

    @Override
    public void renderObjects(GuiContainer gui, int mousex, int mousey) {
        ItemPanelButton.render(gui, mousex, mousey, "nei.renderObjects");
    }

    @Override
    public void postRenderObjects(GuiContainer gui, int mousex, int mousey) {
        ItemPanelButton.render(gui, mousex, mousey, "nei.postRenderObjects");
    }

    @Override
    public void renderSlotUnderlay(GuiContainer gui, Slot slot) {}

    @Override
    public void renderSlotOverlay(GuiContainer gui, Slot slot) {}
}
