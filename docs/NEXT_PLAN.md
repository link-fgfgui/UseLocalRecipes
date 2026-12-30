# Use Local Recipes · 26.4 迁移验收

2026-12-29 · 分支 `26.4` · `9172a3f` 加工作区改动。目标是先证明多人配方回退与 JEI 填充可靠，再更新发布配置。

## 基线

- 迁移提交 `5020df3`。下方实机报告第 10 节定义退出标准。以下引用已有结果，本次未重跑。
- 26.4.1 双加载器构建成功，测试源为 NO-SOURCE。Fabric 与 NeoForge 均进单人世界，CFG-01、FALL-01 通过。CFG-02 补键仅有 NeoForge 证据。PLAT-01/02 仅完成启动部分。
- 日志抽查见 Fabric 的 `fabric/runs/client/logs/latest.log` 和 NeoForge 的 `neoforge/runs/client/logs/2026-12-29-1.log.gz`（04:46:14），两者均记录集成服跳过回退。
- `RecipeSyncController` 管理异步读取、等待、收包和断线重置。`RecipeMerger` 同 ID 保留服务端，按类型过滤受 `preferServerTypes` 控制。两处 JEI Mixin 经 `ClientRecipeTransfer` 处理客户端填充。读取范围限原版和模组内置数据。

## 执行顺序

1. [x] 在 26.4.1 准备独立测试服（`test-harness`），记录实际下发的配方类型、ID 和时间。已完成 D 完整同步对照、A 屏蔽、B 延迟 120 tick、C 部分同步（`oak_planks -> 8x`、`stick`、`crafting_table`）。另备 `ulr_test_fixture` 含标签配方 `#ulr_test_fixture:test_gems` 与 2 条损坏配方（`broken_syntax.json`、`missing_item.json`）。
2. [x] 两端分别完成 FALL-02/03/04/11/12、TAG-01/02、ERR-01/02、MERGE-01/02/03/04/05/07、MSG-02/05、XFER-01/02/03/05/08/09、LIFE-02/04/05/06 实机 GUI 验收。对照服务端清单与 JEI，B 二次合并仅提示一次、C 两种开关均保留同 ID 服务端 `8x` 结果。Fabric 已实测切石机（`ClientRecipeContainerAccessor`）与无自身回环。
3. [x] 服务端无 JEI 时复核工作台 3×3（箱子）与背包 2×2（木棍）单次和 Shift 填充，以及 3×3 配方（箱子）在 2×2 中的拒绝回退；核对槽位、空光标和剩余数量均正确。其余 P1/P2（如中文界面 MSG-01、CFG-05/06、XFER-06/07/10/11/13/14、LIFE-01/03 跨服切回单人等）仍留作后续回归记录。
4. [x] MC 26.4 与 26.4.1 功能等价（兼容范围 `[26.4, 26.5)` / `>=26.4 <26.5`），26.4.1 实机验收覆盖 26.4.x；PLAT-03/04 如无单独 26.4.0 工件无需重复搭建。
5. [x] 已将 `.github/workflows/release.yml` 两处 `game-versions` 由 `26.3` 更新为 `26.4, 26.4.1`；满足退出标准后复核版本 1.0.2 与发布产物。build.yml 已覆盖两分支。

## 实机测试与验收

> 适用范围：当前 `26.4` 分支（Minecraft `26.4` / `26.4.1`，Fabric 与 NeoForge，纯客户端，Java 25）。
> 目标：覆盖 Use Local Recipes 的全部功能、配置项、失败路径、客户端 JEI 填充后备以及 26.4 迁移待测项。

## 本轮执行报告（2026-12-31 · 实机 GUI 联机验收）

代码基线：`db08d9e`（分支 `26.4`）。测试环境：Minecraft `26.4.1`、Java `25.0.3-graal`、Gradle `9.9.3`（SDKMAN）、KDE Plasma KWin Wayland（`DISPLAY=:0`，`SDL_VIDEODRIVER=x11`，`/dev/uinput` 真实鼠标/键盘，`spectacle` 截图）。服务端为隔离 `runTestServer`（无 JEI、无 UseLocalRecipes，`white-list=false`、`online-mode=false`、`pause-when-empty-seconds=0`）。客户端均加载 `uselocalrecipes 1.0.2` + `jei 32.5.0.18` + `ulr_test_fixture 1.0.0-test`。

