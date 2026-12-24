package com.example.screentranslator

import android.content.Context

// ข้อความของโหมดอ่านบทสนทนาอัตโนมัติ (ถ้าไม่เจอคีย์ จะไปหาในไฟล์ Strings4/3/2/Strings.kt ต่อ)
object S5 {
    private val m: Map<String, Array<String>> = mapOf(
        "auto_select_hint" to arrayOf(
            "ลากกรอบครอบข้อความบทสนทนาหรือโจทย์ในเกม (เลือกครั้งเดียว แอปจะจำไว้)",
            "Drag a box around the game's dialogue or question text (once; it will be remembered)",
            "拖动框选游戏中的对话或题目文字（只需一次，会被记住）",
            "ゲームの会話や問題文を囲んでください（一度だけ。記憶されます）",
            "게임의 대화나 문제 글자를 드래그하여 감싸세요 (한 번만, 기억됩니다)"
        ),
        "auto_on" to arrayOf(
            "เริ่มอ่านและแปลอัตโนมัติ",
            "Auto read & translate started",
            "已开始自动识别并翻译",
            "自動で読み取り・翻訳を開始しました",
            "자동 읽기·번역을 시작했습니다"
        ),
        "auto_off" to arrayOf(
            "หยุดโหมดอัตโนมัติแล้ว",
            "Auto mode stopped",
            "已停止自动模式",
            "自動モードを停止しました",
            "자동 모드를 중지했습니다"
        ),
        "auto_title" to arrayOf("แปลอัตโนมัติ", "Auto translation", "自动翻译", "自動翻訳", "자동 번역")
    )

    fun t(c: Context, key: String): String {
        val a = m[key] ?: return S4.t(c, key)
        return a[S.lang(c)]
    }
}
