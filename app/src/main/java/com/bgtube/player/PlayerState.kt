package com.bgtube.player

/** Never holds stream URLs: UI state ends up in debuggers and logs. */
sealed interface PlayerStatus {
    data object Idle : PlayerStatus
    data object Loading : PlayerStatus
    data class Ready(val title: String) : PlayerStatus
    data class Failed(val error: PlaybackError) : PlayerStatus
}

data class PlayerState(
    val link: String = "",
    val status: PlayerStatus = PlayerStatus.Idle,
    val mode: PlaybackMode = PlaybackMode.VIDEO,
    val speed: Float = 1f,
    /** What the loaded video offers, highest first. */
    val qualities: List<Int> = emptyList(),
    /** Null is Auto. Each new video starts there. */
    val quality: Int? = null,
)

val PLAYBACK_SPEEDS = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)
