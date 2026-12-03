package com.mumu.thaumnei.research;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;

import com.mumu.thaumnei.Config;
import com.mumu.thaumnei.ThaumNEI;

import thaumcraft.api.ThaumcraftApi;
import thaumcraft.api.crafting.CrucibleRecipe;
import thaumcraft.api.crafting.IArcaneRecipe;
import thaumcraft.api.crafting.InfusionRecipe;
import thaumcraft.api.research.ResearchCategories;
import thaumcraft.api.research.ResearchCategoryList;
import thaumcraft.api.research.ResearchItem;
import thaumcraft.api.research.ResearchPage;

/**
 * 物品 -> 研究的反查表。
 *
 * <p>
 * 数据来源（priority 从高到低）：
 * <ol>
 * <li>研究页面里展示的配方产物（{@link ResearchPage#recipeOutput} / {@link ResearchPage#recipe}）</li>
 * <li>研究图标本身是物品的情况（{@link ResearchItem#icon_item}）</li>
 * <li>研究的扫描触发物（{@link ResearchItem#getItemTriggers()}）</li>
 * <li>全局配方表 {@link ThaumcraftApi#getCraftingRecipes()} 里带 research 的配方</li>
 * </ol>
 * 这样神秘 4 本体和所有附属（TT / 禁忌魔法 / 秘银 / 傀儡学…）注册的研究都会被覆盖，
 * 因为它们最终都进同一个 {@link ResearchCategories}。
 */
public final class ResearchIndex {

    private static final Map<Long, List<ResearchLink>> INDEX = new HashMap<Long, List<ResearchLink>>();
    private static boolean built = false;

    private ResearchIndex() {}

    /** 物品和 meta 组成的主键，语义等价于 {@link ItemStack#isItemEqual(ItemStack)}（忽略 NBT） */
    private static long keyOf(ItemStack stack) {
        return ((long) Item.getIdFromItem(stack.getItem()) << 20) | (stack.getItemDamage() & 0xFFFFFL);
    }

    private static synchronized void buildIfNeeded() {
        if (built) return;
        built = true;
        try {
            rebuild();
        } catch (Throwable t) {
            ThaumNEI.LOG.error("[ThaumNEI] 构建研究索引失败", t);
        }
    }

    private static void rebuild() {
        INDEX.clear();

        for (ResearchCategoryList category : ResearchCategories.researchCategories.values()) {
            if (category == null || category.research == null) continue;
            for (ResearchItem research : category.research.values()) {
                indexResearch(research);
            }
        }

        indexGlobalRecipes();

        int researchCount = 0;
        try {
            java.util.Set<String> keys = new java.util.HashSet<String>();
            for (List<ResearchLink> list : INDEX.values()) {
                for (ResearchLink l : list) keys.add(l.research.key);
            }
            researchCount = keys.size();
        } catch (Throwable ignored) {
            // 统计失败不影响功能
        }

        ThaumNEI.LOG.info("[ThaumNEI] 研究索引构建完成：{} 种物品 / {} 条研究", INDEX.size(), researchCount);
        if (Config.chatFeedback) notifyReady(INDEX.size());
    }

