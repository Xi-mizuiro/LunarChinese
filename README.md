<a id="readme-top"></a>

<div align="center">

<h1>LunarChinese</h1>

<p><b>Lunar Client 1.8.9 简体中文汉化补丁</b><br>
不改 <code>lunar.jar</code>，一个 jar 同时是 Forge 模组和 Java agent</p>

<p align="center">
  <a href="https://github.com/Xi-mizuiro/LunarChinese/releases/latest"><img alt="Release" src="https://img.shields.io/github/v/release/Xi-mizuiro/LunarChinese?style=flat-square&label=release"></a>
  <a href="https://github.com/Xi-mizuiro/LunarChinese/releases"><img alt="Downloads" src="https://img.shields.io/github/downloads/Xi-mizuiro/LunarChinese/total?style=flat-square"></a>
  <a href="https://github.com/Xi-mizuiro/LunarChinese/blob/main/LICENSE"><img alt="License" src="https://img.shields.io/github/license/Xi-mizuiro/LunarChinese?style=flat-square"></a>
  <img alt="Minecraft 1.8.9" src="https://img.shields.io/badge/Minecraft-1.8.9-3C8527?style=flat-square">
  <img alt="Java 8+" src="https://img.shields.io/badge/Java-8+-437291?style=flat-square">
</p>

<p>
<a href="#安装教程"><strong>安装教程</strong></a> ·
<a href="LunarChinese-安装指南.md">详细安装指南</a> ·
<a href="https://github.com/Xi-mizuiro/LunarChinese/releases/latest">下载最新版本</a> ·
<a href="https://github.com/Xi-mizuiro/LunarChinese/issues">问题反馈</a>
</p>

<img alt="LunarChinese - Lunar Client 1.8 Chinese" src="assets/banner.svg" width="760">

</div>

> **警告**：Lunar Client 的服务条款限制对客户端进行修改、翻译、反向工程或创建衍生作品。本项目属于第三方客户端修改，公开分发和使用前请自行确认条款与授权；作者不对账号、封禁或数据风险负责。

---

## 目录

<details>
<summary>展开目录</summary>

