package com.mumu.thaumnei.research;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;

import thaumcraft.api.research.ResearchCategories;
import thaumcraft.api.research.ResearchItem;
import thaumcraft.common.Thaumcraft;

/**
 * 客户端读取「当前玩家已完成的研究」。判断规则和魔导手册 {@code GuiResearchBrowser} 完全一致：
 *
 * <ul>
 * <li>{@code key} 在列表里 -> 已完成</li>
 * <li>{@code @key} 在列表里 -> 隐藏研究被「窥探」到了，地图上会显示</li>
 * <li>isLost / isHidden / isConcealed+前置没满足 -> 地图上不显示</li>
 * </ul>
 */
public final class PlayerResearch {

    private PlayerResearch() {}

    /** 当前玩家已完成的研究 key 列表，可能为 null（数据还没同步下来） */
    public static ArrayList<String> completed() {
        EntityPlayer player = Minecraft.getMinecraft().thePlayer;
        if (player == null) return null;
        if (Thaumcraft.proxy == null || Thaumcraft.proxy.playerKnowledge == null) return null;
        try {
            return Thaumcraft.proxy.playerKnowledge.researchCompleted.get(player.getCommandSenderName());
        } catch (Throwable t) {
            return null;
        }
    }

    public static ResearchState state(ResearchItem research) {
        if (research == null) return ResearchState.HIDDEN;
        ArrayList<String> done = completed();
        if (done == null) return ResearchState.HIDDEN;

        if (done.contains(research.key)) return ResearchState.COMPLETED;

        boolean peeked = done.contains("@" + research.key);
        if (research.isLost()) return ResearchState.HIDDEN;
        if (research.isHidden() && !peeked) return ResearchState.HIDDEN;
        if (research.isConcealed() && !canUnlock(research, done)) return ResearchState.HIDDEN;
        return ResearchState.VISIBLE;
    }

    public static boolean canUnlock(ResearchItem research, List<String> done) {
        if (research.parents != null) {
            for (String key : research.parents) {
                ResearchItem parent = ResearchCategories.getResearch(key);
                if (parent != null && !done.contains(parent.key)) return false;
            }
        }
        if (research.parentsHidden != null) {
            for (String key : research.parentsHidden) {
                ResearchItem parent = ResearchCategories.getResearch(key);
                if (parent != null && !done.contains(parent.key)) return false;
            }
        }
        return true;
    }
}
