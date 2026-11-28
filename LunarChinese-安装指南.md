# LunarChinese 2.1 安装指南

Lunar Client 1.8.9 简体中文汉化模组・作者：Trusler、Xi_mizuiro (XXXi)

> **适用版本**：Lunar Client 1.8.9（Forge），仅适配 `v2.23.24-2648`。
>
> **文件**：`LunarChinese.jar`（3,412,517 字节，固定文件名，不带版本号）
>
> **SHA-256**：`2F05E82C60227914953E3622040FF93A804FB7453F3A6CE57328C3E86B39C2D8`

***

## 2.1 更新

- 中文界面字体由微软等线替换为 **Noto Sans SC**（SIL OFL 1.1），消除字体再分发风险。
- 字体已做子集，覆盖 GB2312 常用字和界面实际用字；字形与旧版略有差异，功能不变。
- 字体许可证随 jar 放在 `lunarzh/fonts/OFL.txt`。

***

## 三步安装

1. **关闭游戏和 Lunar Client 启动器**（不是只关游戏窗口，要在任务管理器里确认没有残留进程）。

2. 把 `LunarChinese.jar` 放进这个文件夹：

```
%USERPROFILE%\.lunarclient\profiles\1.8\mods\forge-1.8.9
```

操作方式：按 `Win + R`，粘贴上面这行，回车，把 jar 拖进去即可。

3. **启动游戏 → 完全退出游戏和启动器 → 再启动一次**。

### 为什么第 3 步要启动两次？

第一次启动时，模组会自动把 `-javaagent` 参数写进启动器配置（`launcher.json` 的 `jvmArgs`），让汉化模块在游戏启动阶段加载。这个参数只在下一次启动游戏时生效，所以要重启一次。**之后永久生效，不用再重复操作。**

***

## 装好后会是什么样

- 主菜单、暂停菜单、设置页、回放页面等界面都会显示中文。
- 模组列表里能看到 `LunarChinese 2.1`。
- 聊天、玩家名、服务器名和部分专有名词保留原文，属正常现象。

***

## 常见问题

**Q1：装完进游戏还是英文？**

1. 确认是「完全退出」——游戏窗口关了但启动器还在后台，`-javaagent` 不会重新加载。到任务管理器结束所有 `Lunar Client` 和 `javaw` 进程，再启动。

2. 检查配置是否写入：打开

   `%USERPROFILE%\.lunarclient\settings\launcher.json`

   搜索 `jvmArgs`，里面应包含 `-javaagent:...\LunarChinese.jar`。

3. 确认 mods 目录只放了 `LunarChinese.jar`，没有别的版本。

**Q2：启动时报 Duplicate mods 或直接崩溃？**

mods 目录里存在多个 LunarChinese 版本。删除旧版本（如 `LunarChinese-1.5.jar`、`LunarChinese-1.4.jar`），只保留 `LunarChinese.jar`（`.jar.disabled` 结尾的文件不会被加载，无影响）。

**Q3：能用在别的 Lunar 版本上吗？**

不能。本模组绑定 `v2.23.24-2648` 的类结构，Lunar 更新后可能失效甚至崩溃。遇到这种情况先删掉本模组，等作者适配新版本。

**Q4：安装会改动电脑上的什么设置？**

只改一处：`%USERPROFILE%\.lunarclient\settings\launcher.json` 里的 `jvmArgs`，追加一条 `-javaagent` 指向本 jar。不改动游戏文件、不联网、不上传任何数据。

**Q5：会被服务器判定作弊吗？**

本模组只做客户端文字本地化（界面翻译 + 字体渲染），不修改玩法数据、不提供任何作弊功能。但属于第三方客户端修改，是否允许请以各服务器规则为准。

**Q6：杀毒软件报风险？**

jar 内含 ASM 字节码库（用于运行时注入翻译），部分杀软会对未签名 jar 提示风险，属误报。可核对上面的 SHA-256。

**Q7：以后更新版本怎么装？**

直接用新版 `LunarChinese.jar` 覆盖 mods 目录里的旧文件即可，文件名保持不变，启动器参数不用改。

***

## 卸载

1. 关闭游戏和启动器。

2. 删除 `mods\forge-1.8.9\LunarChinese.jar`。

3. （可选）打开 `launcher.json`，把 `jvmArgs` 里的 ` -javaagent:...\LunarChinese.jar` 删掉。

删除 jar 后游戏即恢复原样，不会残留其他文件。

***

## 版本信息

| 项目      | 内容                                                                 |
| ------- | ------------------------------------------------------------------ |
| 模组名     | LunarChinese                                                       |
| 版本      | 2.1                                                                |
| 适用      | Lunar Client 1.8.9 (Forge) / `v2.23.24-2648`                       |
| 作者      | Trusler、Xi_mizuiro (XXXi)                                          |
| 界面字体    | Noto Sans SC（SIL OFL 1.1，子集）                                       |
| 文件大小    | 3,412,517 字节                                                       |
| SHA-256 | `2F05E82C60227914953E3622040FF93A804FB7453F3A6CE57328C3E86B39C2D8` |
