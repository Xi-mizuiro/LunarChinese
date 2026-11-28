# libs

构建脚本不会把这里的 jar 提交到仓库（见 `.gitignore`）。需要自己下载：

- ASM 9.7.1：https://repo1.maven.org/maven2/org/ow2/asm/asm/9.7.1/asm-9.7.1.jar
- Gson 2.8.9：https://repo1.maven.org/maven2/com/google/code/gson/gson/2.8.9/gson-2.8.9.jar

Forge 不在这里放，直接用你自己的 Lunar 安装目录：

`%USERPROFILE%\.lunarclient\offline\multiver\Forge_v1_8.jar`

这些 jar 只用于构建，不要上传到 GitHub。
