package com.quangln.tv.ui.shared

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.quangln.tv.core.player.MultiViewLayout
import com.quangln.tv.core.player.SlotPlaybackState

@Composable
fun MultiWindowVideoGrid(
    viewModel: QuanglnViewModel,
    layout: MultiViewLayout,
    activeAudioSlot: Int,
    slotStates: List<SlotPlaybackState>,
    showNerds: Boolean,
    showChrome: Boolean,
    isLandscapeOrTv: Boolean,
    modifier: Modifier = Modifier
) {
    val controllers = viewModel.coordinator.controllers

    @Composable
    fun SlotBox(idx: Int, boxModifier: Modifier) {
        val slotState = slotStates.getOrElse(idx) { SlotPlaybackState(idx) }
        VideoSlotSurface(
            controller = controllers[idx],
            slotState = slotState,
            isActiveAudio = idx == activeAudioSlot,
            showNerds = showNerds,
            modifier = boxModifier.clickable(enabled = layout != MultiViewLayout.SINGLE) {
                viewModel.focusAudioSlot(idx)
            },
            showOverlayChrome = showChrome,
            onSurfaceReady = { sv -> viewModel.registerSurfaceView(idx, sv) }
        )
    }

    when (layout) {
        MultiViewLayout.SINGLE -> {
            SlotBox(0, modifier.fillMaxSize())
        }
        MultiViewLayout.SPLIT_2 -> {
            if (isLandscapeOrTv) {
                Row(
                    modifier = modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    SlotBox(0, Modifier.weight(1f).fillMaxHeight())
                    SlotBox(1, Modifier.weight(1f).fillMaxHeight())
                }
            } else {
                Column(
                    modifier = modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    SlotBox(0, Modifier.weight(1f).fillMaxWidth())
                    SlotBox(1, Modifier.weight(1f).fillMaxWidth())
                }
            }
        }
        MultiViewLayout.FOCUS_3 -> {
            Row(
                modifier = modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                SlotBox(0, Modifier.weight(1.55f).fillMaxHeight())
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    SlotBox(1, Modifier.weight(1f).fillMaxWidth())
                    SlotBox(2, Modifier.weight(1f).fillMaxWidth())
                }
            }
        }
        MultiViewLayout.QUAD_4 -> {
            Column(
                modifier = modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    SlotBox(0, Modifier.weight(1f).fillMaxHeight())
                    SlotBox(1, Modifier.weight(1f).fillMaxHeight())
                }
                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    SlotBox(2, Modifier.weight(1f).fillMaxHeight())
                    SlotBox(3, Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
    }
}
