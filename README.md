# 随手记

随手记是一款以本机存储为主的 Android 便签与待办应用。当前版本：**v1.4.0**。

便签、文件夹、自定义字段与图片 URI 元数据保存在本机 Room 数据库中。应用不提供云同步、广告、统计或第三方数据上传。可选的应用内浏览器仅访问用户确认的 HTTP/HTTPS 地址。

## 当前功能

### 便签与整理

- 创建、编辑、查看、删除、收藏和置顶便签；支持关键词搜索、文件夹筛选、收藏筛选和待办筛选。
- 支持列表和双列瀑布流网格显示；网格图片可完整预览，并可点击放大查看。
- 支持批量选择和删除，按更新时间、创建时间、标题或到期时间排序。
- 支持文件夹新增、重命名、删除；可用上移/下移按钮或按住条目拖动调整顺序。
- 支持便签背景色、收藏背景色、置顶背景色和普通便签背景色设置；设置中也可调整整个应用的主背景色。
- 支持自定义 key/value 字段；敏感字段在详情页默认隐藏。
- 支持图片 URI 附件、待办完成状态、到期时间和提前提醒设置。
- 支持富文本正文，包括段落/标题/列表块、对齐、粗体、斜体、下划线、文字颜色和 HTTP/HTTPS 链接。样式按正文块保存，不提供任意文本范围的独立样式编辑；不接受或生成 HTML。

### 访问锁与提醒

- 文件夹和单条便签可设置访问锁。访问锁仅限制应用界面访问，Room 数据仍以明文存储，并未加密。
- 对设置未来到期时间的便签，可设置本地一次性提醒（当天或提前 3/7/30 天）。Android 13 及以上需要通知权限。
- 编辑、完成或删除记录时会同步取消或更新对应提醒；不包含重复提醒、延期或跨设备同步。

### 备份与恢复

- 通过 Android 系统文件选择器导出或选择备份文件。
- 支持密码加密的 `.anyrecording` 文件和明文 JSON `.json` 文件；导入时自动识别格式。
- 支持合并恢复和替换恢复。替换会删除本机现有记录、文件夹和自定义字段，且不可撤销。
- 图片只备份 URI 元数据，不会复制图片文件；恢复到其他设备或原图片来源不可用时，图片 URI 可能无法访问。
- 加密备份密码遗失后无法恢复；明文 JSON 可被任何能够读取该文件的人查看。

### 浏览器与应用信息

- 可选启用应用内浏览器；启用后底部导航显示入口，仅在用户打开后加载确认的 HTTP/HTTPS 地址。
- 提供关于、主要开源许可、隐私说明和更新日志页面；更新日志按 GitHub Releases 版本显示，支持本机缓存回退。
- 不申请相机权限，不提供二维码迁移或扫码跨设备传输。

## 技术栈与平台

- Kotlin、Jetpack Compose Material 3、Navigation Compose
- ViewModel、StateFlow、Coroutines、Room、KSP
- minSdk 26，targetSdk 37
- 仅提供浅色主题；主背景色可由用户选择预设或输入自定义 HEX 颜色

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

如果设备上安装了不同签名的 Release APK，需要先备份本地数据并卸载旧包；Android 不允许用 Debug 签名覆盖同包名的 Release 签名应用。

## Release 签名

仓库不包含签名资料。请在 Android Studio 使用：

```text
Build > Generate Signed Bundle / APK
```

选择自行安全保存的 JKS 生成签名 Release APK。不要将 JKS、密码或密钥配置提交到仓库。