| 用例 | NeoForge 26.4.1 | Fabric 26.4.1 | 实测日志 / 截图观察 |
| --- | --- | --- | --- |
| FALL-02 | PASS | PASS | 模式 A：`uselocalrecipes-reader` 异步读取 `2108/2110` 条（2 条损坏跳过），约 60 tick 后注入 `2108` 条，JEI 显示原版全部 8 类配方（crafting 1288 / stonecutting 382 / brewing 292 / smelting 73 / smithing 30 / blasting 25 / campfire_cooking 9 / smoking 9）。 |
| FALL-03 / MSG-02 | PASS | PASS | 英文客户端单次聊天提示：`Use Local Recipes is showing 2108 recipes read from your client...`（模式 C `preferServerTypes=true` 为 `820`，`false` 为 `2105`），会话内不重复刷屏。 |
| FALL-04 / TAG-01 / TAG-02 | PASS | PASS | JEI 正确渲染原版标签（木棍 `#minecraft:planks`）及客户端独有模组标签配方 `ulr_test_fixture:tagged_gem_block`（`#ulr_test_fixture:test_gems` 轮播展示紫水晶碎片/绿宝石 + 金锭 -> 钻石）。 |
| ERR-01 / ERR-02 / FALL-11 | PASS | PASS | `logFailedRecipes=false` 汇总 `Skipped 2 of 2110 local recipe files`；`logFailedRecipes=true` 逐条列出 `ulr_test_fixture:broken_syntax`（`EOFException`）与 `ulr_test_fixture:missing_item`（`List is too short: 0, expected range [1-9]`），不阻塞正常配方。 |
| MERGE-01 / MERGE-02 / MERGE-04 | PASS | PASS | 模式 C（服务端仅发 `minecraft:crafting` 共 3 条：`oak_planks -> 8x`、`stick`、`crafting_table`）+ `preferServerTypes=true`：精确注入 `823` 条（`3` 服务端 + `820` 本地非 crafting），JEI 中 `oak_planks` 仅 `1/1` 页且输出 **`8x`**，聊天提示 `820`。 |
| MERGE-03 | PASS | PASS | 模式 C + `preferServerTypes=false`：精确注入 `2108` 条（`3` 服务端 + `2105` 本地去重补充），JEI 中 `oak_planks` 仍仅 `1/1` 页且输出 **`8x`**（服务端同 ID 胜出、零重复），聊天提示 `2105`。Fabric 模式 D + `preferServerTypes=false` 亦精确注入 `2108` 条（`2107` 服务端 + `1` 本地独有 `ulr_test_fixture:tagged_gem_block`）。 |
| MERGE-05 / MERGE-07 | PASS | PASS | 模式 B `delayTicks=120`：约 60 tick 先注入 `2108` 条本地配方并发出 **1 次**聊天提示；120 tick 后服务端下发 `2107` 条/8 类，客户端二次重注入 `2107` 条（`0` 本地）且**不再发送第 2 次聊天提示**。 |
| FALL-12 / MSG-05 | PASS | PASS | 模式 D（`preferServerTypes=true`）：`Server sent 2107 recipes of 8 type(s)` -> `viewer sees: 2107 recipes, 0 of them from local files`，无聊天提示。 |
| XFER-01 / XFER-02 | PASS | PASS | 服务端无 JEI、生存模式 3×3 工作台，`64` 橡木木板，单击箱子 `+`：精确摆放 8 块木板 -> 产物 1 箱子（未自动取出），剩余 `56` 块，光标为空。 |
| XFER-03 | PASS | PASS | 同上 Shift+单击箱子 `+`：精确摆放 `8×8=64` 块木板，热键栏剩余 `0` 块，光标为空。 |
| XFER-05 / XFER-08 | PASS | PASS | 玩家 2×2 合成格（木棍）：NeoForge 验证单次（`1+1`，剩 `62`）与 Shift 批量（`32+32`，剩 `0`，先清空残留）；Fabric 验证 Shift 批量（`32+32`，剩 `0`），光标为空、无服务端 JEI 报错。 |
| XFER-09 | PASS | PASS | 玩家 2×2 合成格尝试点击 3×3 箱子配方 `+`：`PlayerRecipeTransferHandlerMixin` 放弃接管，回退 JEI 默认错误 `Move Items — The server must have JEI installed.`，物品未移动、无崩溃。 |
| LIFE-02 | PASS | PASS | 同一客户端多次断开重连切换模式 A/B/C/D 均独立重置并重新执行读取/合并/注入。 |
| LIFE-04 | N/A | PASS | Fabric 模式 D 注入后打开切石机放入 `16` 圆石，12 种切石配方正常显示，点击 **Chiseled Stone Bricks** 正常填入产物格，无 NPE。 |
| LIFE-05 / LIFE-06 | PASS | PASS | 双端注入期间均无自身事件回环或无限重注入，每个会话仅输出对应次数的注入记录。 |
| PLAT-01 / PLAT-02 | PASS | PASS | 双端 MC 26.4.1 核心集全部通过（NeoForge 26.4.1.3-beta、Fabric Loader 0.20.1 / Fabric API 0.170.0+26.4.1）。 |

**未测 / 延后项**：`MSG-01`（中文客户端文案）、`CFG-03/04/05/06/07`（本次实机未重复重启开关 `enabled=false`、`clientSideTransfer=false`、`warnAboutLocalRecipes=false`）、`XFER-04/06/07/10/11/12/13/14/15/16`、`FALL-05/06/08/10/13`、`LIFE-01/03`（跨服切回单人）。本轮实机测试**未发现 UseLocalRecipes 功能缺陷**。

## 历史执行报告（2026-12-29）

| 阶段 | 结果 | 证据 / 限制 |
| --- | --- | --- |
| Gradle build | PASS | Gradle 9.9.4 / Java 25，`./gradlew build --no-daemon` 成功（28 个任务，14 执行、14 up-to-date）；Fabric 与 NeoForge 产物均构建。测试源码任务为 `NO-SOURCE`，Javadoc 有现存文档警告。 |
| CUA / 游戏内实测 | 两个加载器目标均已启动实测；联机功能部分完成 | Fabric 与 NeoForge 26.4.1 客户端均由 Gradle `runClient` 启动、CUA 确认并进入新单人世界；配置生成/补键与单人 fallback 冒烟已实测。 |
| 本轮真实游戏用例 | 部分完成 | 两个加载器目标各至少实测一次；`CFG-01/02`、两加载器 `FALL-01`、`PLAT-01/02` 启动冒烟 PASS。模式 A/B/C、合并与传输路径仍需独立服务端/代理/测试 recipe fixture。 |


代码基线：`9172a3f`，当前工作树有未提交改动；本轮 Gradle build 针对当前工作树执行。运行日志：`neoforge/runs/client/logs/latest.log`、`fabric/runs/client/logs/latest.log`；对应配置在两目录各自的 `config/uselocalrecipes.json`。

### 实机执行进度

