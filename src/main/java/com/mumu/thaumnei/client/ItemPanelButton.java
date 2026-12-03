package com.mumu.thaumnei.client;

import java.util.HashSet;
import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;

import org.lwjgl.opengl.GL11;

import com.mumu.thaumnei.Config;
import com.mumu.thaumnei.ThaumNEI;
import com.mumu.thaumnei.research.ResearchGuiOpener;
import com.mumu.thaumnei.research.ResearchIndex;
import com.mumu.thaumnei.research.ResearchLink;

import codechicken.lib.vec.Rectangle4i;
import codechicken.nei.ItemPanels;
import codechicken.nei.ItemsGrid;
import codechicken.nei.LayoutManager;
import codechicken.nei.PanelWidget;
import codechicken.nei.guihook.GuiContainerManager;
import thaumcraft.common.config.ConfigItems;

/**
 * NEI 面板旁边那本「魔导手册」小按钮。
 *
 * <p>
 * 绘制入口有三个（NEI 的 renderObjects / postRenderObjects、Forge 的 DrawScreenEvent.Post），
 * 谁先谁后都能画上，同一个状态重复画不会出问题。这样即使某条挂钩没被调用，按钮也能出来。
 */
public final class ItemPanelButton {

    private static final int SIZE = 16;
    private static final long LINGER_MS = 2500L;

    private static final Set<String> LOGGED_PATHS = new HashSet<String>();
    /** 诊断日志预算：只打前若干次，免得刷屏 */
    private static int logBudget = 10;
    private static int renderCalls;
    private static boolean announced;

    private static ItemStack target;
    private static ResearchLink link;
    private static int buttonX;
    private static int buttonY;
    private static long lastSeen;
    private static boolean active;
    private static boolean visible;

    private ItemPanelButton() {}

    private static final class Probe {

        final ItemStack stack;
        final Rectangle4i rect;

        Probe(ItemStack stack, Rectangle4i rect) {
            this.stack = stack;
            this.rect = rect;
        }
    }

    private static boolean inside(int mouseX, int mouseY) {
        return mouseX >= buttonX && mouseX < buttonX + SIZE && mouseY >= buttonY && mouseY < buttonY + SIZE;
    }

    private static int clamp(int v, int min, int max) {
        if (max < min) return min;
        return v < min ? min : (v > max ? max : v);
    }

    @SuppressWarnings("rawtypes")
    private static Probe probePanel(PanelWidget panel, int mouseX, int mouseY) {
        if (panel == null) return null;
        try {
            ItemStack stack = panel.getStackMouseOver(mouseX, mouseY);
            if (stack == null) return null;

            ItemsGrid grid = panel.getGrid();
            if (grid == null) return null;

            ItemsGrid.ItemsGridSlot slot = grid.getSlotMouseOver(mouseX, mouseY);
            if (slot == null) return null;

            Rectangle4i rect = grid.getSlotRect(slot.slotIndex);
            if (rect == null) return null;

            return new Probe(stack, rect);
        } catch (Throwable t) {
            return null;
        }
    }

    private static Probe probeHover(GuiContainer gui, int mouseX, int mouseY) {
        Probe probe = probePanel(ItemPanels.itemPanel, mouseX, mouseY);
        if (probe != null) return probe;

        probe = probePanel(ItemPanels.bookmarkPanel, mouseX, mouseY);
        if (probe != null) return probe;

        try {
            ItemStack stack = LayoutManager.instance()
                .getStackUnderMouse(gui, mouseX, mouseY);
            if (stack != null) return new Probe(stack, new Rectangle4i(mouseX - 22, mouseY - 4, 18, 18));
        } catch (Throwable ignored) {
            // 老版本没有这个入口
        }

        // 最后一层：连 NEI 自己的 objectHandler 链都查一遍（也会包含容器槽位）
        try {
            ItemStack stack = GuiContainerManager.getStackMouseOver(gui);
            if (stack != null) return new Probe(stack, new Rectangle4i(mouseX - 20, mouseY - 22, 18, 18));
        } catch (Throwable ignored) {
            // 忽略
        }
        return null;
    }

    /** 三条渲染路径统一入口 */
    public static void render(GuiContainer gui, int mouseX, int mouseY, String source) {
        try {
            update(gui, mouseX, mouseY);
            draw(gui, mouseX, mouseY);
        } catch (Throwable t) {
            // 不能让绘制异常影响游戏
        }
        renderCalls++;
        if (!announced) {
            announced = true;
            chat(EnumChatFormatting.GRAY + "[ThaumNEI] 渲染挂钩已生效（" + source + "）");
        }
        logOnce(source, gui, mouseX, mouseY);
    }

    private static String name(ItemStack stack) {
        if (stack == null) return "null";
        try {
            return stack.getDisplayName();
        } catch (Throwable t) {
            return String.valueOf(stack.getItem());
        }
    }

