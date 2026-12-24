# 随手记

随手记是一款完全离线的 Android 便签与待办应用。所有便签、文件夹、自定义字段和图片 URI 都只保存在设备本地的 Room 数据库中；应用不申请 `INTERNET` 权限，不提供云同步，不使用广告或统计服务。

当前版本：**v1.1.0**

## v1.1.0 更新内容

### 离线便签体验

- 将原有记录界面重构为笔记、收藏、待办、设置四栏导航。
- 首页支持关键词搜索、文件夹筛选、收藏、查看详情和新建便签。
- 首页便签卡片改为更紧凑的信息布局：文件夹名称位于右上角，底部左侧显示创建日期、右侧显示最近更新日期。
- 支持收藏页，只显示已收藏的便签。
- 支持待办页，可查看并完成待办便签。
- 支持详情页、编辑页和删除确认。

### 文件夹与自定义字段

- 支持文件夹新增、重命名与删除。
- 删除文件夹时，关联便签自动移至“未分类”，不会删除便签。
- 自定义字段支持多个 key/value 对，并显示“字段 1、字段 2”等序号。
- 通过眼睛图标将字段设为敏感；敏感字段在详情页默认隐藏，可逐项显示或隐藏。
- 修复已保存自定义字段在再次编辑时不回显的问题。

### 图片、到期信息与外观

- 正文编辑框右下角提供图片附件入口；可从系统相册选择一张图片，并持久化读取 URI。
- 可移除已选择的图片附件。
- 可保存待办状态、到期日期时间和当天 / 3 / 7 / 30 天提前值。
- 到期信息只保存和展示；当前版本不使用 AlarmManager，也不发送通知。
- 背景色支持紫、绿、黄、蓝四种预设色，也支持输入 `#RRGGBB` 或 `#AARRGGBB` 自定义色号。
- 背景色会实际应用于首页便签卡片和详情内容卡片。
- 新增应用自适应桌面图标资源。

### UI 与可访问性

- 使用 Jetpack Compose Material 3，统一 16dp 页面留白与 8–16dp 内容间距。
- 优化笔记、文件夹、详情、待办、设置和编辑页的卡片层级与空状态。
- 交互操作使用 Material 图标，并提供中文无障碍描述。
- 首页左上角使用菜单图标进入文件夹管理。
- Android 12 及以上使用动态浅色配色；Android 11 及以下使用 Purple 浅色备用配色。
- 仅支持浅色模式。

## 当前功能

- 新建、编辑、查看、删除、收藏和置顶便签。
- 标题、正文、单张系统图片、自定义字段、敏感字段和分类文件夹。
- 关键词搜索、文件夹筛选、收藏筛选和待办筛选。
- 文件夹新增、重命名、删除与记录自动转未分类。
- 待办完成状态、到期日期时间、提前天数和便签背景色。
- 不声明 `android.permission.INTERNET`。

## 暂未实现 / 后续计划

以下项目已经记录，当前版本不会显示为可用功能：

- 正文录音：录制、保存、播放和删除音频附件。
- 相机拍照：相机输出 URI、文件持久化和图片管理。
- 完整富文本编辑：标题级别、字号、字重、字体、文字颜色、段落对齐、有序/无序列表、链接和格式持久化。
  - 编辑页当前的粗体、斜体、下划线仅为本次编辑期间的视觉状态，不会保存为富文本格式。
- 多图片、图片预览、裁剪和附件管理。
- 到期提醒通知、提醒完成/延期/续期策略。
- 加密备份导入导出与设备迁移。
- 云同步、账号体系和多设备同步。
- 深色模式、平板/折叠屏专用布局和完整 UI 自动化测试。

## 技术栈

- Kotlin 2.2.10
- Android Gradle Plugin 9.3.3 / Gradle 9.5.0
- Jetpack Compose Material 3 / Navigation Compose
- ViewModel、StateFlow、Coroutines
- Room 2.8.5 / KSP 2.2.10-2.0.2
- minSdk 26，targetSdk 37

## 构建与测试

Windows PowerShell：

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

如果设备上存在不同签名的 Release APK，需要先备份本地数据并卸载旧包；Android 不允许以 Debug 签名覆盖 Release 签名的同包名应用。

## v1.1.0 验证结果

- Gradle Sync 与 Debug 构建成功。
- `:app:testDebugUnitTest`：4 个单元测试通过。
- KSP 已生成 `RecordDatabase_Impl`。
- Debug APK 已安装至真机并成功启动。
- 启动日志未发现 `FATAL EXCEPTION`、Room 实现缺失或 ViewModel 构造异常。

## Release 签名

本仓库不包含签名资料。请在 Android Studio 使用：

```text
Build > Generate Signed Bundle / APK
```

选择你自己安全保存的 JKS，生成签名 Release APK。不要将 JKS、密码或密钥配置提交到仓库。