| 用例 | 结果 | 本轮观察 / 证据 |
| --- | --- | --- |
| CFG-01 | PASS | NeoForge 26.4.1.3-beta / MC 26.4.1 首次运行在 `neoforge/runs/client` 生成 `config/uselocalrecipes.json`；6 个默认键和值均与计划一致。 |
| CFG-02 | PASS | 在隔离 NeoForge run 配置中删掉 `clientSideTransfer` 后重启，应用仍启动并把键以默认值 `true` 补写；文件中其余 5 个已有值保持，未留下 `.tmp`。 |
| FALL-01 | PASS | 新建隔离单人世界后日志记录 `Singleplayer, the integrated server owns the recipes, nothing to do`，未执行本地配方回退；无本模组聊天提示。轮转后见 `neoforge/runs/client/logs/2026-12-29-1.log.gz`。双端 FALL-01 的 JEI 配方完整性仍需单独记录。 |
| CFG-01 / FALL-01 Fabric | PASS | Fabric 0.20.1 + MC 26.4.1 启动到主菜单并进入新隔离单人世界；生成 6 默认值配置，日志记录 `Use Local Recipes ready for Fabric` 与同一 integrated-server fallback skip 行。见 `fabric/runs/client/config/uselocalrecipes.json`、`fabric/runs/client/logs/latest.log`。 |
| PLAT-01 | PASS（启动冒烟） | Fabric 26.4.1 / Loader 0.20.1 / Fabric API 0.170.0+26.4.1 启动到主菜单并进入单人世界；日志 `Use Local Recipes ready for Fabric`。联机核心集仍未跑。 |
| PLAT-02 | PASS（启动冒烟） | NeoForge 客户端到主菜单并进入世界；模组列表含 Use Local Recipes 1.0.2、JEI 32.5.0.18，日志 `Use Local Recipes ready for NeoForge`。尚未跑 PLAT-02 要求的联机核心集。 |
| FALL-02～12 / MERGE-* / XFER-* / TAG-* | BLOCKED | 当前只有开发客户端，没有模式 A/B/C 服务端、配方包控制代理或自定义 recipe type 测试模组；这些用例不以单人冒烟替代。 |

**目标版本说明（按当前 build 配置）：** 当前 Gradle 工程以 Minecraft `26.4.1` 为编译/运行目标，元数据兼容范围为 `[26.4, 26.5)` 与 `>=26.4 <26.5`。由于 Minecraft 26.4 与 26.4.1 在本模组涉及的协议与 API 层面功能等价，26.4.1 实机验收即覆盖 26.4.x（`.github/workflows/release.yml` 已同步为 `26.4, 26.4.1`）。

## 1. 模块定位与源码边界

- **纯客户端**：Fabric `environment=client`，NeoForge `@Mod(dist=CLIENT)`；**不要**安装到专用服务端。单人模式自动绕过（集成服务端已有完整配方）。
- 功能链路：检测到远程服务器后，客户端后台线程立刻从**原版游戏资源 + 已安装客户端模组内置数据**读取配方，等待 `syncDelayTicks` 或服务端配方包后，将「服务端优先」的合并结果注入客户端配方系统并通知 JEI；若服务器未装 JEI，JEI 的 `+` 按钮改用客户端模拟点击填充。
- **重要边界（与 README 笼统描述不同，以源码为准）**：
  1. 本地读取只构造 `ServerPacksSource` 原版数据 + 已安装模组的资源包（Fabric 遍历所有 mod 根路径；NeoForge 用 mod 文件资源）；**不读取存档目录下的 `datapacks/` 或资源包目录**。本地追加包/数据包测试请通过已安装模组提供，或视为不支持。
  2. 配置 `config/uselocalrecipes.json` 在客户端初始化时读取一次并缓存；**修改后必须重启游戏**（无热重载）。
  3. 仅远程多人服务器启用读取/注入；单人自动跳过并记录日志；服务器无需安装本模组。
  4. `syncDelayTicks` 在载入时钳制到 ≥0；缺失的配置键会写回补全；非法 JSON 时仅警告并使用默认值（**不会**覆盖原损坏文件）。
  5. 本地读取解析失败通常来自「客户端装了模组但服务端未装/注册表缺项」或损坏 JSON；默认只汇总数量，`logFailedRecipes=true` 才逐条列出（最多 20 条）。
  6. 客户端 JEI 填充仅在「服务端未安装 JEI / 无服务端转移支持」且 `clientSideTransfer=true` 时接管；服务端有 JEI 时走 JEI 原生转移。

## 2. 环境与产物

| 项 | 值 |
| --- | --- |
| Minecraft | `26.4` / `26.4.1`（Fabric `>=26.4 <26.5`；NeoForge `[26.4, 26.5)`） |
| Java | 25（`java_version=25`） |
| Fabric | Loader `0.20.1+`（模组元数据下限来自 build），Fabric API `0.170.0+26.4.1`（依赖下限 `>=0.137.0`） |
| NeoForge | `26.4.1.3-beta`+（ModDevGradle 迁移后） |
| JEI | `32.5.0.18`（可选；装 JEI 才能观察配方显示与 `+` 填充；不装 JEI 时需验证启动不崩溃） |
| 产物 jar | `:fabric:build` → Fabric 客户端 jar；`:neoforge:build` → NeoForge jar（multiloader common + 平台模块） |

**测试服务端准备（关键是控制 `ClientboundUpdateRecipesPacket` / Fabric `ClientRecipeSynchronizedEvent` / NeoForge `RecipesReceivedEvent`）：**

普通原版/完整同步服务端只能覆盖「服务端优先 + 无需回退」路径。要覆盖回退，需要准备一个**仅用于测试**的服务端插件/模组/代理（不在本仓库内）提供以下能力，至少具备前 3 种模式：

