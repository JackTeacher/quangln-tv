package com.vtvpro.player

import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class MultiViewLayout(val slotCount: Int) {
    SINGLE(1),
    SPLIT_2(2),
    FOCUS_3(3),
    QUAD_4(4)
}

data class SlotState(
    val slotIndex: Int,
    val channelId: String,
    val activeStreamIndex: Int = 0,
    val isRecording: Boolean = false,
    val isFailoverActive: Boolean = false
)

data class MultiWindowUiState(
    val layout: MultiViewLayout = MultiViewLayout.SINGLE,
    val activeAudioSlot: Int = 0,
    val isPipFloating: Boolean = false,
    val isAudioOnly: Boolean = false,
    val slots: List<SlotState> = listOf(
        SlotState(0, "vtv1"),
        SlotState(1, "htvsport"),
        SlotState(2, "bloomberg"),
        SlotState(3, "htv7")
    )
)

class MultiWindowPlayerCoordinator(
    private val players: List<ExoPlayer>
) {
    private val _state = MutableStateFlow(MultiWindowUiState())
    val state = _state.asStateFlow()

    fun setLayout(layout: MultiViewLayout) {
        val safeAudioSlot = _state.value.activeAudioSlot.coerceAtMost(layout.slotCount - 1)
        _state.value = _state.value.copy(layout = layout, activeAudioSlot = safeAudioSlot)
        syncAudioFocus(safeAudioSlot, layout.slotCount)
    }

    fun focusAudioOn(slotIndex: Int) {
        _state.value = _state.value.copy(activeAudioSlot = slotIndex)
        syncAudioFocus(slotIndex, _state.value.layout.slotCount)
    }

    private fun syncAudioFocus(activeIndex: Int, visibleCount: Int) {
        players.forEachIndexed { idx, player ->
            if (idx < visibleCount) {
                player.volume = if (idx == activeIndex) 1f else 0f
                player.playWhenReady = true
            } else {
                player.volume = 0f
                player.playWhenReady = false
            }
        }
    }
}
