package pl.czytacz.tts

import android.content.Context

/** Reverb INT8 on CPU with the built-in Polish voice; only the tempo is adjustable. */
data class TtsSettings(
    val speed: Float = 1.0f,
) {
    val engine: EngineType get() = EngineType.REVERB
    val reverbModel: String get() = MODEL
    val reverbVoice: String? get() = null
    val reverbThreads: Int get() = 0

    companion object {
        const val MODEL = "reverb-xnnpack-int8a8"
        private const val PREFS = "tts_settings"
        fun load(c: Context): TtsSettings =
            TtsSettings(speed = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getFloat("speed", 1.0f).coerceIn(0.5f, 2.5f))
    }

    fun save(c: Context) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putFloat("speed", speed).apply()
    }

    fun isVulkan(): Boolean = false
    fun threads(): Int = 0
    fun withThreads(@Suppress("UNUSED_PARAMETER") n: Int): TtsSettings = this

    /** Identifies the loaded voice, so a change of settings reloads the engine. */
    fun engineKey(): String = "reverb:$MODEL"
}
