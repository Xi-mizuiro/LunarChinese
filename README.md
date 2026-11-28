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

## 适用版本

- Lunar Client 1.8.9（Forge）
- 仅适配 `v2.23.24-2648`

## 安装

1. 完全关闭游戏和 Lunar Client 启动器（在任务管理器确认没有残留的 `Lunar Client` / `javaw` 进程）
2. 把 `LunarChinese.jar` 放进：
   `%USERPROFILE%\.lunarclient\profiles\1.8\mods\forge-1.8.9`
3. 启动一次游戏，完全退出后再启动一次，让 `-javaagent` 参数生效

详细步骤和常见问题见 [安装指南](LunarChinese-安装指南.md)。

## 文件校验

- 文件：`LunarChinese.jar`
- 版本：`2.1`
- 大小：`3,412,517` 字节
- SHA-256：`2F05E82C60227914953E3622040FF93A804FB7453F3A6CE57328C3E86B39C2D8`

## 字体与许可证

- 中文界面字体：Noto Sans SC Regular / Bold（子集）
- 字体版权：Copyright 2014-2021 Adobe
- 字体许可证：SIL Open Font License 1.1
- 许可证全文随 jar 放在 `lunarzh/fonts/OFL.txt`
- 旧版微软等线字体已从 jar 中移除

## 已知限制

- 仅针对 Lunar Client 1.8.9，Lunar 更新后可能需要适配
- 聊天、玩家名、服务器名和部分专有名词保留原文
- 仅客户端文字本地化，不修改玩法数据；是否允许请遵守所游玩服务器的规则

## 致谢

- Trusler
- Xi_mizuiro (XXXi)

## 免责声明

本项目与 Moonsworth / Lunar Client 无关联。使用第三方客户端修改的风险由使用者自行承担。

## 代码许可证

暂未指定开源许可证。在仓库添加 `LICENSE` 前，默认保留所有权利。字体部分按上面的 OFL 1.1 单独授权。
