package com.mumu.thaumnei;

import com.mumu.thaumnei.client.ThaumDrawHandler;
import com.mumu.thaumnei.client.ThaumInputHandler;
import com.mumu.thaumnei.client.ThaumTooltipHandler;

import codechicken.nei.api.IConfigureNEI;
import codechicken.nei.guihook.GuiContainerManager;

/**
 * NEI 插件入口。
 *
 * <p>
 * NEI 会扫描 classpath 里所有「类名以 NEI 开头、以 Config 结尾」且实现了 {@link IConfigureNEI} 的类，
 * 并且只在 NEI 存在时才会调用 {@link #loadConfig()}，包成插件是最稳妥的接法。
 */
public class NEIThaumNEIConfig implements IConfigureNEI {

    @Override
    public void loadConfig() {
        try {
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

            ThaumNEI.LOG.info("[ThaumNEI] NEI 挂钩注册完成");
        } catch (Throwable t) {
            ThaumNEI.LOG.error("[ThaumNEI] NEI 挂钩注册失败", t);
        }
    }

    @Override
    public String getName() {
        return ThaumNEI.NAME;
    }

    @Override
    public String getVersion() {
        return ThaumNEI.VERSION;
    }
}
