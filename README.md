# LunarChinese 2.1.1

Lunar Client 1.8.9 的简体中文汉化模组。单个 jar 同时作为 Forge 模组和 Java agent 使用，不修改 `lunar.jar`。

作者：Trusler、Xi_mizuiro (XXXi)  
适用版本：Lunar Client 1.8.9 (Forge)，当前仅测试 `v2.23.24-2648`  
下载：[Latest Release](https://github.com/Xi-mizuiro/LunarChinese/releases/latest)

> **重要说明**：Lunar Client 的服务条款限制对客户端进行修改、翻译、反向工程或创建衍生作品。本项目属于第三方客户端修改，公开分发和使用前请自行确认条款与授权；作者不对账号、封禁或数据风险负责。

## 功能

- Lunar UI 的 CFont 中文文本改由 Minecraft FontRenderer 绘制
- 网页 UI 汉化：主菜单、模组页、设置页、回放界面等
- 暂停菜单 `Lunar Options...` 显示为 `Lunar 选项...`
- 保留纯英文文本的 Lunar 原版字体
- 中文按钮宽度按实际绘制宽度计算，避免文字溢出

## 2.1.1 更新

- 修改 `launcher.json` 前自动生成 `launcher.json.lunarzh.bak`，并改为临时文件 + 原子替换，降低配置损坏风险
- 写入前校验 JSON，校验失败就不覆盖原配置
- 调试日志默认关闭，不再默认记录 UI 文本或 DOM；排查时加 `-Dlunarzh.debug=1`
- 字体缓存判断由“只比文件长度”改为“比较实际内容”，避免同长度字体不更新
- jar 内补齐 MIT、ASM BSD、第三方声明
- README 和安装指南补充作者、精确兼容版本、实际改动文件和卸载残留说明

## 2.1 更新

- 中文界面字体由微软等线（DengXian）替换为 **Noto Sans SC**（SIL OFL 1.1），消除字体随 jar 再分发的版权风险
- 字体子集覆盖 GB2312 常用字和界面实际用字，界面功能不变，字形略有变化
- 字体资源改名为 `lunarzh-r-noto.ttf` / `lunarzh-b-noto.ttf`，避免旧字体被浏览器缓存

## 安装

1. 完全关闭游戏和 Lunar Client 启动器（在任务管理器确认没有残留的 `Lunar Client` / `javaw` 进程）
2. 备份并替换 `%USERPROFILE%\.lunarclient\profiles\1.8\mods\forge-1.8.9` 里的旧 `LunarChinese.jar`
3. 启动一次游戏，完全退出后再启动一次，让 `-javaagent` 参数生效

详细步骤见 [安装指南](LunarChinese-安装指南.md)。

## 文件校验（官方发布包）

- 文件：`LunarChinese.jar`
- 版本：`2.1.1`
- 大小：`3,231,987` 字节
- SHA-256：`EE8F1FD9944F9F2A4456DDA70D569EAA66E49D75CA5D33883ADED4124ED2341E`

## 源码结构

```text
src/main/java/
  lunarzh/                        模组主类、字体、网页/Forge 注入
  lunarzh/agent/                  Java agent 与字节码转换器
  com/moonsworth/lunar/client/l/f/c/
    LunarZhBridge.java            注入到 Lunar 加载器的运行时桥
src/main/resources/lunarzh/
  zh_CN.json                      语言表
  i18n.js                         Web UI 翻译脚本
  fonts/r.ttf, b.ttf, OFL.txt     Noto Sans SC 子集与许可证
stubs/src/                        编译期空签名，不打包
build.ps1                         构建脚本
```

## 构建

需要：

- JDK 8（`javac.exe` 可用）
- `Forge_v1_8.jar`（来自你自己的 Lunar Client 安装）
- ASM 9.x
- Gson 2.8.x（仅编译期）

把 ASM 和 Gson 放进 `libs/`，或者用参数指定路径。第三方 jar 不要提交到仓库。

```powershell
.\build.ps1 `
  -JdkHome "C:\Program Files\Java\jdk1.8.0_xxx" `
  -ForgeJar "$env:USERPROFILE\.lunarclient\offline\multiver\Forge_v1_8.jar" `
  -AsmJar ".\libs\asm-9.7.1.jar" `
  -GsonJar ".\libs\gson-2.8.9.jar"
```

输出：`build\LunarChinese.jar`。

说明：

- `stubs/src` 只用于编译，不会进入 jar。
- `LunarZhBridge` 必须保持在 `com.moonsworth.lunar.client.l.f.c` 包内，运行时由 agent 定义到 Lunar 的类加载器。
- 构建脚本会把 ASM 类打进 jar，避免运行期找不到 ASM9。
- 仓库不包含 Lunar、Forge、Genesis 的 jar，需要用户自行安装。
- 构建结果会受 JDK、依赖版本影响，不保证与 Release 包字节一致；发布前请以 Release 页的 SHA-256 为准。

## 许可证

- 代码：MIT，见 `LICENSE`
- 字体：SIL OFL 1.1，见 `src/main/resources/lunarzh/fonts/OFL.txt`
- ASM：BSD 3-Clause，见 `licenses/ASM.txt`
- 其他第三方声明：见 `THIRD_PARTY_NOTICES.md`

本项目与 Moonsworth / Lunar Client 无关联。使用第三方客户端修改的风险由使用者自行承担。
