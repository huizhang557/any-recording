# 随手记

随手记是一款完全离线的 Android 便签与待办应用。所有便签、文件夹、自定义字段和图片 URI 都只保存在设备本地的 Room 数据库中；应用不申请 `INTERNET` 权限，不提供云同步，不使用广告或统计服务。

## 当前功能

### 笔记与文件夹

- 笔记、待办、设置三栏导航
- 新建、编辑、查看和删除便签
- 标题、正文、收藏和置顶
- 关键词搜索与文件夹筛选
- 用户文件夹新增、重命名和删除
- 删除文件夹时，其关联便签自动转为“未分类”，不会删除便签

### 便签内容

- 从系统相册选择一张图片，并持久化读取 URI
- 添加多个自定义键值字段
- 可将每个字段单独标为敏感字段，并在详情页独立显示或隐藏其值
- 设置待办状态及完成状态
- 保存到期日期、时间和当天 / 3 / 7 / 30 天提前值
- 到期信息只保存和展示；当前版本不使用 AlarmManager，也不发送通知
- 可为便签选择主题语义背景色

### 设计与隐私

- 使用 Jetpack Compose Material 3
- 统一的 16dp 页面留白、卡片层级、Material 图标和无障碍描述
- Android 12 及以上使用动态浅色配色
- Android 11 及以下使用 Purple 浅色备用配色
- 仅支持浅色模式
- 不声明 `android.permission.INTERNET`

## 技术栈

- Kotlin 2.2.10
- Android Gradle Plugin 9.3.3 / Gradle 9.5.0
- Jetpack Compose Material 3 / Navigation Compose
- ViewModel、StateFlow、Coroutines
- Room 2.8.5 / KSP 2.2.10-2.0.2
- minSdk 26，targetSdk 37

## 构建与测试

在 Windows PowerShell 中执行：

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```

Debug APK 输出位置：

```text
app/build/outputs/apk/debug/app-debug.apk
```

安装到已连接设备：

```powershell
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

若设备上存在不同签名的 Release APK，请先备份本地数据并卸载旧包；Android 不允许以 Debug 签名覆盖 Release 签名的同包名应用。

## 已验证

- Gradle Sync 与 Debug 构建成功
- 单元测试通过
- KSP 已生成 `RecordDatabase_Impl`
- Debug APK 已在真机安装并成功启动
- 启动日志未发现 `FATAL EXCEPTION`、Room 实现缺失或 ViewModel 构造异常

## Release 签名

本仓库不包含签名资料。请在 Android Studio 使用：

```text
Build > Generate Signed Bundle / APK
```

选择你自己安全保存的 JKS，生成签名 Release APK。不要将 JKS、密码或密钥配置提交到仓库。

## 应用图标

应用使用 Android adaptive launcher icon。替换图标时，请提供 PNG 原图文件（建议至少 1024 × 1024），再生成前景、背景和圆形图标资源；不要将 JKS 或其他敏感发布资料放入 `app/release/` 后提交到 Git。
