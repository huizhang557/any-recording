# 随手记

随手记是一款完全离线的 Android 本地记录应用，用于快速保存、搜索和管理日常信息。应用不申请 `INTERNET` 权限，不提供云同步或账号体系，记录数据仅保存在当前设备的 Room 数据库中。

当前版本：**v1.0..0**

## 已实现功能

- 新增、查看、编辑和删除记录
- 标题、内容、类型、标签、收藏、置顶和到期时间
- 账号密码、银行卡、电话卡、订阅会员、服务器和普通笔记等记录类型
- 关键词搜索
- 按记录类型、收藏状态、到期状态筛选
- 按更新时间、创建时间、标题和到期时间排序
- 记录详情页与日期选择
- 到期记录管理与提醒列表
- 使用 AlarmManager 调度完全本地的提醒
- Android 13 及以上通知权限处理
- 敏感字段的隐藏与显示
- 普通字段复制和网址打开
- Room 数据库迁移（当前数据库版本 3）

## 离线与隐私

- AndroidManifest 中不声明 `android.permission.INTERNET`
- 不上传记录，不使用远程接口或云服务
- 不建立用户账号
- 所有业务数据保存在设备本地
- 卸载应用或清除应用数据会删除本地记录，请谨慎操作

## 技术栈

- Kotlin 2.2.10
- Jetpack Compose / Material 3
- ViewModel、StateFlow 与 Kotlin Coroutines
- Navigation Compose
- Room 2.8.5
- KSP 2.2.10-2.0.2
- AlarmManager
- Android Gradle Plugin 9.3.3（内置 Kotlin）
- Gradle 9.5.0
- compileSdk / targetSdk 37
- minSdk 26
- Java/Kotlin JVM target 11

AGP 9 内置 Kotlin 与当前 KSP 的生成源码接入需要以下兼容配置：

```properties
android.disallowKotlinSourceSets=false
```

Room 编译器必须通过 KSP 配置，确保生成 `RecordDatabase_Impl`：

```kotlin
ksp(libs.androidx.room.compiler)
```

## 构建与测试

### 环境要求

- Android Studio 兼容 AGP 9.3.3
- JDK 17 或更高版本
- Android SDK 37
- 已连接设备或可用模拟器（真机验证时需要）

### 同步项目

使用 Android Studio 打开项目根目录并执行 Gradle Sync。

### 运行单元测试并构建 Debug APK

Windows PowerShell：

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```

macOS / Linux：

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

Debug APK 输出位置：

```text
app/build/outputs/apk/debug/app-debug.apk
```

### 安装到设备

```powershell
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

也可以直接在 Android Studio 中运行 `app` 配置。

## 当前版本验证结果

v1.0..0 已完成以下验证：

- Gradle Sync 成功
- `:app:testDebugUnitTest :app:assembleDebug` 构建成功
- 7 个单元测试全部通过
- KSP 已生成并编译 `RecordDatabase_Impl`
- Debug APK 成功安装到 Android 真机
- `MainActivity` 成功启动并保持运行
- 启动日志中无 `FATAL EXCEPTION`
- 已修复 ViewModel 默认工厂无法创建实例的问题
- 已修复 Room 数据库实现类未生成导致的启动闪退

## 项目结构

```text
app/src/main/java/com/example/any_recording/
├── MainActivity.kt                # Compose 应用入口与导航
├── RecordViewModel.kt             # 页面状态与记录操作
├── ReminderNotification.kt        # 本地通知
├── ReminderReceiver.kt            # 提醒广播接收器
├── ReminderScheduler.kt           # AlarmManager 调度
├── data/                           # Room 实体、DAO、数据库和仓库
└── ui/                             # Compose 页面与组件
```

## 后续计划

以下功能尚未包含在 v1.0..0：

- 加密备份文件导入和导出
- 设备之间的二维码迁移
- 完全离线 OCR 识别
- 更完整的自动化 UI 测试

## 项目地址

<https://github.com/huizhang557/any-recording>
