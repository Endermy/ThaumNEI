package com.mumu.thaumnei.client;

import java.util.List;

import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;

import com.mumu.thaumnei.Config;
import com.mumu.thaumnei.research.ResearchLink;
import com.mumu.thaumnei.util.Lang;

import codechicken.nei.guihook.IContainerTooltipHandler;

/**
 * 在 NEI 物品 tooltip 末尾加一行提示，告诉玩家这本书存在。
 */
public class ThaumTooltipHandler implements IContainerTooltipHandler {

    @Override
    public List<String> handleTooltip(GuiContainer gui, int mousex, int mousey, List<String> currenttip) {
        return currenttip;
    }

    @Override
    public List<String> handleItemDisplayName(GuiContainer gui, ItemStack itemstack, List<String> currenttip) {
        return currenttip;
    }

    @Override
    public List<String> handleItemTooltip(GuiContainer gui, ItemStack itemstack, int mousex, int mousey,
        List<String> currenttip) {
        if (!Config.showTooltipHint || itemstack == null || currenttip == null) return currenttip;
        if (!ItemPanelButton.isVisible()) return currenttip;

        ResearchLink link = ItemPanelButton.getLink();
        if (link == null) return currenttip;

        String hint = Lang.get("thaumnei.tip.book", "\u25b6 \u5de6\u4fa7\u4e66\u672c\uff1a\u67e5\u770b\u5bf9\u5e94\u7684\u795e\u79d8\u7814\u7a76");
        currenttip.add(EnumChatFormatting.DARK_GRAY + "" + EnumChatFormatting.ITALIC + hint);
        return currenttip;
    }
}
