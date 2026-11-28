# 第三方声明

本项目代码使用 MIT 许可证，见根目录 `LICENSE`。字体和构建依赖另有许可证：

## Noto Sans SC

- 文件：`src/main/resources/lunarzh/fonts/r.ttf`、`b.ttf`
- 版权：Copyright 2014-2021 Adobe
- 许可证：SIL Open Font License 1.1
- 许可证全文：`src/main/resources/lunarzh/fonts/OFL.txt`

这两个字体是 Noto Sans SC Regular / Bold 的子集，只包含本项目界面需要的字符。

## ASM

- 用途：运行时字节码转换
- 许可证：BSD 3-Clause
- 版权：Copyright (c) 2000-2011 INRIA, France Telecom
- 许可证全文：`licenses/ASM.txt`
- 构建脚本会把 ASM 类打进最终 jar，并在 jar 内放 `META-INF/ASM-LICENSE.txt`。

## Gson

- 用途：仅构建期编译，不打进最终 jar
- 许可证：Apache License 2.0
- 上游：https://github.com/google/gson

## Forge / Lunar Client

本仓库不包含 Forge、Lunar Client、Genesis 或任何 Minecraft/Lunar 的 jar。构建和运行需要用户自行安装合法副本；这些第三方组件的许可证与本项目无关。

## 编译桩

`stubs/src` 里的四个空签名只用于让源码在缺少 Lunar 内部类时能够编译，不会打进最终 jar，也不包含 Lunar 的实现代码。
