package com.mumu.thaumnei.client;

import codechicken.nei.guihook.GuiContainerManager;

/**
 * NEI 挂钩的唯一安装点，幂等。
 *
 * <p>
 * 两条路都会调它：NEI 的 {@code IConfigureNEI} 插件回调，以及 {@code ClientProxy.postInit}。
 * 只要有一条通就能用；插件扫描出意外时 postInit 会兜底。
 *
 * <p>
 * 这个类只在 NEI 存在时才会被加载（调用方都先做了 {@code Loader.isModLoaded} / 插件回调判断）。
 */
public final class NeiHooks {

    private static boolean installed;

    private NeiHooks() {}

    public static synchronized boolean install() {
        if (installed) return true;

        GuiContainerManager.addTooltipHandler(new ThaumTooltipHandler());
        GuiContainerManager.addDrawHandler(new ThaumDrawHandler());

        // 必须排在 NEI 的 LayoutManager 前面，否则物品面板会先把左键吃掉
        ThaumInputHandler input = new ThaumInputHandler();
        boolean first = false;
        try {
            GuiContainerManager.inputHandlers.addFirst(input);
            first = true;
        } catch (Throwable ignored) {
            // 老版本 NEI 的 list 可能不让插队
        }
        if (!first) GuiContainerManager.addInputHandler(input);

        installed = true;
        return true;
    }

    public static boolean isInstalled() {
        return installed;
    }
}
