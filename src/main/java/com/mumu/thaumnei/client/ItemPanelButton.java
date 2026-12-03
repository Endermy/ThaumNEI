package com.mumu.thaumnei.client;

import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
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

import codechicken.nei.Button;
import codechicken.nei.ItemPanels;
import codechicken.nei.PositionedStack;
import codechicken.nei.Widget;
import codechicken.nei.WidgetContainer;
import codechicken.nei.ItemQuantityField;
import codechicken.nei.LayoutManager;
import codechicken.nei.guihook.GuiContainerManager;
import codechicken.nei.recipe.GuiRecipe;
import codechicken.nei.recipe.GuiRecipeButton;
import codechicken.nei.recipe.widget.RecipeWidget;
import thaumcraft.common.config.ConfigItems;

/**
 * 固定挂在 NEI 数量控件「+」号下面的那本魔导手册。
 *
 * <p>
 * 位置固定，所以不需要算格子坐标：鼠标悬停任意物品（NEI 物品面板 / 书签 / 背包槽位）就把那件物品
 * 记成目标，按钮上显示它对应的研究，点一下跳过去。目标保留 15 秒，够你把鼠标挪下来。
 */
public final class ItemPanelButton {

    private static final int SIZE = 16;
    /** 目标物品保留多久（毫秒） */
    private static final long TARGET_TTL_MS = 15000L;

    private static final Set<String> LOGGED_PATHS = new HashSet<String>();
    private static int logBudget = 6;

    private static ItemStack target;
    private static ResearchLink link;
    private static long targetAt;
    private static int buttonX;
    private static int buttonY;
    private static boolean drawn;
    private static String lastAnchor = "?";

    private ItemPanelButton() {}

    private static boolean inside(int mouseX, int mouseY) {
        return mouseX >= buttonX && mouseX < buttonX + SIZE && mouseY >= buttonY && mouseY < buttonY + SIZE;
    }

    private static int clamp(int v, int min, int max) {
        if (max < min) return min;
        return v < min ? min : (v > max ? max : v);
    }

    private static String name(ItemStack stack) {
        if (stack == null) return "null";
        try {
            return stack.getDisplayName();
        } catch (Throwable t) {
            return String.valueOf(stack.getItem());
        }
    }

