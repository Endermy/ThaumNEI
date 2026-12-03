package com.mumu.thaumnei.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.item.ItemStack;

import org.lwjgl.opengl.GL11;

import com.mumu.thaumnei.Config;
import com.mumu.thaumnei.research.ResearchGuiOpener;
import com.mumu.thaumnei.research.ResearchIndex;
import com.mumu.thaumnei.research.ResearchLink;

import codechicken.lib.vec.Rectangle4i;
import codechicken.nei.ItemPanel;
import codechicken.nei.ItemPanels;
import codechicken.nei.guihook.GuiContainerManager;
import thaumcraft.common.config.ConfigItems;

/**
 * NEI 物品面板左上角那本「魔导手册」小按钮：画出来 + 记住是哪个物品 + 处理点击。
 */
public final class ItemPanelButton {

    private static final int SIZE = 16;
    /** 鼠标离开物品后按钮还保留多久（毫秒），方便把光标挪过去点它 */
    private static final long LINGER_MS = 2500L;

    private static ItemStack target;
    private static int buttonX;
    private static int buttonY;
    private static long lastSeen;
    private static boolean active;
    private static boolean visible;

    private ItemPanelButton() {}

    private static boolean inside(int mouseX, int mouseY) {
        return mouseX >= buttonX && mouseX < buttonX + SIZE && mouseY >= buttonY && mouseY < buttonY + SIZE;
    }

    private static int clamp(int v, int min, int max) {
        if (max < min) return min;
        return v < min ? min : (v > max ? max : v);
    }

    private static ItemPanel.ItemPanelSlot slotUnderMouse(int mouseX, int mouseY) {
        try {
            ItemPanel panel = ItemPanels.itemPanel;
            if (panel == null) return null;
            return panel.getSlotMouseOver(mouseX, mouseY);
        } catch (Throwable t) {
            return null;
        }
    }

    /** 每帧更新按钮位置/可见性 */
    public static void update(GuiContainer gui, int mouseX, int mouseY) {
        visible = false;
        if (!Config.showNeiButton) {
            active = false;
            return;
        }

        ItemPanel.ItemPanelSlot slot = slotUnderMouse(mouseX, mouseY);
        if (slot != null && slot.item != null) {
            ResearchLink link = ResearchIndex.pick(slot.item);
            if (link == null) {
                // 悬停在跟神秘学无关的物品上：立刻收掉，别让上一件物品的书残留
                active = false;
                target = null;
                return;
            }

            Rectangle4i rect;
            try {
                rect = ItemPanels.itemPanel.getGrid()
                    .getSlotRect(slot.slotIndex);
            } catch (Throwable t) {
                return;
            }
            int bx = rect.x - 20;
            if (bx < 2) bx = rect.x + 18;
            buttonX = clamp(bx, 2, gui.width - SIZE - 2);
            buttonY = clamp(rect.y, 2, gui.height - SIZE - 2);

            target = slot.item;
            lastSeen = System.currentTimeMillis();
            active = true;
            visible = true;
            return;
        }

        // 光标已经离开物品（挪到按钮上），按钮再保留一会儿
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

        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glPushMatrix();
        try {
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            Gui.drawRect(
                buttonX - 1,
                buttonY - 1,
                buttonX + SIZE + 1,
                buttonY + SIZE + 1,
                hovered ? 0xFFE8C46A : 0xFF3A2F1B);
            Gui.drawRect(buttonX, buttonY, buttonX + SIZE, buttonY + SIZE, 0xCC120E06);

            ItemStack icon;
            try {
                icon = new ItemStack(ConfigItems.itemThaumonomicon);
            } catch (Throwable t) {
                icon = target;
            }
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            RenderHelper.enableGUIStandardItemLighting();
            GuiContainerManager.drawItem(buttonX, buttonY, icon, true, "");
            RenderHelper.disableStandardItemLighting();
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);

            if (hovered) {
                drawLabel(gui, mouseX, mouseY);
            }
        } catch (Throwable t) {
            // 绘制异常不能影响游戏，静默忽略
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
    }

    private static void drawLabel(GuiContainer gui, int mouseX, int mouseY) {
        ResearchLink link = ResearchIndex.pick(target);
        if (link == null) return;

        String text;
        try {
            text = link.research.getName();
        } catch (Throwable t) {
            text = link.research.key;
        }
        if (text == null || text.isEmpty()) return;

        FontRenderer font = Minecraft.getMinecraft().fontRenderer;
        int w = font.getStringWidth(text);
        int x = buttonX - w - 6;
        int y = buttonY + 4;
        if (x < 2) x = buttonX + SIZE + 6;

        Gui.drawRect(x - 3, y - 3, x + w + 3, y + 9, 0xC0101010);
        font.drawStringWithShadow(text, x, y, 0xFFE8C46A);
    }

    /** 返回 true 表示这次点击被按钮吃掉了 */
    public static boolean click(int mouseX, int mouseY) {
        if (!visible || target == null || !inside(mouseX, mouseY)) return false;
        ResearchLink link = ResearchIndex.pick(target);
        if (link == null) return false;

        active = false;
        visible = false;
        ResearchGuiOpener.open(link);
        return true;
    }

    public static boolean isVisible() {
        return visible;
    }

    public static ItemStack getTarget() {
        return target;
    }
}
