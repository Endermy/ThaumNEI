package com.mumu.thaumnei;

import com.mumu.thaumnei.client.NeiHooks;

import codechicken.nei.api.IConfigureNEI;

/**
 * NEI 插件入口。
 *
 * <p>
 * NEI 会扫描 classpath 里所有「类名以 NEI 开头、以 Config 结尾」且实现了 {@link IConfigureNEI} 的类，
 * 并且只在 NEI 存在时才会调用 {@link #loadConfig()}。
 */
public class NEIThaumNEIConfig implements IConfigureNEI {

    @Override
    public void loadConfig() {
        try {
            NeiHooks.install();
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
