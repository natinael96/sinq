package com.sinq.app.ui.devotion

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

private fun lineIcon(name: String, path: String): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).addPath(
        pathData = addPathNodes(path),
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.8f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    ).build()

internal val CandleIcon: ImageVector by lazy {
    lineIcon("Candle", "M12 2.5c2 2.500 2.900 4 2.900 5.500a2.900 2.900 0 0 1 -5.800 0c0 -1.500 0.900 -3 2.900 -5.500ZM12 11v2.500M8.500 13.500h7v8h-7Z")
}

internal val ChaliceIcon: ImageVector by lazy {
    lineIcon("Chalice", "M6 3.500h12c0 5.500 -2.200 9 -6 9s-6 -3.500 -6 -9ZM12 12.500v8M8 20.500h8M10 15.500h4")
}
