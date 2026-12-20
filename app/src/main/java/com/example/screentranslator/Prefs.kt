package com.example.screentranslator

import android.content.Context
import android.graphics.Color

object Prefs {
    val THEME_NAMES = listOf("เข้ม", "สว่าง", "ม่วง", "เขียว", "เหลือง")
    private val THEME_BG = listOf("#F0202030", "#F0FFFFFF", "#F04F46E5", "#F0166534", "#F0FDE68A")
    private val THEME_FG = listOf("#FFFFFF", "#202030", "#FFFFFF", "#FFFFFF", "#1F2937")

    private fun sp(c: Context) = c.getSharedPreferences("settings", Context.MODE_PRIVATE)

    fun getInt(c: Context, key: String, def: Int): Int = sp(c).getInt(key, def)

    fun putInt(c: Context, key: String, v: Int) {
        sp(c).edit().putInt(key, v).apply()
    }

    private fun themeIndex(c: Context): Int =
        getInt(c, "theme", 0).coerceIn(0, THEME_BG.size - 1)

    fun themeBg(c: Context): Int = Color.parseColor(THEME_BG[themeIndex(c)])

    fun themeFg(c: Context): Int = Color.parseColor(THEME_FG[themeIndex(c)])
}
