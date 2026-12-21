package com.example.screentranslator

import android.content.Context
import java.util.Locale

// ข้อความของฟีเจอร์แปลเสียงพูด (ถ้าไม่เจอคีย์ จะไปหาใน Strings2.kt และ Strings.kt ต่อ)
object S3 {
    private val m: Map<String, Array<String>> = mapOf(
        "btn_speech" to arrayOf(
            "🎤 แปลเสียงพูด (คุยกับคนต่างชาติ)",
            "🎤 Voice translate (conversation)",
            "🎤 语音翻译（对话）",
            "🎤 音声翻訳（会話）",
            "🎤 음성 번역 (대화)"
        ),
        "sp_title" to arrayOf("แปลเสียงพูด", "Voice translation", "语音翻译", "音声翻訳", "음성 번역"),
        "sp_my_lang" to arrayOf("ภาษาของฉัน", "My language", "我的语言", "自分の言語", "내 언어"),
        "sp_other_lang" to arrayOf("ภาษาของอีกฝ่าย", "Other person's language", "对方的语言", "相手の言語", "상대방 언어"),
        "sp_me" to arrayOf("🎤 ฉันพูด (%s → %s)", "🎤 I speak (%s → %s)", "🎤 我说（%s → %s）", "🎤 自分が話す（%s → %s）", "🎤 내가 말함 (%s → %s)"),
        "sp_other" to arrayOf("🎤 อีกฝ่ายพูด (%s → %s)", "🎤 They speak (%s → %s)", "🎤 对方说（%s → %s）", "🎤 相手が話す（%s → %s）", "🎤 상대가 말함 (%s → %s)"),
        "sp_auto" to arrayOf(
            "อ่านคำแปลออกเสียงอัตโนมัติ",
            "Read translations aloud automatically",
            "自动朗读译文",
            "訳を自動で読み上げる",
            "번역을 자동으로 읽어 주기"
        ),
        "sp_replay" to arrayOf(
            "🔊 ฟังคำแปลล่าสุดอีกครั้ง",
            "🔊 Replay last translation",
            "🔊 重播上一条译文",
            "🔊 直前の訳をもう一度聞く",
            "🔊 마지막 번역 다시 듣기"
        ),
        "sp_clear" to arrayOf("ล้างหน้าจอ", "Clear screen", "清空屏幕", "画面をクリア", "화면 지우기"),
        "sp_listening" to arrayOf(
            "กำลังฟัง... พูดได้เลย",
            "Listening... speak now",
            "正在听… 请说话",
            "聞いています… 話してください",
            "듣는 중… 말씀하세요"
        ),
        "sp_translating" to arrayOf("กำลังแปล...", "Translating...", "正在翻译…", "翻訳中…", "번역 중…"),
        "sp_idle" to arrayOf(
            "แตะปุ่มไมค์แล้วพูด",
            "Tap a mic button and speak",
            "点击麦克风按钮后说话",
            "マイクボタンをタップして話してください",
            "마이크 버튼을 누르고 말하세요"
        ),
        "sp_no_speech" to arrayOf(
            "ไม่ได้ยินเสียงพูด ลองอีกครั้ง",
            "Didn't hear anything. Try again",
            "没有听到声音，请重试",
            "音声が聞こえませんでした。もう一度お試しください",
            "음성이 들리지 않았어요. 다시 시도하세요"
        ),
        "sp_network" to arrayOf(
            "การรู้จำเสียงต้องใช้อินเทอร์เน็ต ตรวจสอบการเชื่อมต่อ",
            "Speech recognition needs internet. Check your connection",
            "语音识别需要联网，请检查网络",
            "音声認識にはネット接続が必要です。接続を確認してください",
            "음성 인식에는 인터넷이 필요합니다. 연결을 확인하세요"
        ),
        "sp_error" to arrayOf(
            "รู้จำเสียงไม่สำเร็จ (รหัส %d)",
            "Speech recognition failed (code %d)",
            "语音识别失败（代码 %d）",
            "音声認識に失敗しました（コード %d）",
            "음성 인식 실패 (코드 %d)"
        ),
        "sp_unavailable" to arrayOf(
            "เครื่องนี้ไม่มีบริการรู้จำเสียง (ต้องมีแอป Google)",
            "No speech recognition service on this device (the Google app is required)",
            "此设备没有语音识别服务（需要 Google 应用）",
            "この端末には音声認識サービスがありません（Google アプリが必要です）",
            "이 기기에는 음성 인식 서비스가 없습니다 (Google 앱 필요)"
        ),
        "sp_perm_denied" to arrayOf(
            "ต้องอนุญาตการใช้ไมโครโฟนก่อน",
            "Microphone permission is required",
            "需要麦克风权限",
            "マイクの許可が必要です",
            "마이크 권한이 필요합니다"
        ),
        "sp_model_fail" to arrayOf(
            "โหลดโมเดลแปลไม่สำเร็จ (%s) ครั้งแรกต้องใช้เน็ต",
            "Could not load the translation model (%s). Internet needed the first time",
            "无法加载翻译模型（%s），首次需联网",
            "翻訳モデルを読み込めません（%s）。初回はネット接続が必要です",
            "번역 모델을 불러올 수 없습니다 (%s). 처음에는 인터넷이 필요합니다"
        ),
        "sp_trans_fail" to arrayOf("แปลไม่สำเร็จ: %s", "Translation failed: %s", "翻译失败：%s", "翻訳に失敗しました：%s", "번역 실패: %s"),
        "sp_same" to arrayOf(
            "เลือกสองภาษาที่ต่างกัน",
            "Pick two different languages",
            "请选择两种不同的语言",
            "異なる2つの言語を選んでください",
            "서로 다른 두 언어를 선택하세요"
        )
    )

    fun t(c: Context, key: String): String {
        val a = m[key] ?: return S2.t(c, key)
        return a[S.lang(c)]
    }

    fun f(c: Context, key: String, vararg args: Any): String =
        String.format(Locale.US, t(c, key), *args)
}
