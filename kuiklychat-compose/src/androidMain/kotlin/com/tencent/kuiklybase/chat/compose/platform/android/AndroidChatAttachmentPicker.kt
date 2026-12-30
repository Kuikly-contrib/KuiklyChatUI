package com.tencent.kuiklybase.chat.compose.platform.android

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import com.tencent.kuikly.core.render.android.scheduler.KuiklyRenderCoreContextScheduler
import com.tencent.kuiklybase.chat.compose.ui.ChatAttachmentPicker
import com.tencent.kuiklybase.chat.compose.ui.ChatAttachmentPickerRegistry
import com.tencent.kuiklybase.chat.compose.ui.ChatAttachmentSource
import com.tencent.kuiklybase.chat.compose.ui.ChatPickedAttachment
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import kotlin.coroutines.resume

/**
 * Installs a real Android system attachment picker (photo library, camera, document picker)
 * for Compose Chat UI hosts without pulling in `kuiklychat-ai`.
 */
public object AndroidChatAttachmentPickerRegistry {
    private var picker: AndroidChatAttachmentPicker? = null

    /**
     * Creates and registers an Android [ChatAttachmentPicker] on [ChatAttachmentPickerRegistry].
     *
     * Pass an optional [wrapper] if the host wants to intercept errors (for example showing a Toast)
     * before the picker is registered.
     */
    public fun install(
        activity: Activity,
        wrapper: ((ChatAttachmentPicker) -> ChatAttachmentPicker)? = null,
    ): ChatAttachmentPicker {
        val base = AndroidChatAttachmentPicker(activity)
        picker = base
        val registered = wrapper?.invoke(base) ?: base
        ChatAttachmentPickerRegistry.install(registered)
        return registered
    }

    public fun dispatchActivityResult(requestCode: Int, resultCode: Int, data: Intent?): Boolean =
        picker?.onActivityResult(requestCode, resultCode, data) == true

    public fun dispatchPermissionResult(requestCode: Int, grantResults: IntArray): Boolean =
        picker?.onPermissionResult(requestCode, grantResults) == true

    public fun clear() {
        picker = null
        ChatAttachmentPickerRegistry.clear()
    }
}

private class AndroidChatAttachmentPicker(
    private val activity: Activity,
) : ChatAttachmentPicker {
    override val supportedSources: Set<ChatAttachmentSource> = setOf(
        ChatAttachmentSource.PHOTO_LIBRARY,
        ChatAttachmentSource.CAMERA,
        ChatAttachmentSource.FILE,
    )

    private var pending: CancellableContinuation<List<ChatPickedAttachment>>? = null
    private var pendingSource: ChatAttachmentSource? = null
    private var pendingLimit: Int = 9
    private var pendingCameraUri: Uri? = null
    private var pendingCameraFile: File? = null

    override suspend fun pick(source: ChatAttachmentSource): List<ChatPickedAttachment> =
        pick(source, 9)

    override suspend fun pick(source: ChatAttachmentSource, maxCount: Int): List<ChatPickedAttachment> =
        suspendCancellableCoroutine { continuation ->
            if (pending != null) {
                continuation.resume(emptyList())
                return@suspendCancellableCoroutine
            }
            pending = continuation
            pendingSource = source
            pendingLimit = maxCount.coerceIn(1, 9)
            continuation.invokeOnCancellation {
                if (pending === continuation) {
                    discardChatCameraCapture(activity, pendingCameraUri, pendingCameraFile)
                    pendingCameraUri = null
                    pendingCameraFile = null
                    pending = null
                    pendingSource = null
                }
            }
            launchPicker(source)
        }

    private fun launchPicker(source: ChatAttachmentSource) {
        if (source == ChatAttachmentSource.CAMERA &&
            activity.checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED
        ) {
            activity.requestPermissions(arrayOf(Manifest.permission.CAMERA), CAMERA_PERMISSION_REQUEST)
            return
        }
        val intent = when (source) {
            ChatAttachmentSource.CAMERA -> {
                val capture = createChatCameraCaptureFile(activity)
                if (capture == null) {
                    finish(emptyList(), IllegalStateException("Camera output is unavailable"))
                    return
                }
                val (file, uri) = capture
                pendingCameraFile = file
                pendingCameraUri = uri
                chatCameraCaptureIntent(activity, uri)
            }
            ChatAttachmentSource.PHOTO_LIBRARY -> chatGalleryPickerIntent(pendingLimit)
            ChatAttachmentSource.FILE -> chatDocumentPickerIntent()
        }
        runCatching { activity.startActivityForResult(intent, REQUEST_CODE) }
            .onFailure { error ->
                discardChatCameraCapture(activity, pendingCameraUri, pendingCameraFile)
                pendingCameraUri = null
                pendingCameraFile = null
                finish(emptyList(), error)
            }
    }

    fun onPermissionResult(requestCode: Int, grantResults: IntArray): Boolean {
        if (requestCode != CAMERA_PERMISSION_REQUEST) return false
        if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            pendingSource?.let(::launchPicker)
        } else {
            finish(emptyList(), SecurityException("Camera permission denied"))
        }
        return true
    }

    fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?): Boolean {
        if (requestCode != REQUEST_CODE) return false
        val source = pendingSource
        val cameraUri = pendingCameraUri
        val cameraFile = pendingCameraFile
        pendingCameraUri = null
        pendingCameraFile = null
        if (source == ChatAttachmentSource.CAMERA) {
            if (resultCode != Activity.RESULT_OK || cameraUri == null) {
                discardChatCameraCapture(activity, cameraUri, cameraFile)
                finish(emptyList(), null)
            } else {
                Thread({
                    val result = runCatching {
                        val attachments = listOfNotNull(readAndroidChatAttachment(activity, cameraUri, source, 0))
                        discardChatCameraCapture(activity, cameraUri, cameraFile)
                        attachments
                    }
                    resumeOnContextThread(result)
                }, "kuikly-chat-camera-read").start()
            }
            return true
        }
        if (resultCode != Activity.RESULT_OK || data == null) {
            finish(emptyList(), null)
            return true
        }
        val uris = buildList {
            data.clipData?.let { clip ->
                for (index in 0 until clip.itemCount) add(clip.getItemAt(index).uri)
            }
            data.data?.let { uri -> if (isEmpty()) add(uri) }
        }
        Thread({
            val result = runCatching {
                uris.mapIndexedNotNull { index, uri -> readAndroidChatAttachment(activity, uri, source, index) }
            }
            resumeOnContextThread(result)
        }, "kuikly-chat-attachment-read").start()
        return true
    }

    private fun finish(value: List<ChatPickedAttachment>, error: Throwable?) {
        val result = if (error == null) Result.success(value) else Result.failure(error)
        resumeOnContextThread(result)
    }

    /**
     * Activity results arrive on the Android main thread. Kuikly observables and timers must run
     * on the context queue, so resume the picker continuation there.
     */
    private fun resumeOnContextThread(result: Result<List<ChatPickedAttachment>>) {
        val continuation = pending ?: return
        pending = null
        pendingSource = null
        KuiklyRenderCoreContextScheduler.scheduleTask(0L, Runnable {
            if (continuation.isActive) {
                continuation.resumeWith(result)
            }
        })
    }

    companion object {
        private const val REQUEST_CODE = 4821
        private const val CAMERA_PERMISSION_REQUEST = 4823
    }
}
