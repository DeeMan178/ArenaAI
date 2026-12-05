package ai.arena.app.presentation.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/** Озвучивание ответов модели через системный TextToSpeech. */
class Speaker(context: Context) {

    private var tts: TextToSpeech? = null
    private var ready = false
    private var pendingText: String? = null
    private var counter = 0

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    val available: Boolean get() = ready

    /** Вызывается, когда фраза произнесена. */
    var onUtteranceDone: ((String) -> Unit)? = null

    /** Вызывается, если движок не смог произнести фразу. */
    var onUtteranceError: (() -> Unit)? = null

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            ready = status == TextToSpeech.SUCCESS
            if (ready) {
                runCatching { tts?.language = Locale.getDefault() }
                pendingText?.let { text ->
                    pendingText = null
                    speak(text)
                }
            }
        }
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                _isSpeaking.value = true
            }

            override fun onDone(utteranceId: String?) {
                _isSpeaking.value = false
                utteranceId?.let { onUtteranceDone?.invoke(it) }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                _isSpeaking.value = false
                onUtteranceError?.invoke()
            }
        })
    }

    /** Произносит текст, прерывая текущую речь. */
    fun speak(text: String) {
        val clean = cleanForSpeech(text)
        if (clean.isBlank()) return
        if (!ready) {
            pendingText = clean
            return
        }
        tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, nextId())
    }

    /** Добавляет фразу в очередь (для потокового озвучивания). Возвращает ID фразы. */
    fun enqueue(text: String): String {
        val clean = cleanForSpeech(text)
        val id = nextId()
        if (clean.isBlank() || !ready) return id
        tts?.speak(clean, TextToSpeech.QUEUE_ADD, null, id)
        return id
    }

    fun stop() {
        runCatching { tts?.stop() }
        _isSpeaking.value = false
    }

    fun shutdown() {
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        ready = false
        _isSpeaking.value = false
    }

    private fun nextId(): String = "arena_utt_${counter++}"
}

/** Убирает Markdown-разметку, чтобы речь звучала естественно. */
fun cleanForSpeech(text: String): String = text
    .replace(Regex("""```[\s\S]*?```"""), " Код. ")
    .replace(Regex("""`([^`]*)`"""), "$1")
    .replace(Regex("""!\[[^\]]*]\([^)]*\)"""), "")
    .replace(Regex("""\[([^\]]+)]\([^)]*\)"""), "$1")
    .replace(Regex("""(?m)^\s*#{1,6}\s*"""), "")
    .replace(Regex("""[*_~>|]+"""), " ")
    .replace(Regex("""\s+"""), " ")
    .trim()