- [项目简介](#项目简介)
- [安装教程](#安装教程)
- [功能特性](#功能特性)
- [汉化范围](#汉化范围)
- [配置](#配置)
- [兼容性](#兼容性)
- [工作原理](#工作原理)
- [构建](#构建)
- [文件校验](#文件校验)
- [项目结构](#项目结构)
- [常见问题](#常见问题)
- [已知限制](#已知限制)
- [路线图](#路线图)
- [参与贡献](#参与贡献)
- [许可证](#许可证)
- [致谢](#致谢)
- [版本记录](#版本记录)

</details>

## 项目简介

Lunar Client 的界面文字由自绘字体 CFont 渲染，不经过 Minecraft 的语言文件，所以资源包和 `zh_CN.json` 都无法覆盖，中文会显示为空白或方块。

LunarChinese 在运行时定位 CFont 的绘制入口，把含中文的文本交给 Minecraft FontRenderer，纯英文仍由 Lunar 原版字体绘制；同时接管排版宽度并补偿行高，让按钮、居中、换行和模组面板保持一致。

为什么不直接改 `lunar.jar`：

- Lunar 每次更新都会覆盖客户端文件，改包方案需要反复重做
- 单个模组可以随 Lunar 更新独立启用或删除
- 安装只改启动器的 JVM 参数，不动游戏本体

<p align="right">(<a href="#readme-top">回到顶部</a>)</p>

## 安装教程

### 环境要求

| 项目 | 要求 |
| --- | --- |
| 系统 | Windows |
| 客户端 | Lunar Client 1.8.9（Forge） |
| 依赖 | 无，不需要单独安装 Java、Forge 或模组加载器 |

### 安装

1. 完全关闭游戏和 Lunar Client 启动器，在任务管理器确认没有 `Lunar Client` / `javaw` 残留进程
2. 把下载的 jar 放进
   `%USERPROFILE%\.lunarclient\profiles\1.8\mods\forge-1.8.9`
   文件名可以带版本号，不需要改名
3. 启动一次游戏，完全退出后再启动一次，让 `-javaagent` 参数生效（首次启动会自动把当前 jar 路径写入 `launcher.json`，文件名变化时会自动替换旧参数）

> **说明**：第一次启动时模组会把 `-javaagent` 写入 `launcher.json` 的 `jvmArgs`。2.2.1 起写入前会生成 `launcher.json.lunarzh.bak`、校验 JSON，并用临时文件原子替换；之后永久生效，不需要重复操作。

### 验证安装

- 模组列表显示 `LunarChinese 3.3.6`
- 打开模组面板（默认右 Shift），分类、模块名、设置项显示中文
- 主菜单按钮显示“单人游戏 / 多人游戏 / 发现 / 商店”

<details>
<summary>卸载与残留说明</summary>

1. 关闭游戏和启动器
2. 删除 `mods\forge-1.8.9` 里的 LunarChinese 模组 jar（文件名可以带版本号）
3. 可选：打开 `launcher.json`，删除 `jvmArgs` 里 LunarChinese 相关的 `-javaagent` 参数
4. 可选：删除 `%USERPROFILE%\.lunarclient\settings\launcher.json.lunarzh.bak`，以及同目录的 `launcher.json.lunarzh.tmp`（如果存在）
5. 可选：删除 `%USERPROFILE%\.lunarclient\ui\*\assets\lunarzh-r-noto.ttf` 和 `lunarzh-b-noto.ttf`
6. 可选：删除游戏目录下的 `config\lunarzh\fonts` 文件夹

删除 jar 后游戏即恢复原样。第 4–6 步是模组留下的备份和字体副本，不删也不影响游戏，只会占少量空间。

</details>

<p align="right">(<a href="#readme-top">回到顶部</a>)</p>

## 功能特性

| 功能 | 说明 |
| --- | --- |
| CFont 中文渲染 | 含中文的文本改由 Minecraft FontRenderer 绘制，面板、HUD、搜索框、回放弹窗不再空白 |
| 保留原版英文 | 纯英文文本直接走 Lunar 原方法，保留 Lunar 原版字体与字距 |
| 宽度接管 | 排版宽度按 Minecraft 实际绘制宽度计算，按钮、居中、换行不再溢出或偏移 |
| 垂直位置补偿 | 按 CFont 字号补偿 MC 9px 字形的行高，可用 `-Dlunarzh.yk` 微调 |
| 网页 UI 汉化 | 通过 CEF 注入 `i18n.js`，覆盖主菜单、Locker、Discover、好友/聊天、Navigator 等页面 |
| 回放界面 | 查看器按钮和镜头、伽马、插值器等设置项在绘制层翻译 |
| 字体合规 | 使用 Noto Sans SC（SIL OFL 1.1）子集，字体可随 jar 合法分发 |
| 译文写入安全 | `lunarzh.lang` 和 `lunarzh-tr.json` 先写临时文件再原子替换，写入前校验，旧文件自动备份 |
| 配置写入安全 | 修改 `launcher.json` 前自动备份、校验 JSON，并用临时文件原子替换 |
| 调试开关 | 日志默认关闭，排查时加 `-Dlunarzh.debug=1` |

<p align="right">(<a href="#readme-top">回到顶部</a>)</p>

## 汉化范围

| 界面 | 内容 |
| --- | --- |
| 主菜单 | 单人游戏 / 多人游戏 / 发现 / 商店、活动横幅 |
| 模组面板 | 分类、模块名、设置项、配置按钮、界面布局 |
| 设置页 | Lunar 设置、回放设置 |
| Locker | 装扮分类、筛选、搜索、已装备状态 |
| Discover | 搜索、分类、最近游玩、热门、查看全部 |
| 好友 / 聊天 | 在线状态、最后在线、空聊天提示、输入框提示 |
| Navigator | 路径点、分组、排序、筛选、空状态提示 |
| 回放 | 查看器按钮、镜头 / 伽马 / 插值器等选项 |

<p align="right">(<a href="#readme-top">回到顶部</a>)</p>

## 配置

暂停菜单、原版「选项」界面左下角都有「LunarChinese 设置」按钮；主菜单按 `F7`（可改）打开原版设置页，游戏内按 `F7` 打开 Lunar 风格主界面，按 `Shift+F7` 直接进入兼容界面；在 `config/lunarzh.cfg` 里把 `general.compatGui` 设为 `true` 后，快捷键默认进兼容界面。网页设置暂时下线，只能从原版设置里的「网页设置 Beta」按钮进入，且仅限主菜单；快捷面板暂时隐藏。Forge 模组列表里同样可以点 Config。

| 选项 | 默认 | 说明 |
| --- | --- | --- |
| 启用翻译 | 开 | 总开关；关闭后恢复 Lunar 原文，语言表与原生标签同时停用 |
| 网页 UI 汉化 | 开 | 主菜单、Locker、Discover、好友等页面，重新打开页面后生效 |
| 活动横幅汉化 | 开 | 促销倒计时文案，重新打开页面后生效 |
| HUD 短标签 | 开 | 翻译 `No target`、`Sprinting` 等 HUD 短标签 |
| 原生英文标签翻译 | 开 | 回放、暂停菜单等绘制层标签，即时生效 |
| 纯英文保留 Lunar 字体 | 开 | 关闭后英文和数字也使用 Minecraft 字体，即时生效 |
| 垂直偏移 | 0.0 | 对应 `-Dlunarzh.yk`，可微调中文的垂直位置 |
| 打开快捷键 | F7 | 在任意界面打开设置，可改 F7/F8/F9/F10/右 Ctrl 或关闭 |
| 兼容界面 | 关 | 仅配置文件 `general.compatGui`；为 `true` 时快捷键直接打开原 MC 风格界面，`Shift+F7` 始终进兼容界面 |
| 网页设置 Beta | 暂时下线 | 仅主菜单原版设置里的「网页设置 Beta」按钮进入，标注不稳定 |
| 检查更新 | 开 | 启动后自动检查；只读取版本清单，不上传数据；可在 `config/lunarzh.cfg` 的 `general.updateCheck` 关闭 |
| 包含 Beta 版本 | 关 | 勾选后更新检查包含 Beta/Alpha/RC 测试版；不勾选只检查正式版；对应 `general.updateBeta` |
| 启动动画 | 开 | 启动时播放 LunarChinese 汉化动画；关闭后直接进入主菜单；对应 `general.introAnimation` |
| 快捷面板 | 暂时隐藏 | 随网页设置一同下线，代码保留 |
| 调试日志 | 关 | 输出到 `~/.lunarclient/lunarzh-agent.log` |
| 自定义文本 | - | 按分类或搜索浏览全部译文（语言表 + 网页 UI），对照英文原文修改中文；保存后网页 UI 自动重载，「原生标签」分类只读参考 |
| 语言文件 | - | 完整中文语料库释放到 `config/lunarzh.lang`，可直接编辑；设置里可重新加载/重新导出，旧文件备份为 `.bak` |
| 选择字体 | Minecraft | 支持内置字体、系统字体列表、系统字体目录和自定义 `.ttf/.otf/.ttc` 字体文件；内置字体释放到游戏目录 `config/lunarzh/fonts`，可直接替换 |

配置保存在 `config/lunarzh.cfg`；GUI 里保存的自定义译文在 `config/lunarzh-tr.json`；完整可编辑语料库在 `config/lunarzh.lang`，语言表写 `key=中文`，网页 UI 写 `web|English=中文`，只应用与内置译文不同的行。

<p align="right">(<a href="#readme-top">回到顶部</a>)</p>

## 兼容性

| Lunar 版本 | 状态 |
| --- | --- |
| v2.23.23-2648 | 2.2 已验证 |
| v2.23.24-2648 | 2.2 已验证 |
| v2.23.26-2649 | 3.3.1 Beta2 已验证，3.3.2 沿用 |
| v2.23.33-2650 | 3.3.4 / 3.3.5 已验证；3.3.6 适配 2026-12-19 更新 |
| canary 72ec502 | 2.2 已验证；2.2.1 沿用 |
| canary 0cea5e8 | 3.3.1 Beta2 已验证，3.3.2 沿用 |
| canary b6a9183 | 3.3.4 / 3.3.5 已验证；3.3.6 适配 2026-12-19 更新 |

### 3.3.6 测试与兼容

| 项目 | 内容 |
| --- | --- |
| 测试游戏版本 | Lunar Client 1.8.9（2026-12-19 更新后的 `lunar.jar`）；3.3.6 已通过离线构建与 premain 冒烟测试，游戏内实测待确认 |
| 兼容版本 | Lunar Client 1.8.9 Forge v2.23.23-2648 及以上 2.23.x；更早版本未验证 |
| 更新检查 | 启动后拉取仓库根目录 `update.json`，只读取版本信息，不上传数据；`general.updateCheck=false` 可关闭 |
| 更新渠道 | 默认只检查正式版；勾选「包含 Beta 版本」后检查 Beta/Alpha/RC 测试版 |
| 多版本选择 | 发现多个新版本时打开版本列表，可自行选择要打开发布页的版本 |

3.3.6 修复 Lunar Client 2026-12-19 更新后汉化时常失效、部分未汉化的问题。新版 Lunar 把语言管理器改由服务注册表（静态 `Map<Class, 组件>`）统一提供，旧版靠扫描客户端单例持有者的发现方式失效后直接放弃；3.3.6 改为从服务注册表按类型取管理器，启动阶段在后台持续重试直到找到，注入后每秒巡检一次语言表，被 Lunar 切换语言或重载冲掉时会自动补回中文。同时补全语言表 569 条新词条与网页 UI 399 条静态译文。字体释放与语言管理器发现拆成独立线程，互不阻塞；旧版 Lunar 的兜底发现逻辑保留。

3.3.5 整理了兼容设置界面：按钮纵向留 4px 间隙、左右两栏间隔 16px，底部一排按钮间距加宽；底部不再显示 SHA-256、jar 大小和系统信息，只留版本与作者，主界面底部也不再显示大小与哈希。新增「启动动画」复选框（`general.introAnimation`），关掉后启动直接进主菜单。

3.3.4 修复 FreeLook 视角设置在重启后被重置：Lunar 的读档早于中文语言表注入，FreeLook 的 `mode` 按本地化显示名序列化，中文状态下存进去的「前进」在下次读档时匹配不上 `Forward`，回落到默认第三人称。现在 agent 在 `premain`（读档之前）只把 FreeLook 的 `mode` 归一化为英文显示名，`mods.json` 改动后同步更新 `.monolithic-sha256` 里的对应哈希；其它设置和文件一律不碰，异常只记日志、不阻塞启动。

3.3.3 适配 Lunar Client 2026-12-05 更新（v2.23.33-2650 / canary b6a9183）后的混淆重排：旧版写死的 `com.moonsworth.lunar.client.l.f.c` 字体入口已不存在，导致模组菜单等原生界面中文空白；本版改为按方法形状定位 CFont，并在运行期把桥接类重打包到目标类同包后再定义。2.2.1 只做配置写入、日志和字体缓存修复；3.0.0 新增设置中心、自定义文本、字体选择等功能；3.1.0 新增可编辑语言文件 `config/lunarzh.lang`；3.1.1 为 `lunarzh.lang` 和 `lunarzh-tr.json` 补上原子写入、写前校验和自动备份；3.3.1 正式版设置界面底部新增系统标识（Windows/macOS/Linux 与架构），为多平台适配做准备；3.3.1 Beta8 修复版本链接确认框按钮无响应；3.3.1 Beta7 修复「网页设置 Beta」按钮在不可用界面被 Lunar 跳过渲染、底部留空的问题；3.3.1 Beta6 更新检查增加 5 秒冷却和按钮结果反馈，小窗口下也能看到检查状态；3.3.1 Beta5 更新检查支持多版本列表选择，不再只按最新版本跳转；3.3.1 Beta4 更新检查新增「包含 Beta 版本」复选框，默认只检查正式版；3.3.1 Beta3 新增启动更新检查和手动检查更新；3.3.1 Beta2 暂时下线网页设置，只能从原版设置里的「网页设置 Beta」进入且仅限主菜单；原版设置底部信息改为居中；游戏内统一进入原版设置，修复网页设置与容器界面抢画面、鼠标居中、无法关闭的问题；点击「网页设置 Beta」后立即关闭原版设置界面并显示网页，不再需要再点「完成」。3.3.0 Beta 新增网页版完整设置页和「汉」快捷面板，自定义文本采用分类侧边栏和英文/中文双列表格，分页固定在顶部和底部，设置主界面左右分栏更紧凑，底部显示版本、jar 校验值与作者，不改变译文与兼容逻辑。发布前建议按安装指南在本机再验证一次。

Lunar 大版本更新可能改动类结构，遇到进游戏没汉化或崩溃，先删除本模组，等适配新版本。

### 更新检查

客户端启动后优先请求 GitHub Releases API（实时），失败后回退仓库根目录的 `update.json` 镜像（jsDelivr fastly / gcore / testingcf，`raw.githubusercontent.com` 兜底），只读取版本号、发布页和说明，不上传任何数据。清单使用 `stable` / `stableUrl` 和 `beta` / `betaUrl` 两组字段：默认只比较正式版，勾选「包含 Beta 版本」后比较测试版。发现多个新版本时打开版本列表，可自行选择要打开的版本，不会强制跳到最新版。手动检查有 5 秒冷却，检查完成后按钮会短暂显示「已是最新」；网络不可用时只显示检查失败，不影响游戏。

<p align="right">(<a href="#readme-top">回到顶部</a>)</p>

## 工作原理

```mermaid
flowchart LR
    A[Lunar CFont 绘制调用] --> B{文本含中文?}
    B -- 否 --> C[Lunar 原版字体]
    B -- 是 --> D[Minecraft FontRenderer]
    D --> E[按 MC 实际宽度排版]
    E --> F[绘制后恢复 unicode 状态]
```

1. `-javaagent` 在 JVM 启动阶段加载 agent；`premain` 在读档前只把 FreeLook 的 `mode` 归一化为英文显示名（前进/第三人称/第一人称 → Forward/Third/First），其它设置不动
2. agent 轮询已加载的类，按方法形状（首参为 Lunar pose 类，`String + double,double,int,boolean`，返回 `float`）定位 CFont 绘制入口，不依赖混淆名
3. 用 ASM 在方法头注入分支：纯英文直接执行原方法，含中文转交桥接类
4. 桥接类定义在 Lunar 的 `GenesisClassLoader` 同包内，调用模组的 `fontDraw` / `textWidth`
5. 绘制时读取并恢复游戏自身的 unicode 字体状态，避免材质包字体来回切换
6. 网页 UI 通过 CEF 的 `eval` 注入 `i18n.js`，用字典、正则和 MutationObserver 翻译新出现的节点

<p align="right">(<a href="#readme-top">回到顶部</a>)</p>

## 构建

### 依赖

- JDK 8 或 JDK 17（脚本以 `-source 8 -target 8` 编译）
- `Forge_v1_8.jar`（来自你自己的 Lunar Client 安装）
- ASM 9.x
- Gson 2.8.x（仅编译期）

把 ASM 和 Gson 放进 `libs/`，或用参数指定路径。第三方 jar 不要提交到仓库。

```powershell
.\build.ps1 `
  -JdkHome "C:\Program Files\Java\jdk1.8.0_xxx" `
  -ForgeJar "$env:USERPROFILE\.lunarclient\offline\multiver\Forge_v1_8.jar" `
  -AsmJar ".\libs\asm-9.7.1.jar" `
  -GsonJar ".\libs\gson-2.8.9.jar"
```

输出：`build\LunarChinese.jar`。

### 构建说明

- `stubs/src` 只用于编译，不会进入 jar
- `LunarZhBridge` 源码保留在 `com.moonsworth.lunar.client.l.f.c` 包内仅用于编译；运行期 agent 会把它的字节重打包到目标 CFont 所在包后再 `defineClass`（Java 要求新类与查找类同包）
- 构建脚本会把 ASM 类打进 jar，避免运行期找不到 ASM9
- 仓库不包含 Lunar、Forge、Genesis 的 jar，需要用户自行安装
- 构建结果会受 JDK、依赖版本影响，不保证与 Release 包字节一致；发布前以 Release 页的 SHA-256 为准
- 建议使用 PowerShell 7 构建；如用 PowerShell 5，请确认 jar 内路径使用 `/` 分隔

<p align="right">(<a href="#readme-top">回到顶部</a>)</p>

## 文件校验

| 项目 | 值 |
| --- | --- |
| 文件 | `LunarChinese-3.3.6.jar`（可直接放进 mods，不需要改名） |
| 版本 | `3.3.6` |
| 大小 | `3,373,976` 字节 |
| SHA-256 | `FFDBAEBE02B41A3C196740A443820B2B983444926725C23C7761BBF82B692459` |

本表对应 3.3.6 发布包；Releases 页的历史版本和最新附件可能有不同的校验值，请以对应 Release 的附件为准。

### 稳定版

| 版本 | 文件 | 大小 | SHA-256 |
| --- | --- | --- | --- |
| `3.3.6` | `LunarChinese-3.3.6.jar` | `3,373,976` 字节 | `FFDBAEBE02B41A3C196740A443820B2B983444926725C23C7761BBF82B692459` |
| `3.3.5` | `LunarChinese-3.3.5.jar` | `3,351,930` 字节 | `1AA60DEDE5CDA0BE22EFAFFC31423A71CFBCC6F9A9BC95EAF612EB34E1C4E58B` |
| `3.3.4` | `LunarChinese-3.3.4.jar` | `3,352,261` 字节 | `9C9D704B8D625D2C6F3052594862D0D6BAF320952B821605A6A63F1BC9B6342B` |
| `3.3.3` | `LunarChinese-3.3.3.jar` | `3,342,641` 字节 | `9C9D9A739AE071C2885ABEC5AACAF4B3F246EB83525FB679A7CDCE6D4B73A980` |
| `3.3.2` | `LunarChinese-3.3.2.jar` | `3,326,899` 字节 | `8A9E8FE30681328C49C4C04E0FC1B7D87122DAF97C6A846E8C37C4520B994692` |
| `3.3.1` | `LunarChinese-3.3.1.jar` | `3,326,872` 字节 | `38A2AF613874942474E0559ED25D09190F8535AF913D6199044B8E04D68D0F0F` |
| `3.2.1` | `LunarChinese.jar` | `3,293,776` 字节 | `3B1F180B92A8BFB2CB6BDA7E04A8A1B82B79E21CA4480B3FD686ABAB94DF022B` |
| `3.2.0` | `LunarChinese.jar` | `3,293,441` 字节 | `8537944E3050C438FE40B78F8A61DF3C91A52D69C3B06F14E0CADA05EF824CA5` |

`3.3.6` 是当前推荐的稳定版，修复 2026-12-19 Lunar 更新后的汉化失效并补全新增词条；3.3.5 整理了设置界面并新增启动动画开关；`3.3.2` 及更早版本在 2026-12-05 之后的 Lunar 构建上字体 Hook 会失效。

<p align="right">(<a href="#readme-top">回到顶部</a>)</p>

## 项目结构

```text
src/main/java/
  lunarzh/                        模组主类、字体、网页/Forge 注入
  lunarzh/agent/                  Java agent 与字节码转换器
  com/moonsworth/lunar/client/l/f/c/
    LunarZhBridge.java            注入到 Lunar 加载器的运行时桥
src/main/resources/lunarzh/
  zh_CN.json                      语言表
  i18n.js                         Web UI 翻译脚本
  fonts/r.ttf, b.ttf, OFL.txt     Noto Sans SC 子集与许可证（释放到 config/lunarzh/fonts）
stubs/src/                        编译期空签名，不打包
build.ps1                         构建脚本
assets/banner.svg                 开场 + 循环动画横幅（纯 SVG/CSS）
```

<p align="right">(<a href="#readme-top">回到顶部</a>)</p>

## 常见问题

<details>
<summary><b>装完进游戏还是英文？</b></summary>

1. 确认是“完全退出”：游戏窗口关了但启动器还在后台，`-javaagent` 不会重新加载。到任务管理器结束所有 `Lunar Client` 和 `javaw` 进程，再启动
2. 检查 `%USERPROFILE%\.lunarclient\settings\launcher.json` 的 `jvmArgs` 是否包含 `-javaagent:...\LunarChinese*.jar`
3. 确认 mods 目录只放了一个 LunarChinese 模组 jar（文件名可以带版本号），没有别的版本

</details>

<details>
<summary><b>启动时报 Duplicate mods 或直接崩溃？</b></summary>

mods 目录里存在多个 LunarChinese 版本。删除旧版本，只保留一个 LunarChinese 模组 jar（文件名不限）；`.jar.disabled` 结尾的文件不会被加载，无影响。

</details>

<details>
<summary><b>FreeLook 视角设置重启后变回第三人称？</b></summary>

3.3.4 已修复：Lunar 读档早于中文语言表注入，FreeLook 的 `mode` 用本地化显示名保存，中文状态的「前进」下次读档匹配不上 `Forward` 就回落默认值。3.3.4 会在启动前把 FreeLook 的 `mode` 归一化为英文，并在 `lunarzh-agent.log` 里留下 `normalize ... -> Forward`。确认 mods 里是 3.3.4 或更高版本（当前 3.3.6），且启动器完全退出后再启动。

</details>

<details>
<summary><b>会被服务器判定作弊吗？</b></summary>

本模组只做客户端文字本地化（界面翻译 + 字体渲染），不修改玩法数据、不提供任何作弊功能。但属于第三方客户端修改，是否允许请以各服务器规则为准。

</details>

<details>
<summary><b>杀毒软件报风险？</b></summary>

jar 内含 ASM 字节码库（用于运行时注入翻译），部分杀软会对未签名 jar 提示风险，属误报。可核对上面的 SHA-256。

</details>

<details>
<summary><b>以后更新版本怎么装？</b></summary>

直接用新版 jar 替换 mods 目录里的旧文件即可，文件名可以带版本号；首次启动会自动把当前路径写进 `-javaagent`，完全退出后再启动一次生效。

</details>

<details>
<summary><b>安装会改动电脑上的什么设置？</b></summary>

- `launcher.json` 的 `jvmArgs`：追加一条 `-javaagent` 指向本 jar
- 首次写入会生成 `launcher.json.lunarzh.bak`；写入过程使用 `launcher.json.lunarzh.tmp`，完成后自动删除
- `%USERPROFILE%\.lunarclient\ui\<bundle>\assets\`：复制 `lunarzh-r-noto.ttf` 和 `lunarzh-b-noto.ttf`，用于网页 UI 字体
- 不联网、不上传数据；默认不写 UI 文本日志，只有加 `-Dlunarzh.debug=1` 才会写详细调试日志

</details>

<p align="right">(<a href="#readme-top">回到顶部</a>)</p>

## 已知限制

- 含中文的整串文本里，英文和数字也会使用 Minecraft 字体；纯英文文本仍保留 Lunar 原版字体
- 网页里的商品名、新闻卡片、活动图片保留英文
- 仅支持 Windows 上的 Lunar Client 1.8.9

<p align="right">(<a href="#readme-top">回到顶部</a>)</p>

## 路线图

- [x] CFont 中文渲染与宽度接管
- [x] 网页 UI、回放界面汉化
- [x] Noto Sans SC 字体与许可证合规
- [x] 配置写入备份与原子替换
- [ ] 中英混排时英文也保留 Lunar 原版字体
- [ ] 覆盖更多网页页面词条
- [ ] 跟进 Lunar 新版本适配

<p align="right">(<a href="#readme-top">回到顶部</a>)</p>

## 参与贡献

- 提交 issue 时附上 Lunar 版本、`latest.log` 和复现步骤
- 提交 PR 前请先用 `build.ps1` 构建并进游戏验证
- 不要提交 Lunar、Forge、Genesis 的 jar 或其他第三方二进制文件

<p align="right">(<a href="#readme-top">回到顶部</a>)</p>

## 许可证

| 内容 | 许可证 | 文件 |
| --- | --- | --- |
| 代码 | MIT | `LICENSE` |
| 字体 | SIL OFL 1.1 | `src/main/resources/lunarzh/fonts/OFL.txt` |
| ASM | BSD 3-Clause | `licenses/ASM.txt` |

其他第三方声明见 `THIRD_PARTY_NOTICES.md`。本项目与 Moonsworth / Lunar Client 无关联。

<p align="right">(<a href="#readme-top">回到顶部</a>)</p>

## 致谢

- [Lunar Client](https://www.lunarclient.com/)（Moonsworth）
- [Noto Sans SC](https://fonts.google.com/noto/specimen/Noto+Sans+SC)（SIL OFL 1.1）
- [ASM](https://asm.ow2.io/)
- 所有参与测试和反馈的玩家

<p align="right">(<a href="#readme-top">回到顶部</a>)</p>

## 版本记录

- **3.3.6**：适配 Lunar Client 2026-12-19 更新：语言管理器改由服务注册表（静态 `Map<Class, 组件>`）提供，旧的客户端单例发现方式失效后模组静默放弃注入；现改为按类型从服务注册表取管理器，后台持续重试直到成功，注入后每秒巡检语言表并在被重载冲掉时自动补回中文。补全语言表 569 条新词条和网页 UI 399 条静态译文；字体释放与语言发现拆分线程，旧版兜底发现保留
- **3.3.5**：整理兼容设置界面：按钮纵向留 4px 间隙、左右两栏间隔 16px、底部按钮间距加宽；去掉底部的 SHA-256、jar 大小和系统信息，只留版本与作者，主界面底部同步去掉大小与哈希；新增「启动动画」复选框，对应 `general.introAnimation`，关闭后启动直接进主菜单
- **3.3.4**：修复 FreeLook 视角设置重启后被重置。Lunar 读档早于中文语言表注入，FreeLook 的 `mode` 按本地化显示名序列化，中文状态保存的「前进」下次读档匹配不上 `Forward`，回落到默认第三人称；现在 agent 在 `premain` 读档前只归一化 FreeLook 的 `mode`，并同步 `.monolithic-sha256`，其它设置不动
- **3.3.3**：适配 Lunar Client `v2.23.33-2650` / canary `b6a9183`（2026-12-05 更新）的混淆重排；CFont 改为按方法形状定位，桥接类运行期重打包到目标类同包后定义，修复模组菜单等原生界面中文空白；本机已用该版本验证
- **3.3.2**：修复从 Config 或兼容界面进入设置时显示无效「网页设置 Beta」入口的问题；不可用时隐藏该按钮并重排底部按钮，主菜单 F7 入口保持不变
- **3.3.1（正式版）**：设置界面底部新增系统标识，显示 Windows/macOS/Linux 与架构；新增 `LunarZhPlatform` 平台变量（WINDOWS/MACOS/LINUX，1 或 0）与平台打开命令、启动器配置路径；内置 Noto Sans SC 字体随 jar 分发，首次启动释放到游戏目录 `config/lunarzh/fonts`，已存在不覆盖，系统字体列表与系统字体目录保留为可选入口；`-javaagent` 自动使用当前 jar 实际路径并替换旧版本参数，文件名可以带版本号、不需要改名；本次未做游戏内验证
- **3.3.1 Beta8**：修复版本链接确认框按钮无响应，补上链接确认回调和浏览器打开；本次未做游戏内验证
- **3.3.1 Beta7**：修复「网页设置 Beta」按钮在不可用界面被 Lunar 跳过渲染、底部留空的问题；按钮始终显示，点击时再判断是否可用；本次未做游戏内验证
- **3.3.1 Beta6**：更新检查增加 5 秒冷却，连续点击不再重复请求接口；按钮检查完成后短暂显示「已是最新」；小窗口高度下也能看到检查结果；本次未做游戏内验证
- **3.3.1 Beta5**：更新检查不再只取最新版本，发现多个新版本时打开版本列表，可自行选择正式版或测试版；列表按渠道过滤，点击版本打开发布页；本次未做游戏内验证
- **3.3.1 Beta4**：更新检查新增「包含 Beta 版本」复选框，勾选后检测 Beta/Alpha/RC 测试版，不勾选只检测正式版；`update.json` 增加 `stable` 与 `beta` 两个渠道；本次未做游戏内验证
- **3.3.1 Beta3**：新增启动后自动检查更新和原版设置里的「检查更新」按钮，读取仓库根目录 `update.json`，只拉取版本信息，不上传数据，可在 `general.updateCheck` 关闭；README 与安装指南补充测试游戏版本和兼容版本；测试版本 Lunar Client 1.8.9 (v2.23.26-2649) / canary 0cea5e8，兼容 v2.23.23-2648 及以上 2.23.x
- **3.3.1 Beta2**：网页设置暂时下线，不再由 `F7` 或悬浮按钮直接打开；只能从原版设置里的「网页设置 Beta」按钮进入，且仅限主菜单，并标注 Beta 不稳定；快捷面板暂时隐藏；原版设置底部信息改为居中，避免与右下角 Lunar 图标重叠；游戏内统一进入原版设置，修复网页设置与书/箱子/工作台等容器界面抢画面、鼠标居中、设置窗口无法关闭的问题；点击「网页设置 Beta」后立即关闭原版设置界面并显示网页，不再需要再点「完成」
- **3.3.0 Beta**：新增网页版完整设置页（翻译、显示、微调、自定义文本、字体、语言文件、高级；文本支持分类侧边栏、搜索、按页拉取、英文/中文双列表格、顶部与底部分页和行内编辑，字体支持系统列表与自定义文件路径，支持恢复默认）；主菜单 `F7` 打开网页设置，游戏内 `F7` 打开 Lunar 风格主界面，`Shift+F7` 或 `general.compatGui=true` 进兼容界面；主菜单右下角「汉」快捷面板；启动动画；设置主界面左右分栏紧凑布局，底部显示版本、jar 的 SHA-256 与作者；修复 `F7` 运行时字段不匹配报错、关闭翻译后网页设置无响应、网页命令在首轮轮询后丢失、translateNative 兜底被桥接原样返回挡住等问题；模组列表增加 LunarChinese logo
- **3.2.1**（稳定版）：设置界面改为左右两栏（「翻译开关」「选项与工具」各 6 项），窄屏自动退回单列，字体名按实际宽度截断；不含网页设置页、启动更新检查和「检查更新」按钮，翻译、配置、快捷键、语言文件、自定义文本与 3.2.0 完全一致
- **3.2.0**（稳定版）：`lunarzh.lang` 与 `lunarzh-tr.json` 改为临时文件 + 原子替换；`lunarzh-tr.json` 写前校验 JSON、旧文件备份为 `.bak`；空语料库不写盘；暂停菜单 `Multiplayer` 按钮汉化为「多人游戏」，修复原生标签替换取不到 Ichor 合并后按钮列表的问题；补上模组图标 `logo.png`
- **3.1.1**：`lunarzh.lang` 与 `lunarzh-tr.json` 改为临时文件 + 原子替换；`lunarzh-tr.json` 写前校验 JSON、旧文件备份为 `.bak`；空语料库不写盘
- **3.1.0**：完整中文语料库释放到 `config/lunarzh.lang`（语言表 + 网页 UI），支持手工编辑、设置内重新加载和重新导出；`=`、换行、反斜杠等字符自动转义
- **3.0.0**：设置中心、启用翻译总开关、快捷键与多入口、自定义文本编辑器（语言表 + 网页 UI + 只读参考，保存后自动刷新）、系统/文件字体选择、HUD 短标签、回放按钮补充翻译；配置与用法兼容 2.1.x/2.2.x
- **2.2.1**：合入 2.1.1 的配置写入备份、JSON 校验、原子替换、调试日志默认关闭和字体缓存按内容比较；保留 2.2 的 canary 兼容、活动横幅与 HUD 汉化
- **2.2**：兼容 canary、活动横幅与 HUD 短标签汉化、构建脚本支持 JDK 8/17、修复 PowerShell 5 打包问题
- **2.1.1**：配置写入备份与原子替换、JSON 校验、调试日志默认关闭、字体缓存按内容比较、许可证补齐
- **2.1**：Noto Sans SC 字体、回放界面标签、垂直位置补偿、源码与构建脚本开源
- 更早版本见 [Releases](https://github.com/Xi-mizuiro/LunarChinese/releases)

<p align="right">(<a href="#readme-top">回到顶部</a>)</p>
