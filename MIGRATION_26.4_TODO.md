# Minecraft 26.4 / 26.4.1 迁移标记（待实际测试）

> **状态**：依赖与构建迁移已完成（分支 `26.4`，提交 `5020df3`，尚未推送），**仍需进行游戏内实际测试**后方可发布。

## 已完成

- 对齐 MultiLoader-Template `26.4.1` 的工具链与依赖版本：
  - Minecraft `26.4.1` / NeoForm `26.4.1-1`
  - Fabric API `0.170.0+26.4.1` / Fabric Loader `0.20.1` / Loom `1.20.2`
  - NeoForge `26.4.1.3-beta` / ModDevGradle `2.0.151`
  - JEI `32.5.0.18`
  - Gradle Wrapper `9.9.4` / `sponge-mixin` `0.17.5` / `mixinextras-common` `0.5.5`
- 放宽 MC 版本范围以同时兼容 `26.4` 与 `26.4.1`：
  - NeoForge：`minecraft_version_range=[26.4, 26.5)`
  - Fabric：`"minecraft": ">=26.4 <26.5"`
- 源码无适配性修改；三个模块 `compileJava` 通过，`:fabric:build` 与 `:neoforge:build` 均已产出 jar。
- 已完成 Fabric 客户端（MC `26.4.1` + JEI `32.5.0.18`）启动到主界面的基础冒烟验证。

## 待进行的实际测试

### 1. 双端启动与版本兼容
- [ ] **NeoForge** 在 MC `26.4.1` 下正常启动并加载本模组与 JEI（此前仅测试了 Fabric 启动）
- [ ] **NeoForge** 在 MC `26.4` 下加载与运行验证（确认 `[26.4, 26.5)` 无兼容性问题）
- [ ] **Fabric** 在 MC `26.4` 下加载与运行验证（确认 `>=26.4 <26.5` 无兼容性问题）

### 2. 游戏内核心功能实测（Fabric & NeoForge）
- [ ] **单人存档**：正常跳过本地配方回退，无报错、无误触发聊天提示
- [ ] **多人服务器（不同步或部分同步配方）**：
  - [ ] 连接并等待 `syncDelayTicks` 后，后台异步加载本地数据包配方无卡顿、无异常
  - [ ] 原版及模组 Tag（如 `#minecraft:planks`）正确解析，JEI 配方正常显示
  - [ ] 服务端优先合并（`preferServerTypes`）生效，未覆盖服务端已有配方
  - [ ] 本地配方聊天提示正常显示（中/英文）且受配置项控制
  - [ ] Fabric `ClientRecipeContainerAccessor` 在真实收包流程下工作正常
- [ ] **JEI 客户端一键填充（`+` 号）**：
  - [ ] `BasicRecipeTransferHandlerMixin` 与 `PlayerRecipeTransferHandlerMixin` 正常注入生效
  - [ ] 服务端未安装 JEI 时，工作台与背包 2×2 合成栏的单次填充和 Shift 批量填充均正常
- [ ] **配置文件**：`.minecraft/config/uselocalrecipes.json` 生成、读取及开关生效正常

## 测试通过后 / 发布前收尾

- [ ] 更新 `.github/workflows/build.yml` 中的分支配置（当前仍为 `"26.3"`）
- [ ] 更新 `.github/workflows/release.yml` 中的 CurseForge `game-versions`（当前仍为 `26.3`，需改为 `26.4` / `26.4.1`）
- [ ] 检查 `gradle.properties` 中的模组版本号（当前仍为 `1.0.2`）
- [ ] 测试与收尾完成后删除本文件并推送 `26.4` 分支