    private static void logOnce(String source, GuiContainer gui, int mouseX, int mouseY) {
        try {
            if (logBudget <= 0) return;
            logBudget--;

            StringBuilder sb = new StringBuilder();
            sb.append("[ThaumNEI] 绘制路径 ")
                .append(source)
                .append(" 生效：gui=")
                .append(
                    gui.getClass()
                        .getSimpleName())
                .append(" mouse=(")
                .append(mouseX)
                .append(',')
                .append(mouseY)
                .append(") itemPanel=")
                .append(name(ItemPanels.itemPanel == null ? null : ItemPanels.itemPanel.getStackMouseOver(mouseX, mouseY)))
                .append(" bookmark=")
                .append(
                    name(
                        ItemPanels.bookmarkPanel == null ? null
                            : ItemPanels.bookmarkPanel.getStackMouseOver(mouseX, mouseY)))
                .append(" layout=")
                .append(
                    name(
                        LayoutManager.instance() == null ? null
                            : LayoutManager.instance()
                                .getStackUnderMouse(gui, mouseX, mouseY)))
                .append(" gcm=")
                .append(name(GuiContainerManager.getStackMouseOver(gui)))
                .append(" visible=")
                .append(visible);
            ThaumNEI.LOG.info(sb.toString());
        } catch (Throwable t) {
            ThaumNEI.LOG.info("[ThaumNEI] 绘制路径 {} 生效（诊断异常 {}）", source, t.toString());
        }
    }

    public static void update(GuiContainer gui, int mouseX, int mouseY) {
        visible = false;
        if (!Config.showNeiButton) {
            active = false;
            return;
        }

        Probe probe = probeHover(gui, mouseX, mouseY);
        if (probe != null) {
            ResearchLink found = ResearchIndex.pick(probe.stack);
            if (found == null && !Config.showUnmappedButton) {
                active = false;
                target = null;
                link = null;
                return;
            }

            Rectangle4i rect = probe.rect;
            int bx = rect.x - 20;
            if (bx < 2) bx = rect.x + 18;
            buttonX = clamp(bx, 2, gui.width - SIZE - 2);
            buttonY = clamp(rect.y, 2, gui.height - SIZE - 2);

            target = probe.stack;
            link = found;
            lastSeen = System.currentTimeMillis();
            active = true;
            visible = true;
            return;
        }

        if (active && target != null && System.currentTimeMillis() - lastSeen < LINGER_MS) {
            if (inside(mouseX, mouseY)) lastSeen = System.currentTimeMillis();
            visible = true;
            return;
        }
        active = false;
    }

    public static void draw(GuiContainer gui, int mouseX, int mouseY) {
        if (!visible || target == null) return;
        boolean hovered = inside(mouseX, mouseY);
        boolean known = link != null;

        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glPushMatrix();
        try {
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            int border = known ? (hovered ? 0xFFE8C46A : 0xFF6B5424) : (hovered ? 0xFF8A8A8A : 0xFF3A3A3A);
            Gui.drawRect(buttonX - 1, buttonY - 1, buttonX + SIZE + 1, buttonY + SIZE + 1, border);
            Gui.drawRect(buttonX, buttonY, buttonX + SIZE, buttonY + SIZE, 0xCC120E06);

            ItemStack icon;
            try {
                icon = new ItemStack(ConfigItems.itemThaumonomicon);
            } catch (Throwable t) {
                icon = target;
            }
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            RenderHelper.enableGUIStandardItemLighting();
            if (!known) GL11.glColor4f(0.35F, 0.35F, 0.35F, 1.0F);
            GuiContainerManager.drawItem(buttonX, buttonY, icon, true, "");
            RenderHelper.disableStandardItemLighting();
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);

            if (hovered) {
                drawLabel(mouseX, mouseY);
            }
        } catch (Throwable t) {
            // 静默
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
    }

    private static void drawLabel(int mouseX, int mouseY) {
        String text;
        int color;
        if (link != null) {
            try {
                text = link.research.getName();
            } catch (Throwable t) {
                text = link.research.key;
            }
            color = 0xFFE8C46A;
        } else {
            text = "\u6ca1\u6709\u5bf9\u5e94\u7684\u795e\u79d8\u7814\u7a76";
            color = 0xFFAAAAAA;
        }
        if (text == null || text.isEmpty()) return;

        FontRenderer font = Minecraft.getMinecraft().fontRenderer;
        int w = font.getStringWidth(text);
        int x = buttonX - w - 6;
        int y = buttonY + 4;
        if (x < 2) x = buttonX + SIZE + 6;

        Gui.drawRect(x - 3, y - 3, x + w + 3, y + 9, 0xC0101010);
        font.drawStringWithShadow(text, x, y, color);
    }

    public static boolean click(int mouseX, int mouseY) {
        if (!visible || target == null || !inside(mouseX, mouseY)) return false;

        ResearchLink current = link;
        ItemStack stack = target;
        active = false;
        visible = false;

        if (current != null) {
            ResearchGuiOpener.open(current);
            return true;
        }

        String name = name(stack);
        chat(
            EnumChatFormatting.GRAY + "[ThaumNEI] "
                + EnumChatFormatting.WHITE
                + name
                + EnumChatFormatting.GRAY
                + " 没有对应的神秘研究");
        return true;
    }

    private static void chat(String message) {
        try {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.thePlayer != null) mc.thePlayer.addChatMessage(new ChatComponentText(message));
        } catch (Throwable ignored) {
            // 忽略
        }
    }

    public static boolean isVisible() {
        return visible;
    }

    public static ItemStack getTarget() {
        return target;
    }

    public static ResearchLink getLink() {
        return link;
    }
}
