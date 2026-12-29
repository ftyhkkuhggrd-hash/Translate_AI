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
        ),
        "key_paste" to arrayOf("📋 วาง key", "📋 Paste key", "📋 粘贴密钥", "📋 キーを貼り付け", "📋 키 붙여넣기"),
        "key_show" to arrayOf("👁 ดู/ซ่อน", "👁 Show/hide", "👁 显示/隐藏", "👁 表示/非表示", "👁 보기/숨기기"),
        "key_test" to arrayOf("✅ ทดสอบ key", "✅ Test key", "✅ 测试密钥", "✅ キーをテスト", "✅ 키 테스트"),
        "key_open" to arrayOf(
            "🔑 เปิดหน้าสร้าง key",
            "🔑 Open key page",
            "🔑 打开密钥页面",
            "🔑 キー作成ページを開く",
            "🔑 키 생성 페이지 열기"
        ),
        "key_help" to arrayOf(
            "วิธีได้ key: กด \"เปิดหน้าสร้าง key\" (console.anthropic.com) แล้วเลือก Create Key คัดลอกทั้งเส้น (ขึ้นต้นด้วย sk-ant-) กลับมากด \"วาง key\" และต้องเติมเครดิตในเมนู Billing ด้วย key ของ OpenAI/Gemini หรือบัญชีแชต Claude ใช้ไม่ได้ ข้อความ \"HTTP 401 invalid x-api-key\" แปลว่า key ผิดหรือไม่ครบ",
            "How to get a key: tap \"Open key page\" (console.anthropic.com), choose Create Key, copy the whole key (starts with sk-ant-), come back and tap \"Paste key\". Also add credit under Billing. Keys from OpenAI/Gemini or a Claude chat account won't work. \"HTTP 401 invalid x-api-key\" means the key is wrong or incomplete.",
            "获取密钥：点击“打开密钥页面”（console.anthropic.com），选择 Create Key，复制完整密钥（以 sk-ant- 开头），返回后点击“粘贴密钥”。还需要在 Billing 中充值。OpenAI/Gemini 的密钥或 Claude 聊天账号都不能用。提示“HTTP 401 invalid x-api-key”表示密钥错误或不完整。",
            "キーの入手方法：「キー作成ページを開く」（console.anthropic.com）で Create Key を選び、キー全体（sk-ant- で始まる）をコピーして戻り、「キーを貼り付け」をタップします。Billing でクレジットの追加も必要です。OpenAI/Gemini のキーや Claude チャットのアカウントは使えません。「HTTP 401 invalid x-api-key」はキーが間違っているか不完全という意味です。",
            "키 받는 방법: '키 생성 페이지 열기'(console.anthropic.com)에서 Create Key를 선택하고 키 전체(sk-ant- 로 시작)를 복사한 뒤 돌아와 '키 붙여넣기'를 누르세요. Billing에서 크레딧 충전도 필요합니다. OpenAI/Gemini 키나 Claude 채팅 계정은 사용할 수 없습니다. 'HTTP 401 invalid x-api-key'는 키가 틀렸거나 불완전하다는 뜻입니다."
        ),
        "key_status_none" to arrayOf(
            "ยังไม่ได้ใส่ key",
            "No key entered yet",
            "尚未输入密钥",
            "キー未入力",
            "키가 입력되지 않음"
        ),
        "key_status" to arrayOf(
            "key ที่บันทึก: %s…%s (%d ตัวอักษร)",
            "Saved key: %s…%s (%d characters)",
            "已保存密钥：%s…%s（%d 个字符）",
            "保存済みキー：%s…%s（%d文字）",
            "저장된 키: %s…%s (%d자)"
        ),
        "key_warn_prefix" to arrayOf(
            "⚠ key ของ Anthropic ต้องขึ้นต้นด้วย sk-ant-",
            "⚠ An Anthropic key must start with sk-ant-",
            "⚠ Anthropic 密钥必须以 sk-ant- 开头",
            "⚠ Anthropic のキーは sk-ant- で始まります",
            "⚠ Anthropic 키는 sk-ant- 로 시작해야 합니다"
        ),
        "key_testing" to arrayOf(
            "กำลังทดสอบ key...",
            "Testing key...",
            "正在测试密钥…",
            "キーをテスト中…",
            "키 테스트 중…"
        ),
        "key_test_ok" to arrayOf(
            "✅ key ใช้ได้ (โมเดลตอบกลับแล้ว)",
            "✅ Key works (the model replied)",
            "✅ 密钥可用（模型已响应）",
            "✅ キーは有効です（モデルが応答しました）",
            "✅ 키 정상 (모델 응답 확인)"
        ),
        "key_test_fail" to arrayOf(
            "❌ ใช้ไม่ได้: %s",
            "❌ Not working: %s",
            "❌ 不可用：%s",
            "❌ 使用できません：%s",
            "❌ 사용 불가: %s"
        )
    )

    fun t(c: Context, key: String): String {
        val a = m[key] ?: return S6.t(c, key)
        return a[S.lang(c)]
    }

    fun f(c: Context, key: String, vararg args: Any): String =
        String.format(Locale.US, t(c, key), *args)
}