    private static void notifyReady(int itemCount) {
        try {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc == null || mc.thePlayer == null) return;
            mc.thePlayer.addChatMessage(
                new ChatComponentText(
                    EnumChatFormatting.GRAY + "[ThaumNEI] "
                        + EnumChatFormatting.WHITE
                        + "\u5df2\u5c31\u7eea\uff1a"
                        + itemCount
                        + " \u79cd\u7269\u54c1\u53ef\u8df3\u8f6c\u795e\u79d8\u7814\u7a76"));
        } catch (Throwable ignored) {
            // 聊天栏异常不影响功能
        }
    }

    private static void indexResearch(ResearchItem research) {
        if (research == null) return;

        ResearchPage[] pages = research.getPages();
        if (pages != null) {
            for (int i = 0; i < pages.length; i++) {
                ResearchPage page = pages[i];
                if (page == null) continue;
                try {
                    if (page.recipeOutput != null) add(page.recipeOutput, research, i, ResearchLink.PRIO_RECIPE);
                    if (page.recipe != null) collect(page.recipe, research, i);
                } catch (Throwable t) {
                    // 单个页面出错不影响整体
                }
            }
        }

        if (research.icon_item != null) {
            add(research.icon_item, research, 0, ResearchLink.PRIO_ICON);
        }

        ItemStack[] triggers = research.getItemTriggers();
        if (triggers != null) {
            for (ItemStack trigger : triggers) {
                add(trigger, research, 0, ResearchLink.PRIO_TRIGGER);
            }
        }
    }

    /** 全局配方表里带 research 的配方（有些配方没有被放进任何一页） */
    private static void indexGlobalRecipes() {
        List<?> recipes;
        try {
            recipes = ThaumcraftApi.getCraftingRecipes();
        } catch (Throwable t) {
            return;
        }
        if (recipes == null) return;

        for (Object recipe : recipes) {
            if (recipe == null) continue;
            String researchKey;
            try {
                if (recipe instanceof CrucibleRecipe) {
                    researchKey = ((CrucibleRecipe) recipe).key;
                } else if (recipe instanceof IArcaneRecipe) {
                    researchKey = ((IArcaneRecipe) recipe).getResearch();
                } else if (recipe instanceof InfusionRecipe) {
                    researchKey = ((InfusionRecipe) recipe).getResearch();
                } else {
                    continue;
                }
            } catch (Throwable t) {
                continue;
            }
            if (researchKey == null) continue;

            ResearchItem research = ResearchCategories.getResearch(researchKey);
            if (research == null) continue;

            List<ItemStack> outputs = new ArrayList<ItemStack>(2);
            collectOutputs(recipe, outputs);
            for (ItemStack out : outputs) {
                if (!hasLink(out, research)) add(out, research, 0, ResearchLink.PRIO_RECIPE);
            }
        }
    }

    private static void collect(Object o, ResearchItem research, int page) {
        if (o == null) return;

        if (o instanceof ItemStack) {
            add((ItemStack) o, research, page, ResearchLink.PRIO_RECIPE);
        } else if (o instanceof IArcaneRecipe) {
            add(((IArcaneRecipe) o).getRecipeOutput(), research, page, ResearchLink.PRIO_RECIPE);
        } else if (o instanceof CrucibleRecipe) {
            add(((CrucibleRecipe) o).getRecipeOutput(), research, page, ResearchLink.PRIO_RECIPE);
        } else if (o instanceof InfusionRecipe) {
            addObject(((InfusionRecipe) o).getRecipeOutput(), research, page);
        } else if (o instanceof IRecipe) {
            add(((IRecipe) o).getRecipeOutput(), research, page, ResearchLink.PRIO_RECIPE);
        } else if (o instanceof Object[]) {
            for (Object element : (Object[]) o) {
                collect(element, research, page);
            }
        }
    }

    private static void collectOutputs(Object o, List<ItemStack> out) {
        if (o instanceof IArcaneRecipe) {
            out.add(((IArcaneRecipe) o).getRecipeOutput());
        } else if (o instanceof CrucibleRecipe) {
            out.add(((CrucibleRecipe) o).getRecipeOutput());
        } else if (o instanceof InfusionRecipe) {
            addObject(((InfusionRecipe) o).getRecipeOutput(), out);
        }
    }

    private static void addObject(Object o, ResearchItem research, int page) {
        if (o instanceof ItemStack) {
            add((ItemStack) o, research, page, ResearchLink.PRIO_RECIPE);
        } else if (o instanceof Object[]) {
            List<ItemStack> tmp = new ArrayList<ItemStack>(2);
            addObject(o, tmp);
            for (ItemStack s : tmp) add(s, research, page, ResearchLink.PRIO_RECIPE);
        }
    }

    private static void addObject(Object o, List<ItemStack> out) {
        if (o instanceof ItemStack) {
            out.add((ItemStack) o);
        } else if (o instanceof Object[]) {
            for (Object e : (Object[]) o) addObject(e, out);
        }
    }

    private static void add(ItemStack output, ResearchItem research, int page, int priority) {
        if (output == null || output.getItem() == null || research == null) return;

        long key = keyOf(output);
        List<ResearchLink> links = INDEX.get(key);
        if (links == null) {
            links = new ArrayList<ResearchLink>(2);
            INDEX.put(key, links);
        }
        for (ResearchLink link : links) {
            if (link.research == research && link.page == page) {
                if (priority > link.priority) link.priority = priority;
                return;
            }
        }
        links.add(new ResearchLink(research, page, priority));
    }

    private static boolean hasLink(ItemStack stack, ResearchItem research) {
        if (stack == null || stack.getItem() == null) return false;
        List<ResearchLink> links = INDEX.get(keyOf(stack));
        if (links == null) return false;
        for (ResearchLink link : links) {
            if (link.research == research) return true;
        }
        return false;
    }

    /**
     * 给一个物品挑一个"最该展示"的研究：已完成 > 可见未完成 > 隐藏，同状态看关联强度。
     */
    public static ResearchLink pick(ItemStack stack) {
        if (stack == null || stack.getItem() == null) return null;
        buildIfNeeded();

        List<ResearchLink> links = INDEX.get(keyOf(stack));
        if (links == null || links.isEmpty()) return null;

        ResearchLink best = null;
        int bestScore = Integer.MIN_VALUE;
        for (ResearchLink link : links) {
            ResearchItem research = link.research;
            if (research == null || research.isVirtual()) continue;
            int score = link.priority + PlayerResearch.state(research).weight;
            if (score > bestScore) {
                bestScore = score;
                best = link;
            }
        }
        return best;
    }
}
