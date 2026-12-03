package com.mumu.thaumnei.research;

import thaumcraft.api.research.ResearchItem;

/**
 * 一条「物品 -> 研究」的关联。
 */
public final class ResearchLink {

    // 优先级：配方输出 > 研究图标 > 扫描触发物
    public static final int PRIO_RECIPE = 10;
    public static final int PRIO_ICON = 6;
    public static final int PRIO_TRIGGER = 2;

    public final ResearchItem research;
    /** 该物品出现在研究的第几页（用于直接翻页） */
    public final int page;
    public int priority;

    public ResearchLink(ResearchItem research, int page, int priority) {
        this.research = research;
        this.page = page;
        this.priority = priority;
    }

    public String key() {
        return research.key;
    }
}