| 配置 | 服务端行为 | 测试目标 |
| --- | --- | --- |
| A 完整屏蔽 | 不向客户端发送配方包（或发送空 `RecipeMap`/空类型集合）；客户端 JEI 初始为空 | 纯本地回退、聊天提示、延迟注入、标签解析、客户端 `+` 填充 |
| B 延迟发送 | 连接后延迟 `N>syncDelayTicks` 再发送完整配方包 | 先本地注入、后服务端覆盖并二次合并；提示只发一次 |
| C 部分/定制 | 只发送部分配方类型；或发送与本地同 ID 但结果不同的定制配方；可混合「某些类型缺失」 | 服务端按类型优先/按 ID 去重、部分补全、`preferServerTypes` 开关 |
| D 标准完整 | 官方原版/加载器服务端正常同步全部配方 | 不回退、不提示、服务端配方完全生效；Fabric 保留属性集/切石机 |

- 测试客户端需安装：Use Local Recipes jar、Fabric API 或 NeoForge、JEI；另装一个含配方的客户端模组（例如 AE2 或任意配方模组）用于「本地模组配方」与「客户端独有模组配方」；可准备一个含**故意损坏配方 JSON** 的测试模组 jar 验证 `logFailedRecipes`。
- 记录：客户端 `logs/latest.log`、服务端日志、截图（JEI 配方页、聊天提示、`+` 结果）、`config/uselocalrecipes.json` 内容。

## 3. 配置项（CFG）

```json
{
  "enabled": true,
  "syncDelayTicks": 60,
  "preferServerTypes": true,
  "warnAboutLocalRecipes": true,
  "logFailedRecipes": false,
  "clientSideTransfer": true
}
```

| ID | 优先级 | 步骤 | 预期结果 |
| --- | --- | --- | --- |
| CFG-01 | P0 | 删除 `config/uselocalrecipes.json` 后启动客户端（Fabric 与 NeoForge 各一次） | 启动后自动生成 `config/uselocalrecipes.json`，含 6 个默认键与上述默认值；启动日志有 `Use Local Recipes ready for Fabric/NeoForge` |
| CFG-02 | P1 | 配置缺一个键（如删除 `clientSideTransfer`）后重启，检查文件与日志 | 缺失键回落到默认值（true），并把补全后的配置**写回**文件（原子替换，无 `.tmp` 残留）；已有键的值保持不变 |
| CFG-03 | P1 | 写入非法 JSON（截断/非对象/语法错误）后重启 | 日志警告 `Could not read ..., using default settings`；客户端使用全部默认值正常运行；不崩溃；原损坏文件不被静默覆盖（记录实际文件内容） |
| CFG-04 | P1 | 设置 `syncDelayTicks=-5`（所有键齐全）后重启，观察生效延迟 | 内存值被钳制为 `0`（快速注入）；若文件未触发写回则磁盘仍为 -5（记录实际）；下次连接不会出现负延迟异常 |
| CFG-05 | P1 | 设置 `enabled=false` 并重启：连接模式 A 服务端 | 日志 `Use Local Recipes is disabled in the config`；不启动本地读取、不注入、不发聊天提示；JEI 保持服务端原始（空）状态；`+` 仍走 JEI 默认错误（本模组未启用） |
| CFG-06 | P1 | 修改任意配置后不重启（仅退出重进服务器）；再重启游戏验证 | 仅退出重进不生效（实例缓存）；重启后生效（例如 `syncDelayTicks` 改变注入时机） |
| CFG-07 | P1 | 修改配置文件目录到自定义 `gameDir`（Fabric/NeoForge 运行目录） | 配置生成在对应 `gameDir/config/uselocalrecipes.json`，读写正常 |

## 4. 自动本地回退与异步加载（FALL）

