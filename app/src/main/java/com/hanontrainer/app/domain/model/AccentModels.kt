package com.hanontrainer.app.domain.model

enum class AudioSourceType(
    val label: String,
    val shortLabel: String,
    val speakerId: String?,
    val isOriginalAccentPack: Boolean,
) {
    US_OFFICIAL("US 公式音声", "US公式", null, false),
    UK_FEMALE("UK 女性 (Sonia)", "UK女", "uk_female", true),
    UK_MALE("UK 男性 (Ryan)", "UK男", "uk_male", true),
    AU_FEMALE("AU 女性 (Natasha)", "AU女", "au_female", true),
    AU_MALE("AU 男性 (William)", "AU男", "au_male", true),
    ;

    companion object {
        val accentPackSources: List<AudioSourceType> =
            listOf(UK_FEMALE, UK_MALE, AU_FEMALE, AU_MALE)

        fun fromSpeakerId(speakerId: String): AudioSourceType? =
            entries.firstOrNull { it.speakerId == speakerId }
    }
}

data class AccentTrack(
    val id: String,
    val unitNumber: Int,
    val patternIndex: Int,
    val sourceType: AudioSourceType,
    val title: String,
    val grammarFocus: String,
    val relativeFilePath: String,
    val modelSentence: String,
    val isStandardPack: Boolean = false,
)

data class AccentRotationConfig(
    val enabled: Boolean = false,
    val order: List<AudioSourceType> = listOf(
        AudioSourceType.US_OFFICIAL,
        AudioSourceType.UK_FEMALE,
        AudioSourceType.AU_MALE,
        AudioSourceType.UK_MALE,
        AudioSourceType.AU_FEMALE,
    ),
    val pauseSeconds: Float = 1.5f,
)
