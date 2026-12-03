package com.mumu.thaumnei;

import java.io.File;

import net.minecraftforge.common.config.Configuration;

/**
 * 配置文件：config/ThaumNEI.cfg
 */
public final class Config {

    /** 是否在 NEI 物品面板里显示"打开研究"按钮 */
    public static boolean showNeiButton = true;
    /** 已解锁的研究：直接跳到"显示该物品配方的那一页" */
    public static boolean jumpToRecipePage = true;
    /** 未知物品没有对应研究时，是否在 tooltip 里提示 */
    public static boolean showTooltipHint = true;

    private Config() {}

    public static void load(File file) {
        Configuration cfg = new Configuration(file);
        try {
            cfg.load();
            showNeiButton = cfg.getBoolean("showNeiButton", "client", true, "在 NEI 物品面板显示通往魔导手册的按钮");
            jumpToRecipePage = cfg
                .getBoolean("jumpToRecipePage", "client", true, "已解锁研究：直接翻到展示该物品配方的那一页");
            showTooltipHint = cfg.getBoolean("showTooltipHint", "client", true, "在 NEI 的 tooltip 里提示该物品对应的研究");
        } catch (Exception e) {
            ThaumNEI.LOG.error("[ThaumNEI] 读取配置失败", e);
        } finally {
            if (cfg.hasChanged()) cfg.save();
        }
    }
}