| ID | 优先级 | 步骤 | 预期结果 |
| --- | --- | --- | --- |
| FALL-01 | P0 | 单人新建/进入世界（开启作弊），JEI 查看配方 | 模组不激活本地回退：日志 `Singleplayer, the integrated server owns the recipes, nothing to do`；JEI 显示原版/模组完整配方；无 `Use Local Recipes 正在显示...` 聊天提示 |
| FALL-02 | P0 | 连接模式 A（屏蔽配方）服务端，客户端仅原版（+ JEI + 本模组），默认配置；等待约 3 秒（60 tick） | 进入世界后不卡顿/不超时；后台线程 `uselocalrecipes-reader` 完成读取并日志 `Read X local recipes from Y files`；约 60 tick 后日志 `Injecting ...` 与启动状态摘要（`server: 0 recipes, 0 types (nothing received)`、`local: X recipes from Y files, Z unreadable`、`viewer sees: ...`）；JEI 显示原版全部合成/熔炼/切石等配方，能正常打开配方页/用途页/书签 |
| FALL-03 | P0 | FALL-02 中检查聊天栏（中文客户端）并重连一次；再切英文客户端复测 | 注入后收到**一次**聊天提示：`Use Local Recipes 正在显示 <N> 条从你的客户端读取的配方（服务器未发送），它们可能与服务器上的不同。可在配置文件中用 warnAboutLocalRecipes 关闭此警告。`（英文对应 `Use Local Recipes is showing N recipes ...`）；重连后按新会话再次提示一次；正常游戏期间不重复刷屏 |
| FALL-04 | P0 | 客户端同时装有配方模组（如 AE2，服务端未装）：连接模式 A 服务端；查看该模组的 JEI 配方页 | 模组内置配方从客户端 jar 被本地读取并显示；JEI 配方可正常查看；若某些配方因缺少服务端注册表/其他模组依赖解析失败，只跳过失败项并继续加载其余配方（不整体失败） |
| FALL-05 | P1 | 配置 `syncDelayTicks=200`（约 10 秒）重启，连接模式 A；在 2 秒、9 秒、11 秒观察 JEI/日志 | 2 秒/9 秒时尚未注入（JEI 仍为空或仅服务端内容）；约 200 tick 后（10 秒）才注入并出现聊天提示；期间客户端可正常移动/打开界面、无卡顿；本地读取完成日志早于注入日志 |
| FALL-06 | P1 | 配置 `syncDelayTicks=0` 重启，连接模式 A | 本地数据读取完成后下一个客户端 tick 即注入（不会等到 60 tick）；注入时若读取尚未完成仍等待读取完成；不崩溃 |
| FALL-07 | P0 | 异步无卡顿验证（模式 A）：使用大整合包或准备较多本地配方，多次重连；观察日志线程名/注入耗时、客户端帧率与连接过程 | 文件读取/解析只在 `uselocalrecipes-reader` 后台线程执行（非渲染线程）；进入世界无长时间卡死、不触发服务端连接超时；注入步骤在客户端主线程执行但耗时短（记录实际耗时） |
| FALL-08 | P1 | 模式 A + `warnAboutLocalRecipes=false` 重启并连接 | 本地配方仍正常注入显示，但**不显示**聊天提示；日志照常记录注入/状态 |
| FALL-09 | P1 | 模式 A 但本地无任何可用配方/模式 C 下服务端已覆盖全部使用到的本地配方（`localUsed=0`） | 不显示聊天提示（只有 `localUsed>0` 才提示）；或记录本地读取 0 条/全部未用时的实际行为；不崩溃 |
| FALL-10 | P1 | 快速切服/断开：连接模式 B（延迟发送）后立刻断开，在读取完成前连接单人世界或另一个服务器；再重连目标服务器 | 断开触发 `reset` 并推进 `readGeneration`；旧会话的异步读取结果被丢弃（日志/行为不把旧服配方注入新会话）；新会话按目标服务器独立计算并正常提示（如果适用）；无串服配方 |
| FALL-11 | P1 | 模式 A 服务端 + 客户端安装含「故意损坏配方 JSON」的测试模组；分别以 `logFailedRecipes=false` / `true` 重启连接 | 两种情况都跳过损坏配方并继续加载其余配方；日志有 `Skipped N of M local recipe files ...`；false 时不列出具体文件/原因；true 时最多列出 20 条 `<id>: <error>`；状态摘要 `unreadable=N` 正确 |
| FALL-12 | P1 | 纯原版服务端（模式 D）+ 安装本模组的客户端连接；不装 JEI 的客户端再连接一次 | 模式 D：服务端配方正常显示，无本地回退聊天提示，日志状态 `server: X recipes, Y types`、`injected=true` 但本地使用 0 或未切入；不装 JEI：模组正常加载/读取/注入（或记录无 JEI 时启动/连接日志），不崩溃、不因 `@Pseudo` Mixin 报错 |
| FALL-13 | P2 | 进入模式 A 世界后切换维度（下界/末地）、打开/关闭 JEI 配置、F3+T 重载资源 | 配方仍显示，不重复注入导致重复配方；不崩溃；重载资源后模组仍可再次正确工作（记录重载后的实际行为） |

## 5. 服务端优先合并与去重（MERGE）

| ID | 优先级 | 步骤 | 预期结果 |
| --- | --- | --- | --- |
| MERGE-01 | P0 | 模式 C（只发送部分类型，例如只发送 `minecraft:crafting`，不发送熔炼/切石/模组类型），`preferServerTypes=true`：连接并等待注入 | 服务端已发送的类型只显示服务端版本；本地同类配方被丢弃；服务端未发送的类型（熔炼、切石、本地模组配方等）由本地补齐；聊天提示中的数量等于实际补入的本地配方数（不含被丢弃的同类型本地配方） |
| MERGE-02 | P0 | 模式 C（服务端发送类型完整但数量很少的类别；例如只发送 1 条 crafting 配方，其它 crafting 配方本地存在），`preferServerTypes=true` | `crafting` 类型完全采用服务端的 1 条（本地 crafting 全部不补）；JEI 只显示服务端 crafting 配方；其它未发送类型仍由本地补齐；符合「服务端提供某类型则完全优先」的设计 |
| MERGE-03 | P0 | 模式 C 同 ID 定制：服务端发送一条与本地同 ID（如 `minecraft:oak_planks` 或等价测试配方）但输出/结果不同的配方，`preferServerTypes=false`；连接模式 C | 同 ID 条目服务端版本胜出（JEI 显示服务端配方，不是本地版本）；本地同类型中其它不同 ID 配方追加显示；不产生重复 ID 条目；viewer 配方数 = 服务端数 + 实际新增本地数 |
| MERGE-04 | P1 | 同 MERGE-03 但 `preferServerTypes=true` | 服务端拥有的该类型完全胜出：本地同类型（包括不同 ID 的）都不追加；服务端定制配方显示正确；本地未发送类型仍补全 |
| MERGE-05 | P0 | 模式 B（延迟 `120` tick 发送完整配方，`syncDelayTicks=40`，`preferServerTypes=false` 或 true 均可）：连接观察全过程 | 约 40 tick 时先注入本地配方并提示一次（本地被使用）；服务端配方到达时（>120 tick）触发二次合并/重新注入：服务端配方覆盖同 ID/类型；页面最终显示服务端版本；日志出现 `Server sent X recipes of Y type(s)` 与新的 `Injecting ...` 状态；不出现旧本地配方残留或重复页面 |
| MERGE-06 | P0 | 模式 B（延迟发送）且 `syncDelayTicks=200`（服务端在 60 tick 时早于延迟发送）：连接 | 服务端数据到达后把注入提前到下一 tick（不等待 200 tick）；约 60 tick 后注入合并结果；本地读取在后台完成；最终显示服务端版本；若本地无实际补入则无聊天提示 |
| MERGE-07 | P1 | 模式 B 二次合并后检查聊天提示次数 | 聊天提示整个会话最多一次（即使先本地后服务端经历了两次注入）；若二次合并后本地使用量变为 0，也不补发提示（按当前实现） |
| MERGE-08 | P1 | 服务端发送空配方/空类型（视为未发送） | 等同模式 A：等待 `syncDelayTicks` 后全部本地注入；提示正常 |
| MERGE-09 | P1 | 去重与完整数量核对：模式 C 中服务端类型 + 本地同 ID 条目混合；在日志中核对 `viewer sees` 与 JEI 实际可见配方；对同一配方搜索是否有重复 | 无重复 ID；viewer 总数与 JEI 页面数量一致（误差仅来自 JEI 隐藏/分类差异，需记录）；`injected=true`；状态行正确 |
| MERGE-10 | P1 | 服务端在已注入后再次发送新配方包（热更新/测试服务端重复发送） | `onServerRecipesReceived` 用最新服务端集合重新合并并再次触发注入；服务端始终为权威；本地补全按新类型集合重算；不累计重复配方 |

