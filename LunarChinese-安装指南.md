# LunarChinese 3.3.6 安装指南

Lunar Client 1.8.9 简体中文汉化模组・作者：Trusler、Xi_mizuiro (XXXi)

3.3.6 修复 Lunar Client 2026-12-19 更新后语言管理器发现失效导致的汉化缺失，并补全新增词条；3.1.0 沿用 2.2 的翻译资源与兼容逻辑，新增设置中心、自定义文本、字体选择和可编辑语言文件；3.1.1 补文件写入安全；3.3.0 Beta 新增网页版完整设置页、Lunar 风格主界面和快捷面板，自定义文本改为分类侧边栏加双列表格；3.3.5 整理设置界面间距、去掉底部哈希与系统信息，并新增启动动画开关；3.3.4 修复 FreeLook 视角设置重启后被重置；3.3.3 适配 Lunar Client v2.23.33-2650 的混淆重排，修复模组菜单等原生界面中文空白；3.3.2 修复从 Config 或兼容界面进入设置时显示无效网页入口的问题；3.3.1 正式版设置界面底部新增系统标识，内置字体释放到 config/lunarzh/fonts，为多平台适配做准备；3.3.1 Beta8 修复链接确认框按钮无响应；3.3.1 Beta7 修复网页设置 Beta 按钮留空问题；3.3.1 Beta6 更新检查增加冷却和结果反馈；3.3.1 Beta5 更新检查支持多版本列表选择；3.3.1 Beta4 新增更新检查渠道复选框，默认只检查正式版；3.3.1 Beta3 新增启动更新检查和手动检查更新；3.3.1 Beta2 暂时下线网页设置，仅保留原版设置里的 Beta 入口，修复游戏内容器界面抢画面问题，并让点击 Beta 后立即显示网页。发布前建议按本指南本机验证一次。
>
> **文件**：`LunarChinese-3.3.6.jar`（3,373,976 字节；可直接放进 mods，文件名不需要修改）
>
> **SHA-256**：`FFDBAEBE02B41A3C196740A443820B2B983444926725C23C7761BBF82B692459`

> **风险提示**：本项目是非官方第三方汉化，与 Moonsworth / Lunar Client 无关联。Lunar Client 服务条款对修改、翻译、反向工程和再分发有限制；公开分发或宣传前请自行确认授权。

***

## 3.3.6 更新

- 修复 Lunar Client 2026-12-19 更新后汉化时常失效、部分界面未汉化的问题。
- 新版 Lunar 把语言管理器改由服务注册表（静态 `Map<Class, 组件>`）提供，现在按类型从服务注册表取管理器；启动阶段后台持续重试，不再静默放弃。
- 注入后每秒巡检语言表，被 Lunar 切换语言或重载冲掉时自动补回中文。
- 补全语言表 569 条新词条、网页 UI 399 条静态译文。
- 字体释放与语言管理器发现拆成独立线程；旧版 Lunar 的兜底发现逻辑保留。
- 本次已通过离线构建与 premain 冒烟测试，游戏内实测待确认。

### 3.3.5 更新

- 兼容设置界面重新排版：按钮纵向间隙 4px、左右两栏间隔 16px、底部一排按钮间距 8px。
- 去掉底部 SHA-256、jar 大小和系统信息，只保留版本与作者；主界面底部也去掉大小与哈希。
- 新增「启动动画」复选框，对应 `general.introAnimation`；关闭后启动直接进入主菜单。
- 翻译、字体 Hook、FreeLook 修复与 3.3.4 一致，未改动。
- 测试游戏版本：Lunar Client 1.8.9 `v2.23.33-2650` / canary `b6a9183`。

### 3.3.4 更新

- 修复 FreeLook 视角设置在重启后被重置：中文状态保存的「前进 / 第三人称 / 第一人称」下次读档匹配不上英文枚举 id，回落到默认第三人称。
- agent 在 `premain`（读档之前）只归一化 FreeLook 的 `mode`；`mods.json` 改动后同步更新 `.monolithic-sha256`，其它设置和文件不动。
- 异常只写 `lunarzh-agent.log`，不阻塞启动；重复运行无副作用。
- 测试游戏版本：Lunar Client 1.8.9 `v2.23.33-2650` / canary `b6a9183`，已在本机验证重启保持。

