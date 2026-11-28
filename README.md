# LunarChinese 2.1

Lunar Client 1.8.9 的简体中文汉化模组。单个 jar 同时作为 Forge 模组和 Java agent 使用，不修改 `lunar.jar`。

## 功能

- Lunar UI 的 CFont 中文文本改由 Minecraft FontRenderer 绘制
- 网页 UI 汉化：主菜单、模组页、设置页、回放界面等
- 暂停菜单 `Lunar Options...` 显示为 `Lunar 选项...`
- 保留纯英文文本的 Lunar 原版字体
- 中文按钮宽度按实际绘制宽度计算，避免文字溢出

## 2.1 更新

- 中文界面字体由微软等线（DengXian）替换为 **Noto Sans SC**（SIL OFL 1.1），消除字体随 jar 再分发的版权风险
- 字体子集覆盖 GB2312 常用字和界面实际用字，界面功能不变，字形略有变化
- 字体资源改名为 `lunarzh-r-noto.ttf` / `lunarzh-b-noto.ttf`，避免旧字体被浏览器缓存

## 安装

1. 完全关闭游戏和 Lunar Client 启动器（在任务管理器确认没有残留的 `Lunar Client` / `javaw` 进程）
2. 把发布页的 `LunarChinese.jar` 放进：
   `%USERPROFILE%\.lunarclient\profiles\1.8\mods\forge-1.8.9`
3. 启动一次游戏，完全退出后再启动一次，让 `-javaagent` 参数生效

详细步骤见 [安装指南](LunarChinese-安装指南.md)。

## 文件校验（官方发布包）

- 文件：`LunarChinese.jar`
- 版本：`2.1`
- 大小：`3,412,517` 字节
- SHA-256：`2F05E82C60227914953E3622040FF93A804FB7453F3A6CE57328C3E86B39C2D8`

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

## 许可证

- 代码：MIT，见 `LICENSE`
- 字体：SIL OFL 1.1，见 `src/main/resources/lunarzh/fonts/OFL.txt`
- ASM：BSD 3-Clause，见 `licenses/ASM.txt`
- 其他第三方声明：见 `THIRD_PARTY_NOTICES.md`

本项目与 Moonsworth / Lunar Client 无关联。使用第三方客户端修改的风险由使用者自行承担。