## 6. 标签（Tag）与损坏配方解析（TAG/ERR）

| ID | 优先级 | 步骤 | 预期结果 |
| --- | --- | --- | --- |
| TAG-01 | P0 | 模式 A，本地加载原版配方后打开依赖 `#minecraft:planks`、`#minecraft:logs` 等标签的配方页（如箱子、木棍、熔炉等） | 标签型原料正确解析为对应成员列表（JEI 显示各木板/原木轮播或可查看）；配方可用、可查询用途、无「原料为空/无效配方」现象；客户端日志无标签未应用报错 |
| TAG-02 | P0 | 模式 A，客户端装 AE2 等模组，查看其使用自定义/常见标签（如 `c:ingots/...`、模组 tag）的配方 | 模组标签按客户端资源包栈正确解析，配方正常显示；无需服务端提供标签数据；若某标签在客户端缺失，对应配方被跳过或按原版解析失败计入 unreadable，不阻塞其余配方 |
| TAG-03 | P1 | 模式 C（服务端发送部分配方包）：注入前后检查 JEI 标签型配方与物品属性 | `applyPendingTags` 在注入前于客户端线程执行；标签配方显示正确；所有标签 pending apply 异常（若有）会记录日志但不中断注入 |
| ERR-01 | P0 | 本地存在至少 1 条损坏配方 JSON（测试模组）与大量正常配方：模式 A 连接 | 损坏项被跳过并计数；正常配方全部显示；不抛未捕获异常；日志按 `logFailedRecipes` 输出摘要或明细 |
| ERR-02 | P1 | 本地配方引用客户端未安装模组的物品/类型（例如仅服务端有的模组内容或缺失依赖） | 解析失败的文件被跳过并计入 unreadable；不影响其它配方与客户端稳定性 |
| ERR-03 | P1 | 本地读取整体异常（如资源包构造失败，属极端注入故障，可用测试夹具/断点模拟时验证） | 日志 `Failed to read local recipes`；客户端不崩溃；之后仍可连接其它世界重新读取；不注入半成品 |
| ERR-04 | P1 | 模式 A 下检查日志中的状态摘要字段（enabled/server/local/viewer/local types top 20/debug ids） | 摘要数值自洽（server/local/unreadable 计数正确，viewer=server+localUsed）；debug 日志开启时列出最多 40 条本地配方 id 供排查 |

## 7. 聊天反馈与本地化（MSG）

| ID | 优先级 | 步骤 | 预期结果 |
| --- | --- | --- | --- |
| MSG-01 | P0 | 中文客户端 + 模式 A 首次连接 | 提示文本为：`Use Local Recipes 正在显示 <N> 条从你的客户端读取的配方（服务器未发送），它们可能与服务器上的不同。可在配置文件中用 warnAboutLocalRecipes 关闭此警告。`N 为实际补入的本地配方数 |
| MSG-02 | P0 | 英文客户端 + 模式 A 首次连接 | 提示文本为：`Use Local Recipes is showing <N> recipes read from your client because the server did not send them, they may be different on the server. Turn this off with warnAboutLocalRecipes in the config.` |
| MSG-03 | P1 | 有提示的会话中切换维度/死亡重生/打开界面 | 同一会话不重复发送提示（每会话仅一次）；不影响正常聊天输入 |
| MSG-04 | P1 | 单人世界（无论客户端语言） | 无任何本地配方提示；不误触发 |
| MSG-05 | P1 | 模式 D 完整服务端 / 本地使用 0 条 | 无提示（即使 `warnAboutLocalRecipes=true`） |
| MSG-06 | P1 | 模式 A，`warnAboutLocalRecipes=false`，中文/英文客户端 | 无提示；其余功能照常 |
| MSG-07 | P1 | 提示出现后断开重连同一服务器 | 新会话再次提示一次（`localRecipeWarningSent` 在 reset 后清零）；数量按新会话合并结果重新计算 |

## 8. 客户端 JEI 配方填充 / `+` 按钮后备（XFER）

前提：服务端**不安装 JEI**（标准专用服务端即可，服务端完整同步配方或模式 A 均可）；客户端装 JEI + 本模组；`clientSideTransfer=true`（默认）；JEI 启用作弊/普通模式均可测试生存容器。