### 3.3.3 更新

- 适配 Lunar Client `v2.23.33-2650` / canary `b6a9183`（2026-12-05 更新）的混淆重排。
- CFont 改为按方法形状定位，不再依赖 `com.moonsworth.lunar.client.l.f.c` 类名。
- 桥接类运行期重打包到目标类同包后再定义，修复新构建下 Bridge 无法定义的问题。
- 修复模组菜单等 Lunar 原生界面中文空白。
- 测试游戏版本：Lunar Client 1.8.9 `v2.23.33-2650` / canary `b6a9183`，已在本机验证。

### 3.3.2 更新

- 修复从 Config 或兼容界面进入设置时显示无效「网页设置 Beta」入口的问题。
- 网页入口不可用时不再显示按钮，底部改为「恢复默认 / 检查更新 / 完成」三个按钮。
- 主菜单 F7 进入时网页设置入口保持不变。

## 3.3.1 正式版更新

- 设置界面底部新增系统标识，显示 Windows/macOS/Linux 与架构，例如 `Windows x64`、`macOS arm64`。
- 新增 `LunarZhPlatform` 平台变量：`WINDOWS`、`MACOS`、`LINUX` 分别为 1 或 0；平台专属逻辑只在对应值为 1 时执行。
- 打开链接命令、启动器配置路径改为按平台读取；Windows 用 `rundll32`，macOS 用 `open`，Linux 用 `xdg-open`。
- 内置 Noto Sans SC 字体随 jar 分发，首次启动释放到游戏目录 `config/lunarzh/fonts`（`LunarChinese-Regular.ttf`、`LunarChinese-Bold.ttf`、`OFL.txt`），已存在不覆盖，可直接替换；系统字体列表和系统字体目录保留为可选入口。
- 修复版本链接确认框按钮无响应：确认后打开浏览器，取消返回列表。
- 修复「网页设置 Beta」按钮在不可用界面被 Lunar 跳过渲染、底部留空的问题。
- 检查更新增加 5 秒冷却，检查完成后按钮短暂显示「已是最新」。
- 更新检查支持多版本列表选择和 Beta 渠道复选框。
- 本次未做游戏内验证，沿用 3.3.1 Beta3 的兼容逻辑。
- 测试游戏版本：Lunar Client 1.8.9 (v2.23.26-2649) / canary 0cea5e8。
- 兼容版本：Lunar Client 1.8.9 Forge v2.23.23-2648 及以上 2.23.x；更早版本未验证。
- 网页设置暂时下线：只能从原版设置里的「网页设置 Beta」进入，且仅限主菜单。
- 游戏内统一进入原版设置，修复网页设置与书/箱子/工作台等容器界面抢画面、鼠标居中、设置窗口无法关闭的问题。
- 原版设置底部信息改为居中，避免与右下角 Lunar 图标重叠。
- 点击「网页设置 Beta」后立即关闭原版设置界面并显示网页，不再需要再点「完成」。

## 3.3.0 Beta 更新

- 新增网页版完整设置页：翻译、显示、微调、自定义文本、字体、语言文件、高级。
- 自定义文本支持分类侧边栏、搜索、英语/中文双列表格、状态和操作列、顶部与底部分页、按页拉取和行内编辑；字体支持系统列表和自定义字体文件路径；支持恢复默认。
- 主菜单 `F7` 打开网页设置，游戏内 `F7` 打开 Lunar 风格主界面；`Shift+F7` 或 `general.compatGui=true` 进入兼容界面。
- 主菜单右下角「汉」快捷面板：启用翻译、网页 UI、HUD、调试日志和完整设置入口。
- 启动时播放 LunarChinese 动画，翻译就绪后自动淡出。
- 设置主界面左右分栏紧凑布局，底部显示版本号、当前 jar 的 SHA-256 校验值与作者。
- 修复 `F7` 运行时字段不匹配报错、关闭翻译后网页设置无响应、网页命令在首轮轮询后丢失等问题。
- 修复 translateNative 兜底被桥接原样返回挡住的问题。
- 模组列表增加 LunarChinese logo。
- 译文内容和兼容逻辑不变。

## 3.1.1 更新

