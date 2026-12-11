package pl.czytacz.tts

import android.content.Context

/** Reverb is the only engine: model variant (CPU INT8 or Vulkan INT4), voice, tempo, threads. */
data class TtsSettings(
    val reverbModel: String = "reverb-xnnpack-int8a8",
    val reverbVoice: String? = null,
    val speed: Float = 1.0f,
    val reverbThreads: Int = 0,
) {
    val engine: EngineType get() = EngineType.REVERB

    companion object {
        private const val PREFS = "tts_settings"
        fun load(c: Context): TtsSettings {
            val p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val d = TtsSettings()
            return TtsSettings(
                reverbModel = p.getString("reverbModel",d.reverbModel)?.takeIf{ModelCatalog.reverb.any{v->v.id==it}} ?: d.reverbModel,
                reverbVoice = p.getString("reverbVoice", null),
                speed = p.getFloat("speed", d.speed),
                reverbThreads = p.getInt("reverbThreads",0).coerceIn(0,8),
            )
        }
    }

    fun save(c: Context) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("engine", EngineType.REVERB.name)
            .putString("reverbModel", reverbModel)
            .putString("reverbVoice", reverbVoice)
            .putFloat("speed", speed)
            .putInt("reverbThreads",reverbThreads)
            .apply()
    }

    fun isVulkan(): Boolean = reverbModel=="reverb-vulkan-int4"
    fun threads(): Int = if(isVulkan()) 0 else reverbThreads
    fun withThreads(n:Int): TtsSettings = copy(reverbThreads=n)

    /** Identifies the loaded voice, so a change of settings reloads the engine. */
    fun engineKey(): String = "reverb:$reverbModel:$reverbVoice:$reverbThreads"
}