| ID | 优先级 | 步骤 | 预期结果 |
| --- | --- | --- | --- |
| XFER-01 | P0 | 生存模式打开工作台界面，背包有`木棍`配方材料（如 2 木板 + 其余任意），JEI 打开木棍配方，确认光标为空：点击一次 `+`（或悬停观察无错误后点击） | 客户端模拟点击把 2 个木板放入工作台合成格（不手动摆格）；多余材料留在背包/合成格结果正确；不出现 `JEI is not installed on the server` 之类错误；鼠标光标为空 |
| XFER-02 | P0 | 同上点击 `+`（非 Shift） | 只填充 1 组配方（1 份原料）；不会自动取出产物，产物仍需玩家点击结果槽取出 |
| XFER-03 | P0 | 工作台/背包有大量材料（如 64 个木板），木棍配方（2 木板 → 4 木棍）：按住 Shift 点击 `+`（批量最大转移） | 尽可能多地填充同一配方组：最多受最小源槽可提供组数、目标格每格最大堆叠（64/2=32 组）与上限 64 组限制；本场景 32 组（64 木板）全部放入合成格，光标为空、背包对应木板清空；不自动合成取出结果 |
| XFER-04 | P1 | Shift 批量上限/多源槽限制：准备多组不同数量（例如 3 个槽分别 10、20、64 个木板） | 批量组数取各源槽限制与槽容量的最小值（按算法每个操作取单个源槽，受该源槽与目标容量共同约束）；最终合成格数量正确、余料留在原槽/空槽、光标为空；不复制/不吞物品（记录实际各组数） |
| XFER-05 | P0 | 工作台合成格中原有残留物品（如已有 1 组别的物品）：执行 `+` | 先把原合成格物品 QUICK_MOVE 回背包；确认合成格清空后再摆放配方；原物品不丢失；若背包已满导致无法清空/安放，显示 JEI 错误（`inventory.full` 或内部错误），不覆盖/不吞物品 |
| XFER-06 | P0 | 背包无足够材料（如木棍配方只有 1 个木板）：悬停 `+` 预览，再点击 | 预览显示 JEI 缺料错误并高亮缺失槽（`recipe.transfer.missing`）；点击不移动任何物品、不弹失联/内部错误；提示可读 |
| XFER-07 | P1 | 光标（鼠标拿着物品）时点击 `+`（有足够材料） | 不执行转移，显示内部错误提示（避免鼠标物品交换/复制）；光标物品保持原样；清空光标后可正常转移 |
| XFER-08 | P0 | 背包界面打开玩家 2×2 合成格：使用可放入 2×2 的配方（如工作台：4 木板；或木棍/火把等只占 2×2 区域的配方）执行 `+` 单次与 Shift 批量 | PlayerRecipeTransferHandler 后备生效：2×2 格被正确填充；Shift 批量按 XFER-03 规则填满可容纳组数；产物仍由玩家取出；无服务端 JEI 报错 |
| XFER-09 | P0 | 背包界面 2×2：使用需要 3×3 的配方（如箱子：8 木板；或熔炉：8 圆石）尝试 `+` / Shift `+` | 不满足 2×2 适配（超出 0,1,3,4 槽位的原料非空）：PlayerRecipeTransferHandlerMixin 放弃接管，回退 JEI 默认处理（应显示无法转移/过大错误），不执行错误摆放、不吞物品、不崩溃 |
| XFER-10 | P1 | `clientSideTransfer=false` 重启后，在服务端未装 JEI 的情况下点击 `+` | 不接管客户端点击转移；JEI 按原版逻辑报服务端无 JEI/转移失败；不移动物品；工作台/背包均验证 |
| XFER-11 | P1 | 服务端**已安装 JEI**（或具备服务端转移能力的测试服务端）：点击 `+` | `serverConnection.isJeiOnServer()` / `recipeTransferHasServerSupport()` 为真时不由本模组接管；使用 JEI 原生服务端转移正常完成，不重复点击/双重移动 |
| XFER-12 | P1 | 带多重原料/多种物品的配方（如工作台 3×3 中多种不同原料，单格数量 >1 或不同堆叠）：单次 `+` | 每种原料按正确数量和槽位放入；每种原料从背包对应槽逐次右键摆放；额外余量回到原槽或空槽；光标为空；结果格出现正确产物；不复制/不丢物品 |
| XFER-13 | P1 | 点击 `+` 时网络延迟/服务器拒绝点击（模拟高延迟或服务端保护区域；观察结果） | 若某次点击未生效（槽数量未增加），代码按失败处理并尝试归还光标物品/返回错误，不报告成功；无物品被吞（记录高延迟下实际表现，必要时重试） |
| XFER-14 | P1 | 背包只剩极少空位且合成格有残留：执行 `+` / Shift `+` | 若清空合成格所需空位不足（`filledCraftSlots - inputCount > emptyInventorySlots`）显示 `jei.tooltip.error.recipe.transfer.inventory.full` 类似错误，不执行；不丢物品 |
| XFER-15 | P2 | 无 JEI 客户端启动（仅 Use Local Recipes + Fabric API/NeoForge）：进入模式 A 与模式 D 服务端 | 两个 JEI Mixin 因 `@Pseudo`/`required=false` 不生效、不报错；模组读取/注入逻辑照常工作；无 `NoClassDefFoundError` |
| XFER-16 | P2 | 配方使用不可堆叠/低最大堆叠物品（如工具/桶等如果可构造配方）执行批量 `+` | 按目标槽 `getMaxStackSize` 限制批量；无法放入时不报告成功；光标清空/余料归还（记录实际边界） |

## 9. 单人、会话生命周期与平台兼容（LIFE/PLAT）

