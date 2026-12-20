# 随手记

随手记是一款面向个人使用的 Android 本地信息记录工具，用于随时保存和查找账号密码、银行卡、电话卡、订阅会员、服务器信息和普通笔记等内容。

应用以本地存储为核心，不提供云同步，不建立账号体系。数据只保存在设备本地，设备之间通过用户主动发起的备份文件进行迁移。

## 功能概述

- 记录的新增、查看、编辑和删除
- 账号密码、银行卡、电话卡、订阅会员、服务器和普通笔记等记录类型
- 自定义字段
- 分类、标签、收藏和置顶
- 关键词搜索、筛选和排序
- 银行卡号、密码等敏感字段的隐藏显示
- 普通字段复制和网址打开
- 记录到期时间和本地提醒
- 加密备份文件导入和导出
- 后续支持设备之间的二维码迁移
- 后续支持完全离线的 OCR 识别

## 技术栈 / 开发环境

### 技术栈

- Kotlin
- Jetpack Compose
- Material 3
- Room：本地数据存储
- DataStore：应用设置存储
- WorkManager：本地提醒任务
- Android Keystore：密钥保护
- Storage Access Framework：备份文件导入和导出

### 开发环境

- Android Studio
- JDK 25
- Android SDK 37
- Gradle 9.5.0
- minSdk 26
- targetSdk 37

## 应用部署 / 构建

### 使用 Android Studio

1. 使用 Android Studio 打开项目根目录。
2. 等待 Gradle 同步完成。
3. 连接 Android 设备或启动模拟器。
4. 运行 `app` 配置。

### 使用命令行构建

Windows PowerShell：

```powershell
.\gradlew.bat assembleDebug
```

macOS / Linux：

```bash
./gradlew assembleDebug
```

Debug APK 默认生成在：

```text
app/build/outputs/apk/debug/app-debug.apk
```

### 安装到设备

Windows PowerShell：

```powershell
.\gradlew.bat installDebug
```

也可以使用 ADB 安装：

```powershell
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

## 使用说明

当前项目处于开发阶段，业务功能正在逐步实现。

计划中的基本使用流程：

1. 打开应用。
2. 选择记录类型。
3. 填写记录内容并保存。
4. 通过分类、标签或搜索查找记录。
5. 对需要关注的记录设置到期时间和提醒。
6. 通过设置中的备份功能导出或导入数据。

敏感信息只保存在本地。备份文件用于设备之间迁移数据，应妥善保管，不要发送给不可信的人或服务。

## 项目地址

<https://github.com/huizhang557/any-recording>
