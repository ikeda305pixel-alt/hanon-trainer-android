package com.hanontrainer.app.data.asr

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import com.hanontrainer.app.domain.asr.AudioPcmUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

data class DecodedAudio(
    val samples: FloatArray,
    val sampleRate: Int,
    val decodedDurationMs: Long,
    val expectedDurationMs: Long,
)

/**
 * MP3（ローカルファイル / SAF URI）を Android 標準 MediaExtractor + MediaCodec で
 * 16kHz モノラル Float PCM（[-1.0f, 1.0f]）へデコードするヘルパー。
 * 出力バッファの全ドレイン・フォーマット変更ごとのチャンク単位リサンプリング・尺計測に対応。
 */
object Mp3PcmDecoder {

    const val TARGET_SAMPLE_RATE = 16_000
    private const val MAX_EOS_STALL_LOOPS = 300

    suspend fun decodeTo16kMonoFloat(
        context: Context,
        uriOrPath: String,
        isLocalFile: Boolean,
    ): FloatArray = decodeWithMetadata(context, uriOrPath, isLocalFile).samples

    suspend fun decodeWithMetadata(
        context: Context,
        uriOrPath: String,
        isLocalFile: Boolean,
    ): DecodedAudio = withContext(Dispatchers.IO) {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            if (isLocalFile) {
                extractor.setDataSource(uriOrPath)
            } else {
                extractor.setDataSource(context, Uri.parse(uriOrPath), null)
            }

            var trackIndex = -1
            var inputFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    trackIndex = i
                    inputFormat = fmt
                    break
                }
            }
            require(trackIndex >= 0 && inputFormat != null) { "オーディオトラックが見つかりません" }
            extractor.selectTrack(trackIndex)

            val mime = inputFormat.getString(MediaFormat.KEY_MIME)
                ?: throw IllegalStateException("MIMEタイプが取得できません")
            val expectedDurationMs = if (inputFormat.containsKey(MediaFormat.KEY_DURATION)) {
                (inputFormat.getLong(MediaFormat.KEY_DURATION) / 1000L).coerceAtLeast(0L)
            } else 0L

            var sampleRate = inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channelCount = inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(inputFormat, null, null, 0)
            codec.start()

            val bufferInfo = MediaCodec.BufferInfo()
            val decodedChunks = mutableListOf<FloatArray>()
            var sawInputEOS = false
            var sawOutputEOS = false
            var eosStallCount = 0

            while (!sawOutputEOS) {
                currentCoroutineContext().ensureActive()

                if (!sawInputEOS) {
                    val inputIndex = codec.dequeueInputBuffer(10_000L)
                    if (inputIndex >= 0) {
                        val inputBuffer = codec.getInputBuffer(inputIndex)
                        if (inputBuffer != null) {
                            val sampleSize = extractor.readSampleData(inputBuffer, 0)
                            if (sampleSize < 0) {
                                codec.queueInputBuffer(
                                    inputIndex,
                                    0,
                                    0,
                                    0L,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM,
                                )
                                sawInputEOS = true
                            } else {
                                codec.queueInputBuffer(
                                    inputIndex,
                                    0,
                                    sampleSize,
                                    extractor.sampleTime,
                                    0,
                                )
                                extractor.advance()
                            }
                        }
                    }
                }

                // 溜まっている出力バッファをすべてドレインする（途中打ち切り・取りこぼし防止）
                while (!sawOutputEOS) {
                    val timeoutUs = if (sawInputEOS) 10_000L else 0L
                    val outputIndex = codec.dequeueOutputBuffer(bufferInfo, timeoutUs)
                    when {
                        outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            val outFmt = codec.outputFormat
                            if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                                sampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                            }
                            if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                                channelCount = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                            }
                        }
                        outputIndex >= 0 -> {
                            eosStallCount = 0
                            if (bufferInfo.size > 0) {
                                val outBuf = codec.getOutputBuffer(outputIndex)
                                if (outBuf != null) {
                                    val chunk = ByteArray(bufferInfo.size)
                                    outBuf.position(bufferInfo.offset)
                                    outBuf.limit(bufferInfo.offset + bufferInfo.size)
                                    outBuf.get(chunk)
                                    val mono = AudioPcmUtils.pcm16ToMonoFloat(
                                        chunk,
                                        channelCount.coerceAtLeast(1),
                                    )
                                    val resampled = if (sampleRate != TARGET_SAMPLE_RATE) {
                                        AudioPcmUtils.resampleLinear(mono, sampleRate, TARGET_SAMPLE_RATE)
                                    } else {
                                        mono
                                    }
                                    if (resampled.isNotEmpty()) {
                                        decodedChunks.add(resampled)
                                    }
                                }
                            }
                            codec.releaseOutputBuffer(outputIndex, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                sawOutputEOS = true
                            }
                        }
                        outputIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (sawInputEOS) {
                                eosStallCount += 1
                            }
                            break
                        }
                        else -> break
                    }
                }

                if (sawInputEOS && !sawOutputEOS && eosStallCount > MAX_EOS_STALL_LOOPS) {
                    break
                }
            }

            val samples = AudioPcmUtils.concatFloatArrays(decodedChunks)
            val decodedDurationMs = (samples.size.toLong() * 1000L) / TARGET_SAMPLE_RATE
            DecodedAudio(
                samples = samples,
                sampleRate = TARGET_SAMPLE_RATE,
                decodedDurationMs = decodedDurationMs,
                expectedDurationMs = expectedDurationMs,
            )
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }
}
