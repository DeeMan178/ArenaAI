package ai.arena.app.data.remote

import ai.arena.app.domain.model.Attachment
import ai.arena.app.domain.model.AttachmentKind
import ai.arena.app.domain.model.AttachmentReader
import ai.arena.app.domain.model.ImagePayload
import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.util.Base64
import android.webkit.MimeTypeMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlin.math.max

/**
 * Импорт вложений в приватное хранилище приложения и подготовка их к отправке в модель:
 * изображения сжимаются, PDF рендерится в картинки страниц, текстовые файлы читаются как текст.
 */
class AttachmentStore(private val context: Context) : AttachmentReader {

    private val attachmentsDir = File(context.filesDir, "attachments").apply { mkdirs() }
    private val imagesDir = File(context.filesDir, "images").apply { mkdirs() }

    suspend fun import(uri: Uri): Attachment = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val name = queryDisplayName(resolver, uri) ?: "file"
        val mime = resolver.getType(uri) ?: guessMime(name)
        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IOException("Не удалось прочитать файл")
        if (bytes.size > MAX_FILE_BYTES) throw IOException("Файл «$name» больше 25 МБ")
        saveBytes(bytes, name, mime)
    }

    suspend fun saveBytes(bytes: ByteArray, name: String, mimeType: String): Attachment =
        withContext(Dispatchers.IO) {
            val id = UUID.randomUUID().toString()
            val safeName = name.replace(Regex("""[^A-Za-z0-9._\-]"""), "_").take(80).ifBlank { "file" }
            val file = File(attachmentsDir, "$id-$safeName")
            file.writeBytes(bytes)
            Attachment(
                id = id,
                path = file.absolutePath,
                name = name,
                mimeType = mimeType,
                sizeBytes = bytes.size.toLong(),
                kind = kindOf(mimeType, name),
            )
        }

    /** Сохраняет сгенерированное изображение, возвращает путь к файлу. */
    suspend fun saveImage(bytes: ByteArray): String = withContext(Dispatchers.IO) {
        val file = File(imagesDir, "${UUID.randomUUID()}.jpg")
        file.writeBytes(bytes)
        file.absolutePath
    }

    override suspend fun readImages(attachment: Attachment): List<ImagePayload> = withContext(Dispatchers.IO) {
        val file = File(attachment.path)
        if (!file.exists()) return@withContext emptyList()
        if (attachment.mimeType == "application/pdf" || attachment.name.endsWith(".pdf", true)) {
            renderPdf(file)
        } else {
            decodeImage(file)?.let { listOf(it) } ?: emptyList()
        }
    }

    override suspend fun readText(attachment: Attachment): String? = withContext(Dispatchers.IO) {
        val file = File(attachment.path)
        if (!file.exists() || attachment.kind != AttachmentKind.TEXT) return@withContext null
        runCatching { file.readText(Charsets.UTF_8).take(MAX_TEXT_CHARS) }.getOrNull()
    }

    private fun decodeImage(file: File): ImagePayload? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, MAX_IMAGE_SIDE)
        }
        val bitmap = BitmapFactory.decodeFile(file.absolutePath, options) ?: return null
        val scaled = scaleDown(bitmap, MAX_IMAGE_SIDE)
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
        if (scaled !== bitmap) scaled.recycle()
        bitmap.recycle()
        return ImagePayload("image/jpeg", Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP))
    }

    private fun renderPdf(file: File): List<ImagePayload> = runCatching {
        PdfRenderer(ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)).use { renderer ->
            val pages = minOf(renderer.pageCount, MAX_PDF_PAGES)
            (0 until pages).mapNotNull { index ->
                renderer.openPage(index).use { page ->
                    val scale = (MAX_IMAGE_SIDE.toFloat() / max(page.width, page.height)).coerceAtMost(2f)
                    val width = (page.width * scale).toInt().coerceAtLeast(1)
                    val height = (page.height * scale).toInt().coerceAtLeast(1)
                    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    val out = ByteArrayOutputStream()
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 80, out)
                    bitmap.recycle()
                    ImagePayload("image/jpeg", Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP))
                }
            }
        }
    }.getOrElse { emptyList() }

    private fun sampleSize(width: Int, height: Int, maxSide: Int): Int {
        var sample = 1
        var w = width
        var h = height
        while (max(w, h) / 2 >= maxSide) {
            w /= 2
            h /= 2
            sample *= 2
        }
        return sample
    }

    private fun scaleDown(bitmap: Bitmap, maxSide: Int): Bitmap {
        val longest = max(bitmap.width, bitmap.height)
        if (longest <= maxSide) return bitmap
        val ratio = maxSide.toFloat() / longest
        return Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * ratio).toInt().coerceAtLeast(1),
            (bitmap.height * ratio).toInt().coerceAtLeast(1),
            true,
        )
    }

    private fun queryDisplayName(resolver: ContentResolver, uri: Uri): String? = runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()

    private fun guessMime(name: String): String {
        val ext = name.substringAfterLast('.', "").lowercase()
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
    }

    private fun kindOf(mime: String, name: String): AttachmentKind {
        val ext = name.substringAfterLast('.', "").lowercase()
        return when {
            mime.startsWith("image/") -> AttachmentKind.IMAGE
            mime == "application/pdf" -> AttachmentKind.DOCUMENT
            mime.startsWith("text/") || mime in TEXT_MIMES || ext in TEXT_EXTENSIONS -> AttachmentKind.TEXT
            else -> AttachmentKind.DOCUMENT
        }
    }

    private companion object {
        const val MAX_FILE_BYTES = 25L * 1024 * 1024
        const val MAX_TEXT_CHARS = 200_000
        const val MAX_IMAGE_SIDE = 1568
        const val MAX_PDF_PAGES = 4

        val TEXT_MIMES = setOf(
            "application/json",
            "application/xml",
            "application/javascript",
            "application/x-yaml",
            "application/yaml",
            "application/sql",
            "application/x-sh",
            "application/typescript",
        )

        val TEXT_EXTENSIONS = setOf(
            "txt", "md", "markdown", "json", "csv", "tsv", "xml", "yaml", "yml", "html", "htm", "css",
            "js", "ts", "tsx", "jsx", "kt", "kts", "java", "py", "rb", "go", "rs", "c", "cpp", "h", "hpp",
            "cs", "php", "sh", "bash", "sql", "log", "ini", "toml", "gradle", "properties", "swift", "dart",
            "lua", "r", "pl", "vue", "svelte",
        )
    }
}