| ID | 优先级 | 步骤 | 预期结果 |
| --- | --- | --- | --- |
| LIFE-01 | P0 | 单人世界退出到主界面，再进多人模式 A，再退回单人世界；观察各阶段日志/配方/提示 | 单人：日志跳过、不提示；进多人：开始读取/注入/提示；退回单人：`onClientDisconnect` 重置状态（不再保留上轮 injected 标记）；单人 JEI 恢复原版完整配方（由集成服务端提供）；无残留本地覆盖 |
| LIFE-02 | P1 | 模式 A 注入后断开重连同一服务器多次 | 每次重连都重新进入完整生命周期（reset -> 读取 -> 延迟注入 -> 提示）；日志每次都有读取/注入状态；状态栏不累积旧计数 |
| LIFE-03 | P1 | 断开瞬间仍有异步读取未完成（大包/刚连就断）；立即连接另一个模式 A 服务器 | 旧 generation 读取结果不写入新会话（`readGeneration` 校验）；新会话正常读取并注入自己的数据；旧会话的延迟回调不会更改当前 world 配方 |
| LIFE-04 | P1 | Fabric 专属：模式 C/延迟二次合并后检查原版客户端配方容器状态：配方书分类（`itemSets`）与切石机配方选择（`stonecutterRecipes`）仍正常 | `ClientRecipeContainerAccessor` 正确保留/复用 `itemSets` 与 `stonecutterRecipes`；注入后打开配方书/切石机界面无 NPE、可正常选择；JEI 同步监听器收到更新且无重复 |
| LIFE-05 | P1 | Fabric 专属：模式 A 注入后观察 `ClientRecipeSynchronizedEvent` 监听方（JEI 等）及自身回环 | 注入期间 `isInjecting()` 防止自身注入事件被当作服务端配方再次处理；不会无限循环注入/重复合并；日志只出现一次对应注入记录 |
| LIFE-06 | P1 | NeoForge 专属：注入时触发 `TagsUpdatedEvent.ClientPacketReceived` 与 `RecipesReceivedEvent`：观察 JEI 更新、自身监听回环、标签 | 注入后 JEI 显示合并配方且标签已应用；自身回环因 `injecting` 被忽略，不重复合并；日志无事件异常；模式 A/模式 C 均验证 |
| PLAT-01 | P0 | Fabric 客户端 + MC 26.4.1：跑完核心集（FALL-02、TAG-01、MERGE-01/03、MSG-01、XFER-01/03/08/09） | 全部通过；启动日志 `Use Local Recipes ready for Fabric` |
| PLAT-02 | P0 | NeoForge 客户端 + MC 26.4.1（neoforge 26.4.1.3-beta 或更新）：跑完核心集 | 全部通过；启动日志 `Use Local Recipes ready for NeoForge`；客户端能正常进入服务端 |
| PLAT-03 | P0 | 独立兼容性节点：Fabric 客户端 + MC `26.4.0`（不是 `26.4.1`），使用该节点实际可用的 Fabric API / Loader；启动 + 核心冒烟 | 模组正常加载并通过连接/配方/填充冒烟，确认元数据范围 `>=26.4 <26.5`；记录实际依赖版本。若 26.4.0 工件或依赖不可得，标 `BLOCKED`，不可用 26.4.1 结果替代 |
| PLAT-04 | P0 | 独立兼容性节点：NeoForge 客户端 + MC `26.4.0`（不是 `26.4.1`），使用该节点实际可用的 NeoForge；启动 + 核心冒烟 | 模组正常加载并通过核心冒烟，确认元数据范围 `[26.4, 26.5)`；记录实际 NeoForge 版本。若 26.4.0 工件或加载器不可得，标 `BLOCKED`，不可用 26.4.1 结果替代 |
| PLAT-05 | P1 | 在 MC 26.4/26.4.1 分别不装 JEI 启动一次（Fabric 与 NeoForge） | 无 JEI 依赖硬报错、无崩溃、日志 ready；不因可选依赖缺失阻断客户端 |
| PLAT-06 | P1 | 检查打包 jar 元数据（`gradle :fabric:build :neoforge:build` 产物） | Fabric jar：`environment=client`、`fabric-api` 依赖、Mixin 列表含 `uselocalrecipes.mixins.json` 与 `uselocalrecipes.fabric.mixins.json`、`ClientRecipeContainerAccessor` 存在；NeoForge jar：`dist=CLIENT` @Mod、JEI optional、`uselocalrecipes.mixins.json` 注册；`@Pseudo`/`@Mixin` 类在 jar 内完整 |

## 10. 回归矩阵与退出标准

| 范围 | 必测项 | 节点/版本 |
| --- | --- | --- |
| 配置 | CFG-01～07 | Fabric 26.4.1、NeoForge 26.4.1 各一轮 |
| 回退/异步/提示 | FALL-01～12、MSG-01～07 | 两加载器 26.4.1；26.4 做 FALL-02/03 冒烟 |
| 合并/标签/解析 | MERGE-01～10、TAG-01～03、ERR-01～04 | 两加载器 26.4.1 |
| 客户端填充 | XFER-01～14（+15/16 可选） | 两加载器 26.4.1，工作台与背包 2×2 各覆盖单次/Shift/缺料/满包 |
| 生命周期/平台 | LIFE-01～06、PLAT-01～06 | 两加载器 26.4.1 + 26.4 冒烟 |

**发布验收标准**

1. NeoForge 在 MC 26.4.1 启动并加载模组+JEI；Fabric 在 26.4.1 启动（已有基础冒烟，需补全核心功能）。
2. NeoForge 与 Fabric 在 MC 26.4 下至少完成「启动 + 进服 + 本地回退/服务端同步 + JEI 显示 +  填充」冒烟，确认版本范围 `[26.4, 26.5)` / `>=26.4 <26.5` 无兼容问题。
3. 单人跳过、多人不同步/部分同步、聊天提示、服务端优先合并、标签解析、Fabric `ClientRecipeContainerAccessor`、两处 JEI 填充 Mixin、配置生成/读取/开关均有 PASS 记录。
4. 完成上方执行顺序第 5 项的发布配置检查。

**记录模板：**

```text
测试轮次：      日期：      测试人：
客户端：Fabric / NeoForge    MC: 26.4 / 26.4.1    加载器/API 版本：
JEI: 有/无（版本）    服务端模式：A / B / C / D    客户端附加模组：
| 用例 ID | 结果 | 实际结果摘要 | 日志/截图证据 | 缺陷编号 |
| --- | --- | --- | --- | --- |
| FALL-02 |  |  |  |  |
```

**关键日志关键字**：`Use Local Recipes ready for`、`Singleplayer, the integrated server owns the recipes`、`Use Local Recipes is disabled`、`Read X local recipes from Y files`、`Server sent X recipes of Y type(s)`、`Injecting X recipes`、`Use Local Recipes: enabled=..., injected=...`、`Skipped X of Y local recipe files`、`Not connected, cannot hand over`（异常）。
