package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.NightlightRound
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.graphics.vector.ImageVector

enum class MainDestination(
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("الرئيسية", Icons.Filled.Home, Icons.Outlined.Home),
    QURAN("القرآن", Icons.Filled.MenuBook, Icons.Outlined.MenuBook),
    TASBEEH("المسبحة", Icons.Filled.SelfImprovement, Icons.Outlined.SelfImprovement),
    ADHKAR("الأذكار", Icons.Filled.NightlightRound, Icons.Outlined.NightlightRound),
    LIBRARY("المكتبة", Icons.Filled.Book, Icons.Outlined.Book),
    SETTINGS("الإعدادات", Icons.Filled.Settings, Icons.Outlined.Settings);

    companion object {
        val bottomNavItems: List<MainDestination> = listOf(
            HOME, QURAN, TASBEEH, ADHKAR, LIBRARY
        )
    }
}
