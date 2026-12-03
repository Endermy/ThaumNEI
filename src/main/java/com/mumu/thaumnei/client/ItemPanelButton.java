package com.mumu.thaumnei.client;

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
 * NEI 面板旁边那本「魔导手册」小按钮：画出来 + 记住是哪个物品 + 处理点击。
 *
 * <p>
 * 悬停目标按顺序查：物品面板 → 书签面板 → NEI 其它控件。书签面板同样是个
 * {@link PanelWidget}，玩家搜完东西顺手点书签是很常见的路径，只认物品面板会漏。
 *
 * <p>
 * 按钮永远画在格子**外面**，所以点它不会影响正常取物品。
 */
public final class ItemPanelButton {

    private static final int SIZE = 16;
    /** 鼠标离开物品后按钮还保留多久（毫秒），方便把光标挪过去点它 */
    private static final long LINGER_MS = 2500L;

    private static ItemStack target;
    /** 可能为 null：物品没有对应研究 */
    private static ResearchLink link;
    private static int buttonX;
    private static int buttonY;
    private static long lastSeen;
    private static boolean active;
    private static boolean visible;
    private static boolean loggedFirstHit;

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

    /**
     * 只用 NEI 2.3 ~ 2.8 都有的三个方法取「鼠标下的格子」：
     * {@code PanelWidget.getStackMouseOver} / {@code ItemsGrid.getSlotMouseOver} / {@code ItemsGrid.getSlotRect}。
     */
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

        // 其它 NEI 控件：拿得到物品，拿不到格子位置，就贴在光标左上角
        try {
            ItemStack stack = LayoutManager.instance()
                .getStackUnderMouse(gui, mouseX, mouseY);
            if (stack != null) return new Probe(stack, new Rectangle4i(mouseX - 22, mouseY - 4, 18, 18));
        } catch (Throwable ignored) {
            // 老版本没有这个入口
        }
        return null;
    }

    /** 每帧更新按钮位置/可见性 */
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

            if (!loggedFirstHit) {
                loggedFirstHit = true;
                String name;
                try {
                    name = probe.stack.getDisplayName();
                } catch (Throwable t) {
                    name = probe.stack.getUnlocalizedName();
                }
                ThaumNEI.LOG.info("[ThaumNEI] 首次命中悬停物品：{}（研究：{}）", name, found == null ? "无" : found.key());
            }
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

    /** 返回 true 表示这次点击被按钮吃掉了 */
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

        String name;
        try {
            name = stack.getDisplayName();
        } catch (Throwable t) {
            name = stack.getUnlocalizedName();
        }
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
            // 聊天栏异常不影响功能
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
