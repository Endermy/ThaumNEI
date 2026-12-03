# ThaumNEI Bridge

给 **GTNH 1.7.10 + Thaumcraft 4.2.3.5** 用的补丁 mod：在 NEI 物品面板里给每个"有研究"的物品加一本书，点它直接跳到魔导手册里对应的研究。

## 功能

| 物品的研究状态 | 点击书本后 |
| --- | --- |
| 已完成 | 直接打开该研究的内容页（`GuiResearchRecipe`），并翻到展示这件物品配方的那一页 |
| 已解锁但没做完（地图上灰色闪烁的那个） | 打开它所属分类的底图（`GuiResearchBrowser`），镜头居中到该研究，并画一个脉冲框标出来 |
| 隐藏 / 失落 / 前置没满足 | 同上，另外在图标位置打上"**隐藏的研究**"字样 |

物品 → 研究的对应关系在第一次悬停时自动扫描建立，来源依次是：

1. 研究页面里展示的配方产物（奥术合成 / 坩埚 / 注魔 / 普通合成，含数组形式的复合配方页）
2. 研究图标本身就是物品的（`ResearchItem.icon_item`）
3. 研究的扫描触发物（`getItemTriggers()`）
4. 全局配方表 `ThaumcraftApi.getCraftingRecipes()` 里带 research 字段的配方

因为所有本体和附属（神秘工匠 TT、禁忌魔法、秘银、傀儡学、Automagy、Witching Gadgets……）注册研究时最终都进同一个 `ResearchCategories`，所以**不需要为每个附属单独写适配**。

## 交互

- 鼠标停在 NEI 物品面板里的物品上 → 物品格子左边出现一本小书
- **金色书** = 有对应的神秘研究；**灰色书** = 没有（点它会在聊天栏说一句）
- 直接把光标挪过去点就行（书本会保持显示 2.5 秒，够你挪过去）
- 悬停书本时会在旁边显示研究名字
- 书本永远画在格子**外面**，不会影响正常取物品

## 装完不显示？按这个顺序查

1. **确认 jar 真的在 `mods/` 里**，并且是 `thaumnei-1.0.1.jar`（不是 `-dev` / `-sources`）。
2. 启动后打开 `logs/latest.log`，搜索 `ThaumNEI`：
   - `[ThaumNEI] NEI 挂钩注册完成` 或 `已在 postInit 兜底注册` → 挂钩成功
   - 什么都没有 → mod 根本没加载（jar 位置不对 / 被启动器隔离）
   - `NEI 挂钩注册失败` + 堆栈 → 把那段发我
3. 进游戏后第一次把鼠标悬停在 NEI 物品面板的物品上，聊天栏会出一行：
   `[ThaumNEI] 已就绪：N 种物品可跳转神秘研究`
   - 有这行 = 索引建好了，N 就是能跳转的物品数
   - 没有这行 = 画面没走到我们的绘制回调（GUI 不是 `GuiContainer`，或 NEI 面板被隐藏）
4. 拿这几个必中的物品试：**魔导手册自己**、神秘锭、研究台、奥术工作台、坩埚。

能跳转的物品范围 = 在魔导手册任意研究页上出现过的产物 + 研究图标 + 扫描触发物。纯格雷科技物品没有神秘研究，只会显示灰书，这是正常的。

## 构建

只支持 GTNH 那套构建环境（RetroFuturaGradle + GTNH Gradle 约定），需要 **JDK 25**（`.java-version` 里写的就是 25，Gradle wrapper 是 9.7.1）。

```bash
cd ThaumNEI
./gradlew build
```

产物：`build/libs/thaumnei-1.0.1.jar`（不带 `-sources` / `-dev` 的那个）。

版本号取自 git tag（`git describe`），没有 tag 就会变成 `NO-GIT-TAG-SET`；想换版本号就 `git tag 1.0.1` 再构建。

第一次构建会很慢：要下 Minecraft 1.7.10、Forge 10.13.4.1614、Thaumcraft dev jar、NEI dev jar，还要反编译 Minecraft。之后的构建都是秒级。

想在开发环境里直接跑：

```bash
./gradlew runClient
```

（`runClient` 需要你在 `dependencies.gradle` 里补上 GTNH 的其它前置，比如 GTNHLib；只测本 mod 的话 Thaumcraft + NEI + CodeChickenCore 已经够了。）

## 安装

丢进 `mods/` 即可，客户端 mod，服务端不用装（装了也不会加载——所有代码都走 `@SideOnly` 客户端 + NEI 客户端插件）。硬依赖 Thaumcraft，软依赖 NEI（NEI 不在就不会注册任何东西）。

## 配置

`config/ThaumNEI.cfg`：

```cfg
client {
    # 在 NEI 物品面板显示通往魔导手册的按钮
    B:showNeiButton=true
    # 已解锁研究：直接翻到展示该物品配方的那一页
    B:jumpToRecipePage=true
    # 在 NEI 的 tooltip 里提示该物品对应的研究
    B:showTooltipHint=true
}
```

## 实现要点

- 挂钩全部通过 NEI 自己的 API：`GuiContainerManager.addDrawHandler / addInputHandler / addTooltipHandler`，插件类名必须叫 `NEIxxxConfig` 才会被 NEI 扫到（`com.mumu.thaumnei.NEIThaumNEIConfig`）。
- 输入处理器用 `addFirst` 插到 `inputHandlers` 队首——NEI 的 `LayoutManager` 会先消费物品面板上的点击，排在它后面就永远收不到。
- `GuiResearchBrowser.selectedCategory` 是私有静态字段，没别的公开办法切分类，只能反射；反射失败就退化成"停在你上次看的分类"，不会崩。
- 隐藏研究的标注位置照抄 `GuiResearchBrowser.genResearchBackground()` 的公式，`guiMapX/guiMapY` 用反射读，读不到就不画。
- 判断"解锁没解锁"用的是 `Thaumcraft.proxy.playerKnowledge.researchCompleted`，规则和 `GuiResearchBrowser` 内部完全一致（含 `@key` 的"窥探过"标记）。

## 目录

```
src/main/java/com/mumu/thaumnei/
├── ThaumNEI.java                 入口
├── ClientProxy.java              注册 Forge 事件
├── NEIThaumNEIConfig.java        NEI 插件入口（挂钩注册）
├── Config.java                   配置
├── client/
│   ├── ItemPanelButton.java      NEI 物品面板上的书（画 + 点击）
│   ├── ThaumDrawHandler.java     每帧更新并绘制
│   ├── ThaumInputHandler.java    抢左键
│   ├── ThaumTooltipHandler.java  tooltip 提示
│   └── ResearchOverlay.java      魔导手册底图上的脉冲框 / "隐藏的研究"
├── research/
│   ├── ResearchIndex.java        物品 -> 研究 反查表
│   ├── ResearchLink.java         一条关联
│   ├── ResearchState.java        已完成 / 可见 / 隐藏
│   ├── PlayerResearch.java       读玩家研究进度
│   └── ResearchGuiOpener.java    打开哪个 GUI、居中到哪
└── util/Lang.java
```
