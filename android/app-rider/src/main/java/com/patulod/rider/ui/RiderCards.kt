package com.patulod.rider.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.designsystem.RouteStop
import com.patulod.core.model.Errand
import com.patulod.core.model.ErrandCopy
import com.patulod.core.model.Place

/**
 * An errand's two stops as this rider may see them: the street once they were
 * chosen, otherwise only the area (a ride's pickup, and every drop-off).
 */
@Composable
internal fun riderStops(errand: Errand): List<RouteStop> {
    val colors = PatulodTheme.colors
    return listOf(
        errand.pickup.asStop(if (errand.category.isRide) "Pickup area" else "Pickup", colors.pickup),
        errand.dropoff.asStop("${ErrandCopy.dropoffLabel(errand.category)} area", colors.dropoff),
    )
}

private fun Place.asStop(areaOnly: String, color: Color): RouteStop =
    if (address != null) RouteStop(label, address, color) else RouteStop(area, areaOnly, color)
