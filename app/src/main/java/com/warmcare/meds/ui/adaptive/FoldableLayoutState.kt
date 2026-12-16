package com.warmcare.meds.ui.adaptive

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker

enum class DevicePosture {
    COMPACT_SLAB,
    UNFOLDED_DUAL_PANE,
    TABLETOP_SPLIT
}

data class FoldableLayoutState(
    val posture: DevicePosture,
    val isExpandedWidth: Boolean,
    val hasVerticalHinge: Boolean
)

@Composable
fun rememberFoldableLayoutState(): FoldableLayoutState {
    val config = LocalConfiguration.current
    val widthDp = config.screenWidthDp
    val context = LocalContext.current
    var foldingFeature by remember { mutableStateOf<FoldingFeature?>(null) }

    LaunchedEffect(context) {
        val activity = context as? Activity ?: return@LaunchedEffect
        WindowInfoTracker.getOrCreate(activity)
            .windowLayoutInfo(activity)
            .collect { info ->
                foldingFeature = info.displayFeatures.filterIsInstance<FoldingFeature>().firstOrNull()
            }
    }

    val isTabletop = foldingFeature?.let {
        it.state == FoldingFeature.State.HALF_OPENED &&
            it.orientation == FoldingFeature.Orientation.HORIZONTAL
    } ?: false

    val hasVerticalHinge = foldingFeature?.orientation == FoldingFeature.Orientation.VERTICAL
    val isExpanded = widthDp >= 600

    val posture = when {
        isTabletop -> DevicePosture.TABLETOP_SPLIT
        isExpanded -> DevicePosture.UNFOLDED_DUAL_PANE
        else -> DevicePosture.COMPACT_SLAB
    }

    return FoldableLayoutState(
        posture = posture,
        isExpandedWidth = isExpanded,
        hasVerticalHinge = hasVerticalHinge
    )
}
