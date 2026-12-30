package com.tencent.kuiklybase.chat.compose.ui

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ChatAttachmentPickerTest {

    @Test
    fun pickedAttachmentConvertsInlineBytesAndPreviewFallback() {
        val image = ChatPickedAttachment(
            id = "img-1",
            kind = ChatAttachmentKind.IMAGE,
            name = "shot.png",
            mimeType = "image/png",
            bytesBase64 = "AQID",
            thumbnailBase64 = "BAUG",
            sizeBytes = 3L,
        )
        val part = image.toMessageAttachment()
        assertEquals("img-1", part.id)
        assertEquals("data:image/png;base64,AQID", part.uri)
        assertEquals("data:image/png;base64,BAUG", part.previewUri)
        assertEquals("image/png", part.mimeType)
        assertEquals("shot.png", part.name)
        assertEquals(3L, part.sizeBytes)

        val withLocalPreview = image.copy(
            url = "https://cdn.example/shot.png",
            localPreviewUri = "file:///cache/shot.jpg",
        ).toMessageAttachment()
        assertEquals("https://cdn.example/shot.png", withLocalPreview.uri)
        assertEquals("file:///cache/shot.jpg", withLocalPreview.previewUri)

        val defaultMimeFile = ChatPickedAttachment(
            id = "doc-1",
            kind = ChatAttachmentKind.FILE,
            name = "spec.bin",
            bytesBase64 = "AA==",
        ).toMessageAttachment()
        assertEquals("application/octet-stream", defaultMimeFile.mimeType)
        assertEquals("", defaultMimeFile.previewUri)
    }

    @Test
    fun withAttachmentPickerWiresTilesAndHandlesErrors() = runTest {
        val picked = ChatPickedAttachment(
            id = "p-1",
            kind = ChatAttachmentKind.IMAGE,
            name = "photo.jpg",
            mimeType = "image/jpeg",
            bytesBase64 = "AQI=",
            localPreviewUri = "file:///tmp/photo.jpg",
            sizeBytes = 2L,
        )
        var capturedLimit = -1
        val picker = object : ChatAttachmentPicker {
            override val supportedSources: Set<ChatAttachmentSource> = setOf(
                ChatAttachmentSource.FILE,
                ChatAttachmentSource.PHOTO_LIBRARY,
            )

            override suspend fun pick(source: ChatAttachmentSource): List<ChatPickedAttachment> = listOf(picked)

            override suspend fun pick(
                source: ChatAttachmentSource,
                maxCount: Int,
            ): List<ChatPickedAttachment> {
                capturedLimit = maxCount
                if (source == ChatAttachmentSource.FILE) error("disk denied")
                return listOf(picked)
            }
        }

        var recordedError: Throwable? = null
        val callbacks = ChatCallbacks(onAttachmentRequestError = { recordedError = it })
            .withAttachmentPicker(picker, maxCount = 8)

        assertEquals(
            listOf(ChatAttachmentCommandTile.GALLERY, ChatAttachmentCommandTile.FILE),
            callbacks.attachmentCommandTiles,
        )

        val galleryResult = callbacks.pickAttachmentsFromCommand!!.invoke(ChatAttachmentCommandTile.GALLERY)
        assertEquals(8, capturedLimit)
        assertEquals(1, galleryResult.size)
        assertEquals("p-1", galleryResult.single().id)
        assertEquals("file:///tmp/photo.jpg", galleryResult.single().previewUri)

        // Unsupported source returns empty without throwing.
        val cameraResult = callbacks.pickAttachmentsFromCommand!!.invoke(ChatAttachmentCommandTile.CAMERA)
        assertTrue(cameraResult.isEmpty())

        // Picker failure notifies error hook and returns empty list.
        val fileResult = callbacks.pickAttachmentsFromCommand!!.invoke(ChatAttachmentCommandTile.FILE)
        assertTrue(fileResult.isEmpty())
        assertEquals("disk denied", recordedError?.message)
    }

    @Test
    fun withAttachmentPickerRethrowsCancellationAndPreservesNullPicker() = runTest {
        val cancellingPicker = object : ChatAttachmentPicker {
            override val supportedSources = setOf(ChatAttachmentSource.CAMERA)
            override suspend fun pick(source: ChatAttachmentSource): List<ChatPickedAttachment> {
                throw CancellationException("cancelled")
            }
        }
        val callbacks = ChatCallbacks.Empty.withAttachmentPicker(cancellingPicker)
        assertFailsWith<CancellationException> {
            callbacks.pickAttachmentsFromCommand!!.invoke(ChatAttachmentCommandTile.CAMERA)
        }

        val unchanged = ChatCallbacks.Empty.withAttachmentPicker(null)
        assertNull(unchanged.pickAttachmentsFromCommand)
    }

    @Test
    fun registryResolvesInstalledPickerAndClearsCleanly() {
        ChatAttachmentPickerRegistry.clear()
        assertNull(resolveChatAttachmentPicker(null))

        val picker = object : ChatAttachmentPicker {
            override val supportedSources = setOf(ChatAttachmentSource.PHOTO_LIBRARY)
            override suspend fun pick(source: ChatAttachmentSource) = emptyList<ChatPickedAttachment>()
        }
        ChatAttachmentPickerRegistry.install(picker)
        try {
            assertSame(picker, resolveChatAttachmentPicker(null))
        } finally {
            ChatAttachmentPickerRegistry.clear()
        }
        assertNull(resolveChatAttachmentPicker(null))
    }
}
