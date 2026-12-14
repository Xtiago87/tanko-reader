package dev.tiago.tankoreader.ui.components

import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview

/** Phone and tablet (portrait) previews, dark theme by default. */
@Preview(name = "Celular", device = Devices.PIXEL_7, showBackground = true, backgroundColor = 0xFF000000)
@Preview(
    name = "Tablet",
    device = "spec:width=800dp,height=1280dp,dpi=320",
    showBackground = true,
    backgroundColor = 0xFF000000,
)
annotation class TankoPreviews
