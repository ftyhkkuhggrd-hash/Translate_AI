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
            "วาง API key (Gemini ขึ้นต้น AIza... / Claude ขึ้นต้น sk-ant-...)",
            "Paste API key (Gemini starts with AIza... / Claude with sk-ant-...)",
            "粘贴 API key（Gemini 以 AIza 开头 / Claude 以 sk-ant- 开头）",
            "API キーを貼り付け（Gemini は AIza…、Claude は sk-ant-…）",
            "API 키 붙여넣기 (Gemini는 AIza…, Claude는 sk-ant-…)"
        ),
        "ai_model_auto" to arrayOf(
            "โมเดล AI: แอปเลือกรุ่นที่เหมาะให้อัตโนมัติ",
            "AI model: chosen automatically by the app",
            "AI 模型：由应用自动选择",
            "AIモデル：アプリが自動で選択します",
            "AI 모델: 앱이 자동으로 선택"
        ),
        "ai_note" to arrayOf(
            "เมื่อเปิด ภาพบริเวณที่แปลจะถูกส่งไปยังผู้ให้บริการ AI ที่ตรงกับ key ผ่านอินเทอร์เน็ต (Google สำหรับ Gemini, Anthropic สำหรับ Claude) ค่าใช้จ่ายและโควตาเป็นไปตามบัญชีของคุณ Gemini มีรุ่นฟรีที่จำกัดจำนวนครั้ง และเงื่อนไขของ Google อาจให้นำข้อมูลรุ่นฟรีไปปรับปรุงบริการ (ตรวจเงื่อนไขล่าสุดเอง) โหมดอัตโนมัติเรียกบ่อยกว่า key เก็บไว้ในเครื่องนี้เท่านั้น ถ้าไม่ใส่ key หรือปิดสวิตช์ แอปจะใช้ตัวอ่านในเครื่องเหมือนเดิม",
            "When on, the captured area is sent over the internet to the AI provider matching your key (Google for Gemini, Anthropic for Claude). Cost and quota follow your own account. Gemini has a limited free tier, and Google's terms may allow free-tier data to be used to improve their services (check the latest terms yourself). Auto mode calls more often. The key is stored only on this device. Without a key, or with the switch off, the app uses the on-device reader as before.",
            "开启后，截取的区域会通过互联网发送给与密钥对应的 AI 服务商（Gemini 为 Google，Claude 为 Anthropic）。费用和额度取决于您自己的账号。Gemini 有次数受限的免费版，Google 的条款可能允许将免费版数据用于改进服务（请自行查看最新条款）。自动模式调用更频繁。密钥只保存在本机。未填写密钥或关闭开关时，应用仍使用本机识别。",
            "オンにすると、キャプチャした範囲がキーに対応するAIプロバイダー（Gemini は Google、Claude は Anthropic）へインターネット経由で送信されます。料金と上限はご自身のアカウントに従います。Gemini には回数制限つきの無料枠があり、Google の規約により無料枠のデータがサービス改善に使われる場合があります（最新の規約をご確認ください）。自動モードは呼び出しが多くなります。キーはこの端末にのみ保存されます。キー未設定またはオフの場合は、これまでどおり端末内の読み取りを使います。",
            "켜면 캡처한 영역이 키에 맞는 AI 제공업체(Gemini는 Google, Claude는 Anthropic)로 인터넷을 통해 전송됩니다. 비용과 한도는 본인 계정에 따릅니다. Gemini는 횟수 제한이 있는 무료 등급이 있으며, Google 약관에 따라 무료 등급 데이터가 서비스 개선에 사용될 수 있습니다(최신 약관을 직접 확인하세요). 자동 모드는 호출이 더 잦습니다. 키는 이 기기에만 저장됩니다. 키가 없거나 스위치를 끄면 기존처럼 기기 내 인식을 사용합니다."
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
            "🔑 สร้าง key Claude",
            "🔑 Get Claude key",
            "🔑 获取 Claude 密钥",
            "🔑 Claude キーを作成",
            "🔑 Claude 키 만들기"
        ),
        "key_open_gemini" to arrayOf(
            "🔑 สร้าง key Gemini (มีรุ่นฟรี)",
            "🔑 Get Gemini key (free tier)",
            "🔑 获取 Gemini 密钥（有免费额度）",
            "🔑 Gemini キーを作成（無料枠あり）",
            "🔑 Gemini 키 만들기 (무료 사용량 있음)"
        ),
        "key_help" to arrayOf(
            "ใช้ได้ทั้ง Gemini (Google) และ Claude (Anthropic) แอปดูตัวอักษรหน้า key แล้วเลือกผู้ให้บริการและโมเดลให้เอง\n• Gemini: กด \"สร้าง key Gemini\" ล็อกอินบัญชี Google แล้วกด Create API key (มีรุ่นฟรี แต่จำกัดจำนวนครั้ง)\n• Claude: กด \"สร้าง key Claude\" ต้องเติมเครดิตใน Billing ก่อน\nคัดลอก key ทั้งเส้น กลับมากด \"วาง key\" แล้วกด \"ทดสอบ key\" ถ้า key ผิดชนิดหรือไม่ครบ จะขึ้นข้อความว่า invalid",
            "Works with both Gemini (Google) and Claude (Anthropic). The app reads the start of your key and picks the provider and model automatically.\n• Gemini: tap \"Get Gemini key\", sign in with Google and press Create API key (free tier available, limited usage)\n• Claude: tap \"Get Claude key\"; add credit under Billing first\nCopy the whole key, come back, tap \"Paste key\", then \"Test key\". A wrong or incomplete key shows an invalid message.",
            "支持 Gemini（Google）和 Claude（Anthropic）。应用根据密钥开头自动选择服务商和模型。\n• Gemini：点“获取 Gemini 密钥”，用 Google 账号登录后点 Create API key（有免费额度，次数有限）\n• Claude：点“获取 Claude 密钥”，需先在 Billing 充值\n复制完整密钥，返回后点“粘贴密钥”，再点“测试密钥”。密钥错误或不完整会提示 invalid。",
            "Gemini（Google）と Claude（Anthropic）の両方に対応。キーの先頭を見て、プロバイダーとモデルを自動で選びます。\n• Gemini：「Gemini キーを作成」から Google でログインし Create API key（無料枠あり、回数制限あり）\n• Claude：「Claude キーを作成」。先に Billing でクレジットを追加\nキー全体をコピーして戻り、「キーを貼り付け」→「キーをテスト」。間違いや不完全なキーは invalid と表示されます。",
            "Gemini(Google)와 Claude(Anthropic) 모두 지원합니다. 키의 앞부분을 보고 제공업체와 모델을 자동으로 선택합니다.\n• Gemini: 'Gemini 키 만들기'에서 Google 로그인 후 Create API key (무료 등급 있음, 횟수 제한)\n• Claude: 'Claude 키 만들기', 먼저 Billing에서 크레딧 충전\n키 전체를 복사해 돌아와 '키 붙여넣기' → '키 테스트'. 틀리거나 불완전한 키는 invalid로 표시됩니다."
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
        "key_provider" to arrayOf(
            "ผู้ให้บริการ: %s (ตรวจจากหน้า key อัตโนมัติ)",
            "Provider: %s (detected from the key)",
            "服务商：%s（根据密钥自动识别）",
            "プロバイダー：%s（キーから自動判定）",
            "제공업체: %s (키로 자동 감지)"
        ),
        "key_warn_unknown" to arrayOf(
            "⚠ ไม่รู้จักรูปแบบ key: Gemini ขึ้นต้น AIza, Claude ขึ้นต้น sk-ant-",
            "⚠ Unknown key format: Gemini starts with AIza, Claude with sk-ant-",
            "⚠ 无法识别的密钥格式：Gemini 以 AIza 开头，Claude 以 sk-ant- 开头",
            "⚠ キーの形式が不明です：Gemini は AIza、Claude は sk-ant- で始まります",
            "⚠ 알 수 없는 키 형식: Gemini는 AIza, Claude는 sk-ant- 로 시작"
        ),
        "key_testing" to arrayOf(
            "กำลังทดสอบ key...",
            "Testing key...",
            "正在测试密钥…",
            "キーをテスト中…",
            "키 테스트 중…"
        ),
        "key_test_ok2" to arrayOf(
            "✅ key ใช้ได้\nผู้ให้บริการ: %s\nโมเดลที่เลือกให้: %s",
            "✅ Key works\nProvider: %s\nModel chosen: %s",
            "✅ 密钥可用\n服务商：%s\n已选模型：%s",
            "✅ キーは有効です\nプロバイダー：%s\n選択されたモデル：%s",
            "✅ 키 정상\n제공업체: %s\n선택된 모델: %s"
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
