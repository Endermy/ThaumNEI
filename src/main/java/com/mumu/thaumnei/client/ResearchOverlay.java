package com.mumu.thaumnei.client;

import java.lang.reflect.Field;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.MathHelper;

import org.lwjgl.opengl.GL11;

import com.mumu.thaumnei.ThaumNEI;
import com.mumu.thaumnei.research.ResearchState;
import com.mumu.thaumnei.util.Lang;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import thaumcraft.api.research.ResearchCategories;
import thaumcraft.api.research.ResearchCategoryList;
import thaumcraft.api.research.ResearchItem;
import thaumcraft.client.gui.GuiResearchBrowser;

/**
 * 打开魔导手册底图后，在目标研究的位置画一个脉冲框；
 * 如果该研究是隐藏的，再打上「隐藏的研究」字样。
 *
 * <p>
 * 位置公式照抄 {@code GuiResearchBrowser.genResearchBackground()}：
 * <pre>
 *   x = (width - 256) / 2 + 16 + displayColumn * 24 - clamp(guiMapX)
 *   y = (height - 230) / 2 + 17 + displayRow * 24 - clamp(guiMapY)
 * </pre>
 */
public class ResearchOverlay {

    private static final int PANE_W = 256;
    private static final int PANE_H = 230;

    private static ResearchItem target;
    private static ResearchState state;
    private static GuiScreen owner;

    private static Field fieldMapX;
    private static Field fieldMapY;
    private static boolean reflectFailed;
    private static double mapX;
    private static double mapY;

    public static void mark(ResearchItem research, ResearchState researchState, GuiScreen screen) {
        target = research;
        state = researchState;
        owner = screen;
    }

    public static void clear() {
        target = null;
        owner = null;
    }

    @SubscribeEvent
    public void onDraw(GuiScreenEvent.DrawScreenEvent.Post event) {
        if (target == null || owner == null) return;

        GuiScreen gui = event.gui;
        if (gui != owner) {
            clear();
            return;
        }
        if (!(gui instanceof GuiResearchBrowser)) {
            clear();
            return;
        }
        try {
            render((GuiResearchBrowser) gui);
        } catch (Throwable t) {
            clear();
        }
    }

    private void render(GuiResearchBrowser gui) {
        ResearchCategoryList category = ResearchCategories.getResearchList(target.category);
        if (category == null) return;
        if (!readScroll(gui)) return;

        int top = category.minDisplayColumn * 24 - 85;
        int left = category.minDisplayRow * 24 - 112;
        int bottom = category.maxDisplayColumn * 24 - 112;
        int right = category.maxDisplayRow * 24 - 61;

        int vx = MathHelper.floor_double(mapX);
        int vy = MathHelper.floor_double(mapY);
        if (vx < top) vx = top;
        if (vx >= bottom) vx = bottom - 1;
        if (vy < left) vy = left;
        if (vy >= right) vy = right - 1;

        int x = (gui.width - PANE_W) / 2 + 16 + target.displayColumn * 24 - vx;
        int y = (gui.height - PANE_H) / 2 + 17 + target.displayRow * 24 - vy;

        long now = System.currentTimeMillis();
        float pulse = (float) (Math.sin(now % 1400L / 1400.0D * Math.PI * 2.0D) * 0.5D + 0.5D);
        int alpha = (int) (0x55 + 0x9F * pulse);
        int color = (alpha << 24) | 0xFFC040;

        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glPushMatrix();
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);

        // 24x24 的脉冲框，正好套住研究图标
        Gui.drawRect(x - 2, y - 2, x + 26, y + 1, color);
        Gui.drawRect(x - 2, y + 23, x + 26, y + 26, color);
        Gui.drawRect(x - 2, y - 2, x + 1, y + 26, color);
        Gui.drawRect(x + 23, y - 2, x + 26, y + 26, color);

        if (state == ResearchState.HIDDEN) {
            String text = Lang.get("thaumnei.research.hidden", "\u9690\u85cf\u7684\u7814\u7a76");
            FontRenderer font = Minecraft.getMinecraft().fontRenderer;
            int w = font.getStringWidth(text);
            int tx = x + 12 - w / 2;
            int ty = y + 30;
            if (ty > gui.height - 14) ty = y - 14;

            Gui.drawRect(tx - 4, ty - 2, tx + w + 4, ty + 10, 0xC0101010);
            font.drawStringWithShadow(text, tx, ty, 0xFFFF6060);
        }

        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        GL11.glPopMatrix();
        GL11.glPopAttrib();
    }

    private static boolean readScroll(GuiResearchBrowser gui) {
        if (reflectFailed) return false;
        try {
            if (fieldMapX == null) {
                fieldMapX = GuiResearchBrowser.class.getDeclaredField("guiMapX");
                fieldMapX.setAccessible(true);
                fieldMapY = GuiResearchBrowser.class.getDeclaredField("guiMapY");
                fieldMapY.setAccessible(true);
            }
            mapX = fieldMapX.getDouble(gui);
            mapY = fieldMapY.getDouble(gui);
            return true;
        } catch (Throwable t) {
            reflectFailed = true;
            ThaumNEI.LOG.warn("[ThaumNEI] 读取魔导手册滚动位置失败，不再标注研究位置", t);
            return false;
        }
    }
}
