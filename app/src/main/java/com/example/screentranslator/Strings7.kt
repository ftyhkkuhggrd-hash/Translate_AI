package com.example.screentranslator

import android.content.Context
import java.util.Locale

// ข้อความของโหมด AI (ถ้าไม่เจอคีย์ จะไปหาในไฟล์ Strings6/5/4/3/2/Strings.kt ต่อ)
object S7 {
    private val m: Map<String, Array<String>> = mapOf(
        "ai_title" to arrayOf(
            "AI อ่านและแปล (ออนไลน์) แม่นกับฟอนต์เกม",
            "AI read & translate (online), accurate with game fonts",
            "AI 识别并翻译（在线），对游戏字体更准确",
            "AIで読み取り・翻訳（オンライン）ゲームフォントに強い",
            "AI 읽기·번역 (온라인), 게임 글꼴에 정확"
        ),
        "ai_enable" to arrayOf(
            "เปิดใช้ AI แทนตัวอ่านในเครื่อง",
            "Use AI instead of the on-device reader",
            "使用 AI 代替本机识别",
            "端末内の読み取りの代わりにAIを使う",
            "기기 내 인식 대신 AI 사용"
        ),
        "ai_key_hint" to arrayOf(
            "วาง Anthropic API key ที่นี่ (sk-ant-...)",
            "Paste your Anthropic API key here (sk-ant-...)",
            "在此粘贴 Anthropic API key（sk-ant-...）",
            "Anthropic の API キーを貼り付け（sk-ant-...）",
            "여기에 Anthropic API 키 붙여넣기 (sk-ant-...)"
        ),
        "ai_model_label" to arrayOf("โมเดล AI", "AI model", "AI 模型", "AIモデル", "AI 모델"),
        "ai_model_fast" to arrayOf(
            "เร็วและประหยัด (Haiku)",
            "Fast & cheap (Haiku)",
            "快速省钱（Haiku）",
            "高速・低コスト（Haiku）",
            "빠르고 저렴 (Haiku)"
        ),
        "ai_model_accurate" to arrayOf(
            "แม่นกว่า (Sonnet)",
            "More accurate (Sonnet)",
            "更准确（Sonnet）",
            "より高精度（Sonnet）",
            "더 정확 (Sonnet)"
        ),
        "ai_note" to arrayOf(
            "เมื่อเปิด ภาพบริเวณที่แปลจะถูกส่งไปยัง Anthropic ผ่านอินเทอร์เน็ต และมีค่าใช้จ่ายตามการใช้งาน API key ของคุณ (โหมดอัตโนมัติเรียกบ่อยกว่า จึงเสียมากกว่า) key เก็บไว้ในเครื่องนี้เท่านั้น ถ้าไม่ใส่ key หรือปิดสวิตช์ แอปจะใช้ตัวอ่านในเครื่องเหมือนเดิม",
            "When on, the captured area is sent to Anthropic over the internet and billed to your API key (auto mode calls more often, so it costs more). The key is stored only on this device. Without a key, or with the switch off, the app uses the on-device reader as before.",
            "开启后，截取的区域会通过互联网发送给 Anthropic，并按您的 API key 用量计费（自动模式调用更频繁，费用更高）。密钥只保存在本机。未填写密钥或关闭开关时，应用仍使用本机识别。",
            "オンにすると、キャプチャした範囲がインターネット経由で Anthropic に送信され、お使いの API キーの利用料金がかかります（自動モードは呼び出しが多いため高くなります）。キーはこの端末にのみ保存されます。キー未設定またはオフの場合は、これまでどおり端末内の読み取りを使います。",
            "켜면 캡처한 영역이 인터넷을 통해 Anthropic으로 전송되며 사용자의 API 키 사용량에 따라 요금이 청구됩니다 (자동 모드는 호출이 더 잦아 비용이 더 듭니다). 키는 이 기기에만 저장됩니다. 키가 없거나 스위치를 끄면 기존처럼 기기 내 인식을 사용합니다."
        ),
        "ai_no_key" to arrayOf(
            "ใส่ API key ในหน้าแรกก่อน หรือปิดโหมด AI",
            "Enter an API key on the main screen first, or turn off AI mode",
            "请先在主页面输入 API key，或关闭 AI 模式",
            "先にメイン画面で API キーを入力するか、AIモードをオフにしてください",
            "먼저 메인 화면에서 API 키를 입력하거나 AI 모드를 끄세요"
        ),
        "ai_error" to arrayOf("AI ผิดพลาด: %s", "AI error: %s", "AI 出错：%s", "AIエラー：%s", "AI 오류: %s"),
        "ai_none" to arrayOf(
            "AI ไม่พบข้อความที่อ่านได้",
            "AI found no readable text",
            "AI 未找到可识别的文字",
            "AIは読み取れる文字を見つけられませんでした",
            "AI가 읽을 수 있는 글자를 찾지 못했습니다"
        )
    )

    fun t(c: Context, key: String): String {
        val a = m[key] ?: return S6.t(c, key)
        return a[S.lang(c)]
    }

    fun f(c: Context, key: String, vararg args: Any): String =
        String.format(Locale.US, t(c, key), *args)
}
