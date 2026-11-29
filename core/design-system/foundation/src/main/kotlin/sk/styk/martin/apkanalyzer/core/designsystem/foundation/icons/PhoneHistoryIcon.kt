package sk.styk.martin.apkanalyzer.core.designsystem.foundation.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

internal val PhoneHistoryIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "PhoneHistory",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    )
        .stroke(pathData = "M4.2 12A8.8 8.8 0 1 1 6.8 18.2", width = 2f)
        .stroke(pathData = "M2 9.8L4.2 12.2L6.6 10", width = 2f)
        .stroke(
            pathData = "M11.8 7.4H14.6A1.2 1.2 0 0 1 15.8 8.6V15.4A1.2 1.2 0 0 1 14.6 16.6H11.8A1.2 1.2 0 0 1 10.6 15.4V8.6A1.2 1.2 0 0 1 11.8 7.4Z",
            width = 1.6f,
        )
        .build()
}

private fun ImageVector.Builder.stroke(pathData: String, width: Float): ImageVector.Builder = addPath(
    pathData = addPathNodes(pathData),
    stroke = SolidColor(Color.Black),
    strokeLineWidth = width,
    strokeLineCap = StrokeCap.Round,
    strokeLineJoin = StrokeJoin.Round,
)
