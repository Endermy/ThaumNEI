package com.mumu.thaumnei;

import java.io.File;

import net.minecraftforge.common.config.Configuration;

/**
 * 配置文件：config/ThaumNEI.cfg
 */
public final class Config {

    /** 是否在 NEI 物品面板里显示「打开研究」按钮 */
    public static boolean showNeiButton = true;
    /** 没有对应研究的物品也画一个灰色的书（点它会提示），方便确认 mod 正常工作 */
    public static boolean showUnmappedButton = true;
    /** 已解锁的研究：直接跳到「显示该物品配方的那一页」 */
    public static boolean jumpToRecipePage = true;
    /** 在 NEI 的 tooltip 里提示该物品对应的研究 */
    public static boolean showTooltipHint = true;
    /** 索引建好时在聊天栏报一次数量，用来确认 mod 真的加载了 */
    public static boolean chatFeedback = true;

    private Config() {}

    public static void load(File file) {
        Configuration cfg = new Configuration(file);
        try {
            cfg.load();
            showNeiButton = cfg.getBoolean("showNeiButton", "client", true, "在 NEI 物品面板显示通往魔导手册的按钮");
            showUnmappedButton = cfg.getBoolean(
                "showUnmappedButton",
                "client",
                true,
                "没有对应研究的物品也显示一个灰色书本（点击提示「没有对应的研究」）");
            jumpToRecipePage = cfg
                .getBoolean("jumpToRecipePage", "client", true, "已解锁研究：直接翻到展示该物品配方的那一页");
            showTooltipHint = cfg.getBoolean("showTooltipHint", "client", true, "在 NEI 的 tooltip 里提示该物品对应的研究");
            chatFeedback = cfg.getBoolean("chatFeedback", "client", true, "索引建好时在聊天栏报一次统计");
        } catch (Exception e) {
            ThaumNEI.LOG.error("[ThaumNEI] 读取配置失败", e);
        } finally {
            if (cfg.hasChanged()) cfg.save();
        }
    }
}
