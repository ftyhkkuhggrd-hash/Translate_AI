package com.example.screentranslator

import android.content.Context

// ข้อความของโหมดอ่านฟอนต์พิกเซล (ถ้าไม่เจอคีย์ จะไปหาในไฟล์ Strings5/4/3/2/Strings.kt ต่อ)
object S6 {
    private val m: Map<String, Array<String>> = mapOf(
        "pixel_mode" to arrayOf(
            "โหมดอ่านฟอนต์พิกเซลของเกม (เช่น Minecraft)",
            "Pixel-font game mode (e.g. Minecraft)",
            "游戏像素字体模式（如 Minecraft）",
            "ゲームのピクセルフォントモード（Minecraft など）",
            "게임 픽셀 글꼴 모드 (예: Minecraft)"
        ),
        "pixel_hint" to arrayOf(
            "ขยายและปรับภาพก่อนอ่าน ช่วยให้อ่านตัวอักษรเล็กๆ แบบพิกเซลได้แม่นขึ้น แต่ช้าลงเล็กน้อย (ใช้กับภาษาละติน/อังกฤษ)",
            "Enlarges and cleans the image before reading so small pixel-style text is read more accurately, a bit slower (Latin/English text)",
            "识别前先放大并优化图像，使小号像素字更准确，速度稍慢（适用于拉丁字母/英文）",
            "読み取り前に画像を拡大・補正し、小さなピクセル文字を正確に読み取ります。少し遅くなります（ラテン文字/英語向け）",
            "읽기 전에 이미지를 확대·보정하여 작은 픽셀 글자를 더 정확히 읽습니다. 약간 느려집니다 (라틴 문자/영어용)"
        )
    )

    fun t(c: Context, key: String): String {
        val a = m[key] ?: return S5.t(c, key)
        return a[S.lang(c)]
    }
}
