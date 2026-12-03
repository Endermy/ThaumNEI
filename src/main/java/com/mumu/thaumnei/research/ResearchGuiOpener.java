package com.mumu.thaumnei.research;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

import net.minecraft.client.Minecraft;

import com.mumu.thaumnei.Config;
import com.mumu.thaumnei.ThaumNEI;
import com.mumu.thaumnei.client.ResearchOverlay;

import thaumcraft.api.research.ResearchItem;
import thaumcraft.api.research.ResearchPage;
import thaumcraft.client.gui.GuiResearchBrowser;
import thaumcraft.client.gui.GuiResearchRecipe;

/**
 * 负责把玩家「送」到魔导手册里的正确位置。
 *
 * <ul>
 * <li>已完成：直接打开该研究的内容页 {@link GuiResearchRecipe}（图2）</li>
 * <li>已解锁未完成 / 隐藏：打开底图 {@link GuiResearchBrowser}，并把镜头居中到该研究（图3）</li>
 * </ul>
 */
public final class ResearchGuiOpener {

    private static Field categoryField;
    private static boolean categoryFieldResolved;

    private ResearchGuiOpener() {}

    public static void open(ResearchLink link) {
        if (link == null || link.research == null) return;

        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return;

        ResearchItem research = link.research;
        ResearchState state = PlayerResearch.state(research);
        int pageCount = pageCount(research);

        if (state == ResearchState.COMPLETED && pageCount > 0) {
            int page = Config.jumpToRecipePage ? clampPage(pageCount, link.page) : 0;
            ResearchOverlay.clear();
            mc.displayGuiScreen(new GuiResearchRecipe(research, page, mapX(research), mapY(research)));
            return;
        }

        boolean categoryOk = setCategory(research.category);
        GuiResearchBrowser browser = new GuiResearchBrowser(mapX(research), mapY(research));
        mc.displayGuiScreen(browser);

        if (categoryOk) {
            ResearchOverlay.mark(research, state, browser);
        } else {
            ResearchOverlay.clear();
        }
    }

    /** 魔导手册底图坐标：让 displayColumn/displayRow 处的图标落在视窗正中 */
    public static double mapX(ResearchItem research) {
        return research.displayColumn * 24 - 82;
    }

    public static double mapY(ResearchItem research) {
        return research.displayRow * 24 - 70;
    }

    private static int pageCount(ResearchItem research) {
        ResearchPage[] pages = research.getPages();
        return pages == null ? 0 : pages.length;
    }

    private static int clampPage(int count, int page) {
        int p = page;
        if (p < 0) p = 0;
        if (p > count - 1) p = count - 1;
        if ((p & 1) == 1) p--;
        int maxStart = count - 2;
        if (maxStart < 0) maxStart = 0;
        if ((maxStart & 1) == 1) maxStart--;
        if (p > maxStart) p = maxStart;
        return p < 0 ? 0 : p;
    }

    /**
     * {@code GuiResearchBrowser.selectedCategory} 是私有的静态字段，只能反射改。
     * 找不到就退化成「停在手册当前打开的分类」，不会崩。
     */
    private static boolean setCategory(String category) {
        if (category == null) return false;
        try {
            if (!categoryFieldResolved) {
                categoryFieldResolved = true;
                Field field = null;
                try {
                    field = GuiResearchBrowser.class.getDeclaredField("selectedCategory");
                } catch (NoSuchFieldException ignored) {
                    // 换个名字的话就按类型找
                }
                if (field == null) {
                    for (Field candidate : GuiResearchBrowser.class.getDeclaredFields()) {
                        if (candidate.getType() == String.class && Modifier.isStatic(candidate.getModifiers())
                            && !Modifier.isFinal(candidate.getModifiers())) {
                            field = candidate;
                            break;
                        }
                    }
                }
                if (field != null) {
                    field.setAccessible(true);
                    categoryField = field;
                }
            }
            if (categoryField == null) return false;
            categoryField.set(null, category);
            return true;
        } catch (Throwable t) {
            categoryField = null;
            ThaumNEI.LOG.warn("[ThaumNEI] 切换魔导手册分类失败，将停留在当前分类", t);
            return false;
        }
    }
}