    /** 四层探测，只要能拿到「鼠标下是什么物品」就行，不需要坐标 */
    private static ItemStack stackUnderMouse(GuiContainer gui, int mouseX, int mouseY) {
        try {
            if (ItemPanels.itemPanel != null) {
                ItemStack stack = ItemPanels.itemPanel.getStackMouseOver(mouseX, mouseY);
                if (stack != null) return stack;
            }
        } catch (Throwable ignored) {
            // 继续下一层
        }
        try {
            if (ItemPanels.bookmarkPanel != null) {
                ItemStack stack = ItemPanels.bookmarkPanel.getStackMouseOver(mouseX, mouseY);
                if (stack != null) return stack;
            }
        } catch (Throwable ignored) {
            // 继续下一层
        }
        try {
            ItemStack stack = LayoutManager.instance()
                .getStackUnderMouse(gui, mouseX, mouseY);
            if (stack != null) return stack;
        } catch (Throwable ignored) {
            // 继续下一层
        }
        try {
            return GuiContainerManager.getStackMouseOver(gui);
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** 三条渲染路径统一入口 */
    public static void render(GuiContainer gui, int mouseX, int mouseY, String source) {
        try {
            update(gui, mouseX, mouseY);
            draw(gui, mouseX, mouseY);
        } catch (Throwable t) {
            // 不能让绘制异常影响游戏
        }
        logOnce(source, gui, mouseX, mouseY);
    }

    private static void update(GuiContainer gui, int mouseX, int mouseY) {
        drawn = false;
        if (!Config.showNeiButton) return;

        // 1) 配方界面：挂到右侧按钮列最下面那个（就是覆盖合成表的 + / - 那一列）的下方
        GuiRecipeButton column = recipeColumnBottom();
        if (column != null) {
            buttonX = clamp(column.xPosition + (column.width - SIZE) / 2, 2, gui.width - SIZE - 2);
            buttonY = clamp(column.yPosition + column.height + 2, 2, gui.height - SIZE - 2);
            lastAnchor = "recipeColumn@" + column.getClass().getSimpleName();

            ItemStack output = recipeResult(column);
            if (output != null) {
                target = output;
                link = ResearchIndex.pick(output);
                targetAt = System.currentTimeMillis();
            }
            drawn = true;
            return;
        }

        // 2) 其它界面：跟着鼠标下悬停的物品
        ItemStack hovered = stackUnderMouse(gui, mouseX, mouseY);
        if (hovered != null) {
            if (target != hovered) {
                target = hovered;
                link = ResearchIndex.pick(hovered);
            }
            targetAt = System.currentTimeMillis();
        } else if (target != null && System.currentTimeMillis() - targetAt > TARGET_TTL_MS) {
            target = null;
            link = null;
        }

        // 3) 锚点：NEI 数量控件的 + 号正下方；贴到屏幕底边就改放上方
        int x;
        int y;
        boolean anchored = false;
        try {
            Button plus = LayoutManager.more;
            if (plus != null && plus.w > 0) {
                x = plus.x + plus.w - SIZE;
                y = plus.y + plus.h + 2;
                lastAnchor = "more";
                if (y + SIZE > gui.height - 2) y = plus.y - SIZE - 2;
                buttonX = clamp(x, 2, gui.width - SIZE - 2);
                buttonY = clamp(y, 2, gui.height - SIZE - 2);
                anchored = true;
            } else {
                ItemQuantityField quantity = LayoutManager.quantity;
                if (quantity != null && quantity.w > 0) {
                    x = quantity.x + quantity.w - SIZE;
                    y = quantity.y + quantity.h + 2;
                    lastAnchor = "quantity";
                    if (y + SIZE > gui.height - 2) y = quantity.y - SIZE - 2;
                    buttonX = clamp(x, 2, gui.width - SIZE - 2);
                    buttonY = clamp(y, 2, gui.height - SIZE - 2);
                    anchored = true;
                }
            }
        } catch (Throwable ignored) {
            // 退回右下角
        }
        if (!anchored) {
            lastAnchor = "corner";
            buttonX = clamp(gui.width - SIZE - 6, 2, gui.width - SIZE - 2);
            buttonY = clamp(gui.height - SIZE - 24, 2, gui.height - SIZE - 2);
        }
        drawn = true;
    }

    private static Object readField(Object obj, String name) {
        for (Class<?> c = obj.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                Field field = c.getDeclaredField(name);
                field.setAccessible(true);
                return field.get(obj);
            } catch (NoSuchFieldException ignored) {
                // 往父类找
            } catch (Throwable t) {
                return null;
            }
        }
        return null;
    }

    /** 配方界面右侧按钮列最下面那个按钮；不是配方界面就返回 null */
    private static GuiRecipeButton recipeColumnBottom() {
        try {
            GuiScreen screen = Minecraft.getMinecraft().currentScreen;
            if (!(screen instanceof GuiRecipe)) return null;

            Object container = readField(screen, "container");
            if (!(container instanceof WidgetContainer)) return null;

            List<Widget> widgets = ((WidgetContainer) container).getWidgets();
            if (widgets == null) return null;

            for (Widget widget : widgets) {
                if (!(widget instanceof RecipeWidget)) continue;
                List<GuiRecipeButton> buttons = ((RecipeWidget) widget).getRecipeButtons();
                if (buttons == null || buttons.isEmpty()) continue;

                GuiRecipeButton best = null;
                for (GuiRecipeButton button : buttons) {
                    if (button == null) continue;
                    if (best == null || button.yPosition > best.yPosition) best = button;
                }
                if (best != null) return best;
            }
        } catch (Throwable ignored) {
            // 版本差异就算了，退回其它锚点
        }
        return null;
    }

    /** 这个按钮对应的配方产物 */
    private static ItemStack recipeResult(GuiRecipeButton button) {
        try {
            PositionedStack stack = button.handlerRef.handler.getResultStack(button.handlerRef.recipeIndex);
            return stack == null ? null : stack.item;
        } catch (Throwable t) {
            return null;
        }
    }

    private static void draw(GuiContainer gui, int mouseX, int mouseY) {
        if (!drawn) return;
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
            if (icon != null) {
                GL11.glEnable(GL11.GL_DEPTH_TEST);
                RenderHelper.enableGUIStandardItemLighting();
                if (!known) GL11.glColor4f(0.35F, 0.35F, 0.35F, 1.0F);
                GuiContainerManager.drawItem(buttonX, buttonY, icon, true, "");
                RenderHelper.disableStandardItemLighting();
                GL11.glDisable(GL11.GL_LIGHTING);
                GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            }

            if (hovered) {
                drawLabel();
            }
        } catch (Throwable t) {
            // 静默
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
    }

    private static void drawLabel() {
        String text;
        int color;
        if (link != null) {
            try {
                text = link.research.getName();
            } catch (Throwable t) {
                text = link.research.key;
            }
            color = 0xFFE8C46A;
        } else if (target != null) {
            text = name(target) + " \u2014 \u6ca1\u6709\u5bf9\u5e94\u7684\u795e\u79d8\u7814\u7a76";
            color = 0xFFAAAAAA;
        } else {
            text = "\u5148\u628a\u9f20\u6807\u653e\u5230\u7269\u54c1\u4e0a";
            color = 0xFFAAAAAA;
        }

        FontRenderer font = Minecraft.getMinecraft().fontRenderer;
        int w = font.getStringWidth(text);
        int x = buttonX + SIZE - w;
        int y = buttonY - 12;
        if (y < 2) y = buttonY + SIZE + 3;
        if (x < 2) x = 2;

        Gui.drawRect(x - 3, y - 3, x + w + 3, y + 9, 0xC0101010);
        font.drawStringWithShadow(text, x, y, color);
    }

    /** 返回 true 表示这次点击被按钮吃掉了 */
    public static boolean click(int mouseX, int mouseY) {
        if (!drawn || !inside(mouseX, mouseY)) return false;

        if (link == null) {
            chat(
                EnumChatFormatting.GRAY + "[ThaumNEI] "
                    + (target == null ? "\u5148\u628a\u9f20\u6807\u653e\u5230\u7269\u54c1\u4e0a"
                        : EnumChatFormatting.WHITE + name(target) + EnumChatFormatting.GRAY + " 没有对应的神秘研究"));
            return true;
        }

        ResearchGuiOpener.open(link);
        return true;
    }

    private static void logOnce(String source, GuiContainer gui, int mouseX, int mouseY) {
        try {
            if (logBudget <= 0 || !LOGGED_PATHS.add(source)) return;
            logBudget--;
            ThaumNEI.LOG.info(
                "[ThaumNEI] 按钮 via {} gui={} mouse=({},{}) 位置=({},{}) 锚点={} 目标={} 研究={}",
                source,
                gui.getClass()
                    .getSimpleName(),
                mouseX,
                mouseY,
                buttonX,
                buttonY,
                lastAnchor,
                name(target),
                link == null ? "无" : link.key());
        } catch (Throwable ignored) {
            // 诊断失败无所谓
        }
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
        return drawn;
    }

    public static ItemStack getTarget() {
        return target;
    }

    public static ResearchLink getLink() {
        return link;
    }
}