- `config/lunarzh.lang` 改为先写 `.lunarzh.tmp` 并 sync，再原子替换；写入中断不会留下半截语料库。
- `config/lunarzh-tr.json` 写入前先校验 JSON，不合法不落盘；已有文件先备份为 `.bak`。
- 导出空语料库时跳过写入，避免生成空文件。

## 3.1.0 更新

- 首次启动会把完整中文语料库释放到 `config/lunarzh.lang`。
- 语言表写 `key=中文`，网页 UI 写 `web|English=中文`；只应用与内置译文不同的行。
- 设置里新增「语言文件...」：可重新加载手工修改，或重新导出当前语料库（旧文件自动备份为 `.bak`）。
- 支持 `=`、换行、制表符、反斜杠等字符转义，网页键名里带 `=` 也能正确解析。

## 3.0.0 更新

- 新增设置中心：暂停菜单、原版选项界面左下角按钮，或按 `F7` 打开。
- 新增「启用翻译」总开关，关闭后恢复 Lunar 原文。
- 新增「自定义文本」：按分类/搜索浏览语言表和网页 UI，英文与中文对照编辑，原生标签只读参考；保存后网页 UI 自动刷新。
- 新增字体选择：系统字体列表或自定义 `.ttf/.otf/.ttc` 字体文件。
- 补充 HUD 短标签和 Replay 相关按钮翻译。
- 配置文件和自定义译文兼容 2.1.x/2.2.x，无需手动迁移。

## 2.2.1 修复

- 写入 `launcher.json` 前先校验 JSON；校验失败不写入。
- 首次写入前备份为 `launcher.json.lunarzh.bak`。
- 写入改为临时文件 `launcher.json.lunarzh.tmp` + 原子替换，失败时回退普通替换。
- 字体缓存改为比较完整字节，不再只比较文件长度。
- 默认不把 UI 文本/DOM 写入 `lunarzh-agent.log`；排查时在 `jvmArgs` 加 `-Dlunarzh.debug=1`。
- jar 内包含 `META-INF/LICENSE.txt`、`ASM-LICENSE.txt`、`THIRD_PARTY_NOTICES.txt`。

## 2.2 更新

- 兼容新版 Lunar canary：宽度方法按描述符匹配（当前为 `nZ`），Lunar 小版本更新后不容易失效。
- 网页活动横幅汉化：「30% Off ... Sale Ends in ...」会显示为「赛博周末活动 30% 折扣，剩余 2天 1小时 51分 36秒」。
- HUD 短标签汉化：`No target` → 无目标，`Sprinting` → 疾跑。
- 构建脚本兼容 JDK 8/17，并修复 PowerShell 5 下 jar 打包损坏的问题。

## 2.1 更新

- 中文界面字体由微软等线替换为 **Noto Sans SC**（SIL OFL 1.1），消除字体再分发风险。
- 字体已做子集，覆盖 GB2312 常用字和界面实际用字；字形与旧版略有差异，功能不变。
- 字体许可证随 jar 放在 `lunarzh/fonts/OFL.txt`。

***

## 三步安装

1. **关闭游戏和 Lunar Client 启动器**（不是只关游戏窗口，要在任务管理器里确认没有残留进程）。

2. 把下载的 jar 放进这个文件夹，文件名可以带版本号，不需要改名：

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
- 模组列表里能看到 `LunarChinese 3.3.6`。
- 聊天、玩家名、服务器名和部分专有名词保留原文，属正常现象。

***

## 常见问题

**Q1：装完进游戏还是英文？**

1. 确认是「完全退出」——游戏窗口关了但启动器还在后台，`-javaagent` 不会重新加载。到任务管理器结束所有 `Lunar Client` 和 `javaw` 进程，再启动。

2. 检查配置是否写入：打开

   `%USERPROFILE%\.lunarclient\settings\launcher.json`

   搜索 `jvmArgs`，里面应包含 `-javaagent:...\LunarChinese*.jar`。

3. 确认 mods 目录只放了一个 LunarChinese 模组 jar（文件名可以带版本号），没有别的版本。

**Q2：启动时报 Duplicate mods 或直接崩溃？**

mods 目录里存在多个 LunarChinese 版本。只保留一个（文件名不限，可以带版本号），删除其余文件（`.jar.disabled` 结尾的文件不会被加载，无影响）。

