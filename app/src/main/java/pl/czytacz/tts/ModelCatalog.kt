package pl.czytacz.tts

/** One downloadable file of a model. [extract] = unpack a .tar.bz2 into the model folder. */
data class ModelFile(val url: String, val name: String, val sizeBytes: Long, val extract: Boolean = false, val sha256: String? = null)

/** A downloadable voice variant (Reverb CPU INT8 or Vulkan INT4). */
data class ModelVariant(
    val id: String,
    val engine: EngineType,
    val title: String,
    val detail: String,
    val files: List<ModelFile>,
    /** For Reverb: which file is the main program. */
    val program: String? = null,
) {
    val sizeBytes get() = files.sumOf { it.sizeBytes }
}

enum class EngineType(val label: String) {
    REVERB("Reverb (ExecuTorch CPU / Vulkan)"),
}

object ModelCatalog {
    private const val HF = "https://huggingface.co/software-mansion/Reverb-TTS/resolve/v1.0.0"
    /** The Higgs Audio 2 codec decoder exported to ExecuTorch for this app (tools/export_reverb_decoder.py), kept on the repository's `models` branch. */
    const val DECODER_URL = "https://github.com/malcerz/czytacz/raw/models/higgs_audio_2_decoder_xnnpack_fp32.pte"

    private fun reverbCommon() = listOf(
        ModelFile("$HF/model/tokenizer.json", "tokenizer.json", 2_170_389),
        ModelFile("$HF/voices/pl_male_standard.json", "pl_male_standard.json", 8_867),
        ModelFile(DECODER_URL, ReverbEngine.DECODER, 88_501_892),
    )

    /** Reverb programs that run on Android, fastest first. fp16/fp32 exist only for PyTorch and Apple (MLX). */
    val reverb = listOf(
        ModelVariant(
            id = "reverb-xnnpack-int8a8",
            engine = EngineType.REVERB,
            title = "Reverb · int8 (CPU, XNNPACK)",
            detail = "CPU XNNPACK · głos męski",
            files = reverbCommon() + ModelFile("$HF/model/executorch/xnnpack/int8a8/reverb_xnnpack_8da8w.pte", "reverb_xnnpack_8da8w.pte", 325_742_336),
            program = "reverb_xnnpack_8da8w.pte",
        ),
        ModelVariant(
            id = "reverb-vulkan-int4", engine = EngineType.REVERB,
            title = "Reverb · INT4 (GPU Vulkan)", detail = "Vulkan Compute · dekoder FP16 · rozmiar orientacyjny",
            files = listOf(
                ModelFile("$HF/model/tokenizer.json", "tokenizer.json", 2_170_389),
                ModelFile("$HF/voices/pl_male_standard.json", "pl_male_standard.json", 8_867),
                ModelFile("https://huggingface.co/software-mansion/Reverb-TTS/resolve/main/model/executorch/vulkan/int4/reverb_vulkan_int4.pte", "reverb_vulkan_int4.pte", 180_000_000),
                ModelFile("https://huggingface.co/software-mansion/higgs-audio-v2-tokenizer-ExecuTorch/resolve/v1.0.0/decoder/vulkan/fp16/codec_decoder_vulkan_fp16.pte", "codec_decoder_vulkan_fp16.pte", 41_000_000),
            ),program="reverb_vulkan_int4.pte",
        ),
    )

    val reverbEncoder = ModelVariant(
        id = "reverb-voice-encoder", engine = EngineType.REVERB,
        title = "Enkoder własnego głosu", detail = "Higgs Audio 2 · ONNX CPU",
        files = listOf(ModelFile(
            "https://huggingface.co/melser/Higgs-Audio-2-Tokenizer-onnx/resolve/372d4e54f001d1e3fcbb4ac10ac5dd4641af8271/onnx/codec_encoder.onnx",
            "codec_encoder.onnx", 654_000_000, sha256 = "1f55729f7ecc54e79af8ed2d6ce23841ae86a0ef221f7c817130314ea0a0dabd"
        )),
    )
    /** Multilingual Whisper small (q8_0) for audiobook synchronization; used through its file path, not by TTS. */
    val whisper = ModelVariant(
        id = "whisper-small-q8_0", engine = EngineType.REVERB,
        title = "Whisper small q8_0", detail = "whisper.cpp · wielojęzyczny",
        files = listOf(ModelFile("https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-small-q8_0.bin", "ggml-small-q8_0.bin", 264_464_607)),
    )
    val all: List<ModelVariant> = reverb

    fun byId(id: String?): ModelVariant? = all.firstOrNull { it.id == id }
}
