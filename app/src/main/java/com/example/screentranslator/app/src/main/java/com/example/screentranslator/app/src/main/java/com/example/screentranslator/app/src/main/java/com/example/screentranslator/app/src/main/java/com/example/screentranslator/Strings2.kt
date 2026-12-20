package com.example.screentranslator

import android.content.Context
import java.util.Locale

// ข้อความของฟีเจอร์ขั้นที่ 6 (ถ้าไม่เจอคีย์ จะไปหาในไฟล์ Strings.kt ต่อ)
object S2 {
    private val m: Map<String, Array<String>> = mapOf(
        "btn_cards" to arrayOf("📚 แฟลชการ์ดคำศัพท์", "📚 Vocabulary flashcards", "📚 单词卡片", "📚 単語カード", "📚 단어 카드"),
        "cards_title" to arrayOf("แฟลชการ์ดคำศัพท์", "Vocabulary flashcards", "单词卡片", "単語カード", "단어 카드"),
        "pop_save" to arrayOf("⭐ เก็บเป็นแฟลชการ์ด", "⭐ Save as flashcard", "⭐ 存为单词卡", "⭐ 単語カードに保存", "⭐ 단어 카드로 저장"),
        "saved_ok" to arrayOf("เก็บเป็นแฟลชการ์ดแล้ว", "Saved as a flashcard", "已存为单词卡", "単語カードに保存しました", "단어 카드로 저장했습니다"),
        "card_counter" to arrayOf("การ์ด %d/%d", "Card %d/%d", "卡片 %d/%d", "カード %d/%d", "카드 %d/%d"),
        "card_front_hint" to arrayOf(
            "ต้นฉบับ (แตะเพื่อดูคำแปล)",
            "Original (tap to see the translation)",
            "原文（点击查看译文）",
            "原文（タップで訳を表示）",
            "원문 (눌러서 번역 보기)"
        ),
        "card_back_hint" to arrayOf(
            "คำแปล (แตะเพื่อดูต้นฉบับ)",
            "Translation (tap to see the original)",
            "译文（点击查看原文）",
            "翻訳（タップで原文を表示）",
            "번역 (눌러서 원문 보기)"
        ),
        "btn_known" to arrayOf("✅ จำได้", "✅ Got it", "✅ 记住了", "✅ 覚えた", "✅ 외웠어요"),
        "btn_notyet" to arrayOf("🔁 ยังไม่ได้", "🔁 Not yet", "🔁 还没记住", "🔁 まだ", "🔁 아직"),
        "btn_remove" to arrayOf("🗑 ลบการ์ด", "🗑 Delete card", "🗑 删除卡片", "🗑 カードを削除", "🗑 카드 삭제"),
        "btn_listen" to arrayOf("🔊 ฟัง", "🔊 Listen", "🔊 朗读", "🔊 聞く", "🔊 듣기"),
        "cards_empty" to arrayOf(
            "ไม่มีการ์ดให้ทบทวน เก็บคำได้จากกล่องคำแปลด้วยปุ่ม ⭐",
            "No cards to review. Save words from the translation popup with the ⭐ button",
            "没有需要复习的卡片。可在译文弹窗中用 ⭐ 按钮收藏单词",
            "復習するカードがありません。翻訳ポップアップの ⭐ ボタンで単語を保存できます",
            "복습할 카드가 없습니다. 번역 팝업의 ⭐ 버튼으로 단어를 저장하세요"
        ),
        "btn_show_all" to arrayOf("แสดงทั้งหมด", "Show all", "显示全部", "すべて表示", "전체 보기"),
        "btn_show_todo" to arrayOf("เฉพาะที่ยังไม่จำได้", "Only not-yet-known", "仅显示未记住的", "未習得のみ", "아직 못 외운 것만"),
        "known_badge" to arrayOf("✅ จำได้แล้ว", "✅ Known", "✅ 已记住", "✅ 習得済み", "✅ 외움"),
        "quick_lang_title" to arrayOf("แปลเป็นภาษา", "Translate into", "翻译成", "翻訳先の言語", "번역할 언어"),
        "quick_lang_set" to arrayOf("เปลี่ยนเป็น %s แล้ว", "Switched to %s", "已切换为 %s", "%s に切り替えました", "%s(으)로 바꿨습니다")
    )

    fun t(c: Context, key: String): String {
        val a = m[key] ?: return S.t(c, key)
        return a[S.lang(c)]
    }

    fun f(c: Context, key: String, vararg args: Any): String =
        String.format(Locale.US, t(c, key), *args)
}
