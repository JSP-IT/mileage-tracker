package fi.jspit.mileagetracker.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

// Two of the Material icons (Apache License 2.0). The library that has them all is far larger than the application.

private const val SIZE = 24f

private fun icon(
    name: String,
    path: String,
) = ImageVector
    .Builder(name, SIZE.dp, SIZE.dp, SIZE, SIZE)
    .addPath(addPathNodes(path), fill = SolidColor(Color.Black))
    .build()

private const val CAR =
    "M18.92,6.01C18.72,5.42 18.16,5 17.5,5h-11c-0.66,0 -1.21,0.42 -1.42,1.01L3,12v8c0,0.55 0.45,1 1,1h1c0.55,0 1,-0.45 1,-1v-1h12v1" +
        "c0,0.55 0.45,1 1,1h1c0.55,0 1,-0.45 1,-1v-8l-2.08,-5.99zM6.5,16c-0.83,0 -1.5,-0.67 -1.5,-1.5S5.67,13 6.5,13s1.5,0.67 1.5,1.5" +
        "S7.33,16 6.5,16zM17.5,16c-0.83,0 -1.5,-0.67 -1.5,-1.5s0.67,-1.5 1.5,-1.5 1.5,0.67 1.5,1.5 -0.67,1.5 -1.5,1.5zM5,11l1.5,-4.5h11" +
        "L19,11H5z"

val CarIcon = icon("Car", CAR)

/** The mark of the application: the car on the brand colour. */
val AppIcon =
    ImageVector
        .Builder("App", 48.dp, 48.dp, 48f, 48f)
        .addPath(
            addPathNodes("M10,0h28a10,10 0,0 1,10 10v28a10,10 0,0 1,-10 10h-28a10,10 0,0 1,-10 -10v-28a10,10 0,0 1,10 -10z"),
            fill = SolidColor(Brand),
        ).addGroup(translationX = 7f, translationY = 7f, scaleX = 34f / SIZE, scaleY = 34f / SIZE)
        .addPath(addPathNodes(CAR), fill = SolidColor(Color.White))
        .clearGroup()
        .build()

val EuroIcon =
    icon(
        "Euro",
        "M15,18.5c-2.51,0 -4.68,-1.42 -5.76,-3.5H15v-2H8.58c-0.05,-0.33 -0.08,-0.66 -0.08,-1s0.03,-0.67 0.08,-1H15V9H9.24" +
            "C10.32,6.92 12.5,5.5 15,5.5c1.61,0 3.09,0.59 4.23,1.57L21,5.3C19.41,3.87 17.3,3 15,3c-3.92,0 -7.24,2.51 -8.48,6H3v2h3.06" +
            "C6.02,11.33 6,11.66 6,12s0.02,0.67 0.06,1H3v2h3.52c1.24,3.49 4.56,6 8.48,6 2.31,0 4.41,-0.87 6,-2.3l-1.78,-1.77" +
            "c-1.13,0.98 -2.6,1.57 -4.22,1.57z",
    )