**Q3：能用在别的 Lunar 版本上吗？**

2.2 已按描述符匹配关键方法，`v2.23.23-2648`、`v2.23.24-2648` 和 canary `72ec502` 实测可用。3.3.1 Beta2 在 `v2.23.26-2649` 和 canary `0cea5e8` 实测可用，3.3.2 沿用这套逻辑；3.3.3 改为按方法形状定位 CFont，已适配 `v2.23.33-2650` / canary `b6a9183`。但 Lunar 大版本更新仍可能改类结构，遇到进游戏没汉化或崩溃，先删掉本模组，等适配新版本。

**Q4：安装会改动电脑上的什么文件？**

- `%USERPROFILE%\.lunarclient\settings\launcher.json`：追加 `jvmArgs` 里的 `-javaagent`。
- 同目录首次写入会生成 `launcher.json.lunarzh.bak`；写入过程使用 `launcher.json.lunarzh.tmp`，完成后自动删除。
- `%USERPROFILE%\.lunarclient\ui\<bundle>\assets\`：复制 `lunarzh-r-noto.ttf`、`lunarzh-b-noto.ttf`，用于网页 UI 字体。
- 游戏目录下的 `config\lunarzh\fonts`：释放内置的 `LunarChinese-Regular.ttf`、`LunarChinese-Bold.ttf` 和 `OFL.txt`，已存在不覆盖。
- 字体浏览器默认打开上述内置字体目录，也可点「系统字体目录」跳到当前系统的字体位置，或从「内置字体」返回。
- 更新检查会连接 GitHub 拉取 `update.json`，只读取版本信息，不上传任何数据；可在 `config/lunarzh.cfg` 设置 `general.updateCheck=false` 关闭，`general.updateBeta=true` 让检查包含 Beta 版本。默认不写 UI 文本日志；只有加 `-Dlunarzh.debug=1` 才会写详细调试日志。

**Q5：会被服务器判定作弊吗？**

本模组只做客户端文字本地化（界面翻译 + 字体渲染），不修改玩法数据、不提供任何作弊功能。但属于第三方客户端修改，是否允许请以各服务器规则为准。

**Q6：杀毒软件报风险？**

jar 内含 ASM 字节码库（用于运行时注入翻译），部分杀软会对未签名 jar 提示风险，属误报。可核对上面的 SHA-256。

**Q7：以后更新版本怎么装？**

用新 jar 替换 mods 目录里的旧文件即可，文件名可以带版本号、可以不同；首次启动会自动把当前 jar 路径写进 `-javaagent`，完全退出后再启动一次生效。

***

## 卸载

1. 关闭游戏和启动器。

2. 删除 `mods\forge-1.8.9` 里的 LunarChinese 模组 jar（文件名可以带版本号）。

3. （可选）打开 `launcher.json`，把 `jvmArgs` 里 LunarChinese 相关的 `-javaagent` 参数删掉。

4. （可选）删除 `%USERPROFILE%\.lunarclient\settings\launcher.json.lunarzh.bak`，以及 `launcher.json.lunarzh.tmp`（如果存在）。

5. （可选）删除 `%USERPROFILE%\.lunarclient\ui\*\assets\lunarzh-r-noto.ttf` 和 `lunarzh-b-noto.ttf`。

6. （可选）删除游戏目录下的 `config\lunarzh\fonts` 文件夹。

删除 jar 后游戏即恢复原样；上面 3–6 是模组留下的配置备份和字体副本，不删也不影响游戏，只是会占少量空间。

***

## 版本信息

| 项目      | 内容                                                                 |
| ------- | ------------------------------------------------------------------ |
| 模组名     | LunarChinese                                                       |
| 版本      | 3.3.6                                                              |
| 适用      | Lunar Client 1.8.9 (Forge) / v2.23.33-2650、v2.23.23-2648 及以上 2.23.x |
| 作者      | Trusler、Xi_mizuiro (XXXi)                                          |
| 界面字体    | Noto Sans SC（SIL OFL 1.1，子集）                                       |
| 文件大小    | 3,373,976 字节                                                      |
| SHA-256 | `FFDBAEBE02B41A3C196740A443820B2B983444926725C23C7761BBF82B692459` |
