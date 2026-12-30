package com.sputnik.maps.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Attractions
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.DirectionsSubway
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.LocalPharmacy
import androidx.compose.material.icons.rounded.Museum
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Subway
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material.icons.rounded.Tram
import androidx.compose.material.icons.rounded.TurnLeft
import androidx.compose.material.icons.rounded.TurnRight
import androidx.compose.material.icons.rounded.TurnSlightLeft
import androidx.compose.material.icons.rounded.TurnSlightRight
import androidx.compose.material.icons.rounded.UTurnLeft
import androidx.compose.material.icons.rounded.DirectionsTransit
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import com.sputnik.maps.data.MapData
import com.sputnik.maps.data.TransitData
import com.sputnik.maps.data.TransitMode

fun TransitMode.displayLabel(): String = TransitData.modeLabel(this)

fun TransitMode.icon(): ImageVector = when (this) {
    TransitMode.BUS -> Icons.Rounded.DirectionsBus
    TransitMode.TRAM -> Icons.Rounded.Tram
    TransitMode.TROLLEYBUS -> Icons.Rounded.DirectionsBus
    TransitMode.METRO -> Icons.Rounded.Subway
    TransitMode.MCC -> Icons.Rounded.Train
    TransitMode.ELECTRIC_BUS -> Icons.Rounded.DirectionsBus
}

fun MapData.PlaceCategory.icon(): ImageVector = when (this) {
    MapData.PlaceCategory.ATTRACTION -> Icons.Rounded.Attractions
    MapData.PlaceCategory.METRO -> Icons.Rounded.Subway
    MapData.PlaceCategory.CAFE -> Icons.Rounded.LocalCafe
    MapData.PlaceCategory.PARK -> Icons.Rounded.Park
    MapData.PlaceCategory.SHOP -> Icons.Rounded.ShoppingBag
    MapData.PlaceCategory.MUSEUM -> Icons.Rounded.Museum
    MapData.PlaceCategory.STATION -> Icons.Rounded.Train
    MapData.PlaceCategory.PHARMACY -> Icons.Rounded.LocalPharmacy
}

fun MapData.PlaceCategory.shortLabel(): String = when (this) {
    MapData.PlaceCategory.ATTRACTION -> "Места"
    MapData.PlaceCategory.METRO -> "Метро"
    MapData.PlaceCategory.CAFE -> "Кафе"
    MapData.PlaceCategory.PARK -> "Парки"
    MapData.PlaceCategory.SHOP -> "ТЦ"
    MapData.PlaceCategory.MUSEUM -> "Музеи"
    MapData.PlaceCategory.STATION -> "Вокзалы"
    MapData.PlaceCategory.PHARMACY -> "Аптеки"
}

fun MapData.StepIcon.icon(): ImageVector = when (this) {
    MapData.StepIcon.START -> Icons.Rounded.Flag
    MapData.StepIcon.STRAIGHT -> Icons.Rounded.ArrowUpward
    MapData.StepIcon.LEFT -> Icons.Rounded.TurnLeft
    MapData.StepIcon.RIGHT -> Icons.Rounded.TurnRight
    MapData.StepIcon.SLIGHT_LEFT -> Icons.Rounded.TurnSlightLeft
    MapData.StepIcon.SLIGHT_RIGHT -> Icons.Rounded.TurnSlightRight
    MapData.StepIcon.METRO -> Icons.Rounded.Subway
    MapData.StepIcon.BUS -> Icons.Rounded.DirectionsBus
    MapData.StepIcon.TRANSFER -> Icons.Rounded.SwapHoriz
    MapData.StepIcon.ARRIVE -> Icons.Rounded.Place
    MapData.StepIcon.U_TURN -> Icons.Rounded.UTurnLeft
}

/** Russian plural form: pluralRu(2, "маршрут", "маршрута", "маршрутов") == "маршрута". */
fun pluralRu(count: Int, one: String, few: String, many: String): String {
    val mod100 = count % 100
    val mod10 = count % 10
    return when {
        mod100 in 11..14 -> many
        mod10 == 1 -> one
        mod10 in 2..4 -> few
        else -> many
    }
}

/** Picks black or white text for an arbitrary route/line color. */
fun Color.onColor(): Color = if (luminance() > 0.48f) Color(0xFF141414) else Color.White

fun Long.asColor(): Color = Color(this)

/** Deterministic soft color used for avatars and line numbers. */
fun softContainer(color: Color, dark: Boolean): Color =
    if (dark) Color(0xFF1F2A2E).let { it.copy(alpha = 1f) } else Color(0xFFEFF4F2).copy(alpha = 1f)

val WalkIcon: ImageVector get() = Icons.Rounded.DirectionsWalk
val TransitIcon: ImageVector get() = Icons.Rounded.DirectionsTransit
val MetroIcon: ImageVector get() = Icons.Rounded.Subway
val BusIcon: ImageVector get() = Icons.Rounded.DirectionsBus
val PlaceIcon: ImageVector get() = Icons.Rounded.Place
