package com.sputnik.maps.ui.theme

import androidx.compose.ui.graphics.Color

enum class ThemeMode(val label: String) {
    SYSTEM("Системная"),
    LIGHT("Светлая"),
    DARK("Тёмная"),
}

enum class ContrastLevel(val value: Int, val label: String, val hint: String) {
    STANDARD(0, "Стандартный", "Выразительный баланс"),
    MEDIUM(1, "Средний", "Контраст не ниже 3:1"),
    HIGH(2, "Высокий", "Контраст не ниже 7:1"),
}

/**
 * Six brand themes. Every palette (light/dark/contrast) is generated from [seed]
 * by Material Color Utilities — see tools/generate-themes.mjs.
 */
data class ThemePreset(
    val id: String,
    val name: String,
    val tagline: String,
    val seed: Color,
    val preview: List<Color>,
)

val themePresets: List<ThemePreset> = listOf(
    ThemePreset(
        id = "emerald",
        name = "Изумруд",
        tagline = "Свежий взгляд на город",
        seed = Color(0xFF00796B),
        preview = listOf(Color(0xFF006B5E), Color(0xFF386666), Color(0xFF446179), Color(0xFF9FF2E2)),
    ),
    ThemePreset(
        id = "lavender",
        name = "Лаванда",
        tagline = "Мягкий вечерний вайб",
        seed = Color(0xFF6750A4),
        preview = listOf(Color(0xFF65558F), Color(0xFF625B71), Color(0xFF7D5260), Color(0xFFE9DDFF)),
    ),
    ThemePreset(
        id = "sunset",
        name = "Закат",
        tagline = "Тёплые улицы и краски",
        seed = Color(0xFFC4472D),
        preview = listOf(Color(0xFF9B442E), Color(0xFF77574C), Color(0xFF6C5D2F), Color(0xFFFFDBD0)),
    ),
    ThemePreset(
        id = "ocean",
        name = "Океан",
        tagline = "Глубина и ясность",
        seed = Color(0xFF0B5CAD),
        preview = listOf(Color(0xFF2C5F8E), Color(0xFF515F70), Color(0xFF4F6470), Color(0xFFD1E4FF)),
    ),
    ThemePreset(
        id = "mint",
        name = "Мята",
        tagline = "Лёгкость на каждый день",
        seed = Color(0xFF2E8B57),
        preview = listOf(Color(0xFF2C6A49), Color(0xFF506353), Color(0xFF3C6472), Color(0xFFA9F4C8)),
    ),
    ThemePreset(
        id = "berry",
        name = "Ягода",
        tagline = "Смелый акцент в толпе",
        seed = Color(0xFFA6265E),
        preview = listOf(Color(0xFF9B405F), Color(0xFF74565F), Color(0xFF705772), Color(0xFFFFD9E2)),
    ),
)

val mapStyleNames = listOf(
    "Авто" to "Дороги, пробки и навигация",
    "Город" to "Достопримечательности и кварталы",
    "Ночь" to "Тёмная схема для вечера",
    "Схема" to "Контрастные линии и минимум деталей",
)

fun themePresetById(id: String): ThemePreset = themePresets.firstOrNull { it.id == id } ?: themePresets.first()
