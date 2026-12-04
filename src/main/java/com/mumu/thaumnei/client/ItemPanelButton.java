package com.mumu.thaumnei.client;

import java.lang.reflect.Field;
import java.util.List;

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

import codechicken.nei.PositionedStack;
import codechicken.nei.Widget;
import codechicken.nei.WidgetContainer;
import codechicken.nei.guihook.GuiContainerManager;
import codechicken.nei.recipe.GuiRecipe;
import codechicken.nei.recipe.GuiRecipeButton;
import codechicken.nei.recipe.widget.RecipeWidget;
import thaumcraft.common.config.ConfigItems;

/**
 * 只在 NEI 配方界面里出现的一本书，挂在右侧按钮列（合成表覆盖 / 配方变种 + -）最下面那颗按钮的正下方。
 *
 * <p>
 * 目标物品固定是「当前这条配方的产物」，不需要悬停，所以配方界面之外一概不画按钮。
 */
public final class ItemPanelButton {

    private static final int SIZE = 12;

    private static final class ColumnHit {

        final RecipeWidget widget;
        final GuiRecipeButton button;

        ColumnHit(RecipeWidget widget, GuiRecipeButton button) {
            this.widget = widget;
            this.button = button;
        }
    }

    private static ItemStack target;
    private static ResearchLink link;
    private static int buttonX;
    private static int buttonY;
    private static boolean drawn;
    private static boolean logged;
    private static boolean announced;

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

    public static void render(GuiContainer gui, int mouseX, int mouseY, String source) {
        try {
            update(gui);
            draw(mouseX, mouseY);
        } catch (Throwable t) {
            // 不影响游戏
        }
    }

    private static void update(GuiContainer gui) {
        drawn = false;
        if (!Config.showNeiButton) return;

        ColumnHit column = recipeColumn();
        if (column == null) return;

        // GuiRecipeButton 的 x/y 是 RecipeWidget 的局部坐标，要加上 widget 自己的绝对位置
        int absX = column.widget.x + column.button.xPosition;
        int absY = column.widget.y + column.button.yPosition;

        buttonX = clamp(absX + (column.button.width - SIZE) / 2, 2, gui.width - SIZE - 2);
        buttonY = clamp(absY + column.button.height + 2, 2, gui.height - SIZE - 2);

        // 安全网：算出来的位置跑到屏幕左半边（说明坐标空间又猜错了），就退回右下角，
        // 至少保证按钮可见、能用，而不是飞到一个莫名其妙的地方
        if (buttonX < gui.width / 2) {
            buttonX = clamp(gui.width - SIZE - 8, 2, gui.width - SIZE - 2);
            buttonY = clamp(gui.height - SIZE - 8, 2, gui.height - SIZE - 2);
        }

        ItemStack output = recipeResult(column.button);
        if (output != null) {
            target = output;
            link = ResearchIndex.pick(output);
        } else {
            target = null;
            link = null;
        }
        drawn = true;

        if (!announced) {
            announced = true;
            chat(EnumChatFormatting.GRAY + "[ThaumNEI] v" + ThaumNEI.VERSION + " 已生效（配方界面按钮）");
        }

        if (!logged) {
            logged = true;
            ThaumNEI.LOG.info(
                "[ThaumNEI] 配方按钮列 -> {} 局部({},{}) widget=({},{}) 绝对({},{}) size {}x{}，书放在({},{})，产物={}，研究={}",
                column.button.getClass()
                    .getSimpleName(),
                column.button.xPosition,
                column.button.yPosition,
                column.widget.x,
                column.widget.y,
                absX,
                absY,
                column.button.width,
                column.button.height,
                buttonX,
                buttonY,
                name(output),
                link == null ? "无" : link.key());
        }
    }

    private static void draw(int mouseX, int mouseY) {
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
                GL11.glPushMatrix();
                GL11.glTranslatef(buttonX, buttonY, 0.0F);
                float scale = (float) SIZE / 16.0F;
                GL11.glScalef(scale, scale, 1.0F);
                GuiContainerManager.drawItem(0, 0, icon, true, "");
                GL11.glPopMatrix();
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
            text = "\u8fd9\u6761\u914d\u65b9\u6ca1\u6709\u5bf9\u5e94\u7684\u795e\u79d8\u7814\u7a76";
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

    public static boolean click(int mouseX, int mouseY) {
        if (!drawn || !inside(mouseX, mouseY)) return false;

        if (link == null) {
            chat(
                EnumChatFormatting.GRAY + "[ThaumNEI] "
                    + (target == null ? "\u8fd9\u6761\u914d\u65b9\u6ca1\u6709\u5bf9\u5e94\u7684\u795e\u79d8\u7814\u7a76"
                        : EnumChatFormatting.WHITE + name(target) + EnumChatFormatting.GRAY + " 没有对应的神秘研究"));
            return true;
        }

        ResearchGuiOpener.open(link);
        return true;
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

    /** 配方界面右侧按钮列里最下面那颗按钮（就是标签为 + 的合成表覆盖按钮）；不是配方界面就返回 null */
    private static ColumnHit recipeColumn() {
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
                if (best != null) return new ColumnHit((RecipeWidget) widget, best);
            }
        } catch (Throwable ignored) {
            // 版本差异就算了
        }
        return null;
    }

    /** 这颗按钮对应的配方产物 */
    private static ItemStack recipeResult(GuiRecipeButton button) {
        try {
            PositionedStack stack = button.handlerRef.handler.getResultStack(button.handlerRef.recipeIndex);
            return stack == null ? null : stack.item;
        } catch (Throwable t) {
            return null;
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
