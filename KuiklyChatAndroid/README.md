# KuiklyChatAndroid

Android native bridge for Compose Chat UI：

- `KRChatByteCacheModule` — 媒体字节缓存
- `KRChatImageAdapter` — HTTP / assets / file / SVG 图片加载

Publish artifact: `com.tencent.kuiklybase:KuiklyChatAndroid`.

## 接入

```kotlin
// build.gradle.kts
implementation("com.tencent.kuiklybase:KuiklyChatAndroid:<version>")

// Application 或 KuiklyRenderActivity 初始化时（一次性）
KuiklyChatAndroid.registerDefaultImageAdapter(applicationContext)

// KuiklyRenderActivity.registerExternalModule
moduleExport(KRChatByteCacheModule.MODULE_NAME) {
    KRChatByteCacheModule()
}
```

Kotlin 侧还需在 `createExternalModules()` 合并 `chatByteCacheExternalModules()`。

内置图标资源随 `kuiklychat-compose` KMP AAR 的 `assets/common/` 自动合并，无需在宿主手抄 SVG。

## Android 原生附件选择器（内置于 `kuiklychat-compose`）

相机 / 相册 / 文档选择器已下沉至 `kuiklychat-compose` 的 `androidMain`（`AndroidChatAttachmentPickerRegistry`），Android UI 宿主无需引入 `kuiklychat-ai`：

1. 在 `androidApp/build.gradle.kts` 添加 `implementation("com.tencent.kuiklybase:kuiklychat-compose:<version>")`（或在共享模块以 `api(...)` 导出）。
2. 在 `Activity` 生命周期绑定：
   - `onCreate`：`AndroidChatAttachmentPickerRegistry.install(this)`（可传入可选 `wrapper` 拦截异常弹 Toast）
   - `onActivityResult`：`AndroidChatAttachmentPickerRegistry.dispatchActivityResult(requestCode, resultCode, data)`
   - `onRequestPermissionsResult`：`AndroidChatAttachmentPickerRegistry.dispatchPermissionResult(requestCode, grantResults)`
   - `onDestroy`：`AndroidChatAttachmentPickerRegistry.clear()`
3. 使用相机来源时，在 `AndroidManifest.xml` 声明 `CAMERA` 权限与 `FileProvider`（authority 固定为 `${applicationId}.kuiklychat.fileprovider`，指向缓存目录 `chat-camera/`）。

## 自定义图片加载

若宿主已有 `IKRImageAdapter`，可只参考 `KRChatImageAdapter` 中的 SVG / assets 分支，或在其上组合；默认实现通过 `KuiklyRenderAdapterManager.krImageAdapter` 注册。
