package com.mumu.thaumnei.research;

/**
 * 玩家对某个研究的进度状态。
 */
public enum ResearchState {

    /** 已完成，可以翻页 */
    COMPLETED(300),
    /** 已解锁但还没做完，在手册地图上能看到（灰色闪烁） */
    VISIBLE(200),
    /** 隐藏 / 失落 / 未满足前置，地图上完全不显示 */
    HIDDEN(100);

    public final int weight;

    ResearchState(int weight) {
        this.weight = weight;
    }
}
