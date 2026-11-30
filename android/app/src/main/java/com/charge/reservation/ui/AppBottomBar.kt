// Shows the top-level destinations available to the current role.
package com.charge.reservation.ui

import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.painterResource
import com.charge.reservation.R

/**
 * Describes a role's bottom navigation destination.
 * @property route the destination's navigation route.
 * @property label the text shown in the navigation bar.
 * @property iconResId the drawable shown above the label.
 */
private data class BottomTab(
    val route: String,
    val label: String,
    val iconResId: Int
)

/**
 * Renders the tabs for the active role and highlights the selected tab.
 * @param activeRole the role whose tabs are visible, or null before role selection.
 * @param selectedRoute the top-level tab route, including while one of its details is open.
 * @param onNavigate opens the route for a tapped tab.
 */
@Composable
fun AppBottomBar(
    activeRole: String?,
    selectedRoute: String,
    onNavigate: (String) -> Unit
) {
    val tabs = when (activeRole) {
        "Entrant" -> listOf(
            BottomTab("home", "Explore", R.drawable.ic_nav_explore),
            BottomTab("lotteries", "Lotteries", R.drawable.ic_nav_lotteries),
            BottomTab("bookings", "Bookings", R.drawable.ic_nav_bookings),
            BottomTab("profile", "Profile", R.drawable.ic_nav_profile)
        )

        "Owner" -> listOf(
            BottomTab("home", "Explore", R.drawable.ic_nav_explore),
            BottomTab("ownerCampsites", "Campsites", R.drawable.ic_nav_campsites),
            BottomTab("ownerLotteries", "Lotteries", R.drawable.ic_nav_lotteries),
            BottomTab("bookings", "Bookings", R.drawable.ic_nav_bookings),
            BottomTab("profile", "Profile", R.drawable.ic_nav_profile)
        )

        "Admin" -> listOf(
            BottomTab("home", "Explore", R.drawable.ic_nav_explore),
            BottomTab("adminCampsites", "Campsites", R.drawable.ic_nav_campsites),
            BottomTab("bookings", "Bookings", R.drawable.ic_nav_bookings),
            BottomTab("admin", "Admin", R.drawable.ic_nav_admin)
        )

        else -> emptyList()
    }

    if (tabs.isEmpty()) return

    NavigationBar {
        tabs.forEach { tab ->
            NavigationBarItem(
                selected = selectedRoute == tab.route,
                onClick = { onNavigate(tab.route) },
                icon = {
                    Icon(
                        painter = painterResource(tab.iconResId),
                        contentDescription = null
                    )
                },
                label = {
                    Text(tab.label)
                }
            )
        }
    }
}