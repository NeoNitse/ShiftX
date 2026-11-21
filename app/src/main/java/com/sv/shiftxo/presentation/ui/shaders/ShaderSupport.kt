package com.sv.shiftxo.presentation.ui.shaders

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalInspectionMode

@Composable
fun isAgslSupported(reduceAnimations: Boolean = false): Boolean {
    return !reduceAnimations &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        !LocalInspectionMode.current
}
