package com.example.screentranslator

import android.content.Context
import java.util.Locale

object S {
    val LANG_NAMES = listOf("ไทย", "English", "中文", "日本語", "한국어")

    // ลำดับภาษา: 0 ไทย, 1 อังกฤษ, 2 จีน, 3 ญี่ปุ่น, 4 เกาหลี
    private val m: Map<String, Array<String>> = mapOf(
        "app_title" to arrayOf("แปลหน้าจอ", "Screen Translator", "屏幕翻译", "画面翻訳", "화면 번역"),
        "ui_lang" to arrayOf("ภาษาของแอป", "App language", "应用语言", "アプリの言語", "앱 언어"),
        "target" to arrayOf("แปลเป็นภาษา", "Translate into", "翻译成", "翻訳先の言語", "번역할 언어"),
        "source" to arrayOf(
            "ภาษาของข้อความบนหน้าจอ (ที่ให้แอปอ่าน)",
            "Language of on-screen text (to read)",
            "屏幕上文字的语言（供识别）",
            "画面上の文字の言語（読み取り用）",
            "화면 속 글자 언어 (읽기용)"
        ),
        "theme" to arrayOf("ธีมสีกล่องคำแปล", "Translation box color theme", "译文框颜色主题", "翻訳ボックスの配色", "번역 상자 색상 테마"),
        "textmax" to arrayOf("ขนาดตัวอักษรสูงสุด", "Max text size", "最大字号", "最大文字サイズ", "최대 글자 크기"),
        "opacity" to arrayOf("ความทึบของกล่องคำแปล", "Box opacity", "译文框不透明度", "ボックスの不透明度", "상자 불투명도"),
        "seconds" to arrayOf("เวลาที่คำแปลค้างบนจอ", "Time translation stays on screen", "译文停留时间", "翻訳の表示時間", "번역 표시 시간"),
        "unit_sec" to arrayOf("วินาที", "sec", "秒", "秒", "초"),
        "preview" to arrayOf("ตัวอย่าง", "Preview", "预览", "プレビュー", "미리보기"),
        "preview_text" to arrayOf(
            "ตัวอย่างคำแปล: สวัสดี (Hello)",
            "Sample translation: Hello (สวัสดี)",
            "译文示例：你好 (Hello)",
            "翻訳サンプル：こんにちは (Hello)",
            "번역 예시: 안녕하세요 (Hello)"
        ),
        "btn_start" to arrayOf("เริ่มใช้งาน", "Start", "开始使用", "開始", "시작"),
        "btn_stop" to arrayOf("หยุด", "Stop", "停止", "停止", "중지"),
        "btn_models" to arrayOf(
            "โหลดโมเดลภาษาล่วงหน้า (ใช้ออฟไลน์)",
            "Pre-download language models (offline)",
            "预先下载语言模型（离线使用）",
            "言語モデルを事前ダウンロード（オフライン用）",
            "언어 모델 미리 받기 (오프라인)"
        ),
        "btn_history" to arrayOf("ประวัติการแปล / แก้คำแปล", "Translation history / edit", "翻译记录 / 修改译文", "翻訳履歴 / 訂正", "번역 기록 / 수정"),
        "note" to arrayOf(
            "ครั้งแรกแอปจะดาวน์โหลดโมเดลภาษา (ต้องมีเน็ต) หลังจากนั้นแปลแบบออฟไลน์ได้ ค่าที่ตั้งและประวัติการแปลถูกจำไว้ในเครื่อง แตะปุ่มลอย 🌐 เพื่อแปลทั้งจอ กดค้างเพื่อเลือกกรอบ",
            "The first time, the app downloads language models (internet needed); after that it translates offline. Settings and history are saved on your device. Tap the floating 🌐 button to translate the whole screen, long-press to select a region.",
            "首次使用需联网下载语言模型，之后可离线翻译。设置和记录保存在本机。点击悬浮按钮 🌐 翻译整个屏幕，长按可框选区域。",
            "初回は言語モデルのダウンロード（ネット接続が必要）が行われ、その後はオフラインで翻訳できます。設定と履歴は端末内に保存されます。フローティングボタン 🌐 をタップで画面全体を翻訳、長押しで範囲を選択できます。",
            "처음에는 언어 모델을 다운로드하며(인터넷 필요) 이후에는 오프라인으로 번역됩니다. 설정과 기록은 기기에 저장됩니다. 떠 있는 🌐 버튼을 누르면 화면 전체를, 길게 누르면 영역을 선택해 번역합니다."
        ),
        "started" to arrayOf(
            "เริ่มแล้ว ไปเปิดแอปที่ต้องการแล้วแตะปุ่ม 🌐",
            "Started. Open the app you want and tap the 🌐 button",
            "已启动，请打开需要翻译的应用并点击 🌐 按钮",
            "開始しました。翻訳したいアプリを開いて 🌐 ボタンをタップしてください",
            "시작되었습니다. 번역할 앱을 열고 🌐 버튼을 누르세요"
        ),
        "need_overlay" to arrayOf(
            "อนุญาตให้แสดงทับแอปอื่นก่อน แล้วกลับมากดเริ่มอีกครั้ง",
            "Allow display over other apps first, then come back and tap Start",
            "请先允许显示在其他应用上层，然后返回再点开始",
            "先に「他のアプリの上に重ねて表示」を許可してから、もう一度開始を押してください",
            "먼저 다른 앱 위에 표시를 허용한 뒤 다시 시작을 누르세요"
        ),
        "err_title" to arrayOf("เกิดข้อผิดพลาด:", "An error occurred:", "发生错误：", "エラーが発生しました：", "오류가 발생했습니다:"),
        "script_all" to arrayOf("ทั้งหมด (All)", "All", "全部", "すべて", "전체"),
        "script_latin" to arrayOf(
            "ละติน (อังกฤษ ฝรั่งเศส สเปน ฯลฯ)",
            "Latin (English, French, Spanish…)",
            "拉丁字母（英、法、西语等）",
            "ラテン文字（英語・仏語・西語など）",
            "라틴 문자 (영어, 프랑스어, 스페인어 등)"
        ),
        "script_zh" to arrayOf("จีน", "Chinese", "中文", "中国語", "중국어"),
        "script_ja" to arrayOf("ญี่ปุ่น", "Japanese", "日语", "日本語", "일본어"),
        "script_ko" to arrayOf("เกาหลี", "Korean", "韩语", "韓国語", "한국어"),
        "theme0" to arrayOf("เข้ม", "Dark", "深色", "ダーク", "어두움"),
        "theme1" to arrayOf("สว่าง", "Light", "浅色", "ライト", "밝음"),
        "theme2" to arrayOf("ม่วง", "Purple", "紫色", "パープル", "보라"),
        "theme3" to arrayOf("เขียว", "Green", "绿色", "グリーン", "초록"),
        "theme4" to arrayOf("เหลือง", "Yellow", "黄色", "イエロー", "노랑"),
        "model_checking" to arrayOf(
            "กำลังเช็กโมเดลที่โหลดไว้แล้ว...",
            "Checking downloaded models...",
            "正在检查已下载的模型…",
            "ダウンロード済みモデルを確認中…",
            "다운로드된 모델 확인 중…"
        ),
        "model_title" to arrayOf(
            "เลือกภาษาที่จะโหลดไว้ใช้ออฟไลน์",
            "Choose languages to download for offline use",
            "选择要下载的离线语言",
            "オフライン用にダウンロードする言語を選択",
            "오프라인용으로 받을 언어를 선택하세요"
        ),
        "model_have" to arrayOf(" ✓ (โหลดแล้ว)", " ✓ (downloaded)", " ✓（已下载）", " ✓（ダウンロード済み）", " ✓ (다운로드됨)"),
        "btn_download" to arrayOf("โหลด", "Download", "下载", "ダウンロード", "다운로드"),
        "btn_cancel" to arrayOf("ยกเลิก", "Cancel", "取消", "キャンセル", "취소"),
        "model_none" to arrayOf("ยังไม่ได้เลือกภาษา", "No language selected", "尚未选择语言", "言語が選択されていません", "선택한 언어가 없습니다"),
        "model_progress" to arrayOf(
            "กำลังโหลดโมเดล %d/%d (ประมาณ 30 MB ต่อภาษา)...",
            "Downloading model %d/%d (about 30 MB each)...",
            "正在下载模型 %d/%d（每种语言约 30 MB）…",
            "モデルをダウンロード中 %d/%d（1言語あたり約30MB）…",
            "모델 다운로드 중 %d/%d (언어당 약 30MB)…"
        ),
        "model_done" to arrayOf(
            "โหลดโมเดลเสร็จแล้ว ใช้แปลออฟไลน์ได้",
            "Models downloaded. You can translate offline.",
            "模型已下载，可离线翻译",
            "モデルのダウンロードが完了しました。オフラインで翻訳できます",
            "모델 다운로드 완료. 오프라인으로 번역할 수 있습니다"
        ),
        "model_fail" to arrayOf(
            "โหลดไม่สำเร็จ (%s) ตรวจสอบอินเทอร์เน็ตแล้วลองใหม่",
            "Download failed (%s). Check your internet and try again",
            "下载失败（%s），请检查网络后重试",
            "ダウンロードに失敗しました（%s）。ネット接続を確認して再試行してください",
            "다운로드 실패 (%s). 인터넷을 확인하고 다시 시도하세요"
        ),
        "hist_title" to arrayOf("ประวัติการแปล", "Translation history", "翻译记录", "翻訳履歴", "번역 기록"),
        "hist_search" to arrayOf("ค้นหา", "Search", "搜索", "検索", "검색"),
        "hist_count" to arrayOf(
            "ทั้งหมด %d รายการ (แสดง %d) แตะรายการเพื่อแก้คำแปล",
            "%d items in total (showing %d). Tap an item to edit its translation",
            "共 %d 条（显示 %d 条），点击条目可修改译文",
            "全 %d 件（表示 %d 件）。項目をタップして訳を編集",
            "총 %d개 (표시 %d개). 항목을 눌러 번역을 수정하세요"
        ),
        "btn_save" to arrayOf("บันทึก", "Save", "保存", "保存", "저장"),
        "btn_delete_item" to arrayOf("ลบรายการ", "Delete item", "删除此条", "項目を削除", "항목 삭제"),
        "btn_clear_all" to arrayOf("ลบประวัติทั้งหมด", "Clear all history", "清空全部记录", "履歴をすべて削除", "기록 모두 삭제"),
        "clear_title" to arrayOf("ลบประวัติทั้งหมด?", "Clear all history?", "清空全部记录？", "履歴をすべて削除しますか？", "모든 기록을 삭제할까요?"),
        "clear_msg" to arrayOf(
            "คำแปลที่คุณแก้ไว้จะถูกลบด้วย",
            "Translations you edited will be deleted too",
            "您修改过的译文也会被删除",
            "編集した訳も削除されます",
            "수정한 번역도 함께 삭제됩니다"
        ),
        "btn_delete" to arrayOf("ลบ", "Delete", "删除", "削除", "삭제"),
        "notif_title" to arrayOf("แปลหน้าจอกำลังทำงาน", "Screen Translator is running", "屏幕翻译运行中", "画面翻訳を実行中", "화면 번역 실행 중"),
        "notif_text" to arrayOf(
            "แตะปุ่มบนหน้าจอเพื่อแปล กดค้างเพื่อเลือกกรอบ",
            "Tap the on-screen button to translate; long-press to select a region",
            "点击屏幕按钮翻译，长按可框选区域",
            "画面のボタンをタップで翻訳、長押しで範囲選択",
            "화면의 버튼을 누르면 번역, 길게 누르면 영역 선택"
        ),
        "battery_low" to arrayOf(
            "แบตเตอรี่ต่ำ แอปแปลหน้าจอหยุดทำงานเพื่อประหยัดแบต",
            "Battery low. Screen Translator stopped to save power",
            "电量低，屏幕翻译已停止以省电",
            "バッテリー残量が少ないため、画面翻訳を停止しました",
            "배터리가 부족하여 화면 번역을 중지했습니다"
        ),
        "rotate_fail" to arrayOf(
            "ปรับหน้าจอใหม่ไม่สำเร็จ: %s",
            "Could not adjust to the new screen size: %s",
            "无法适应新的屏幕尺寸：%s",
            "画面サイズの調整に失敗しました：%s",
            "화면 크기 조정 실패: %s"
        ),
        "region_cancel" to arrayOf("ยกเลิกการเลือกกรอบ", "Region selection cancelled", "已取消框选", "範囲選択をキャンセルしました", "영역 선택이 취소되었습니다"),
        "region_hint" to arrayOf(
            "ลากกรอบครอบข้อความที่ต้องการแปล",
            "Drag a box around the text to translate",
            "拖动框选需要翻译的文字",
            "翻訳したい文字をドラッグで囲んでください",
            "번역할 글자를 드래그하여 감싸세요"
        ),
        "region_fail" to arrayOf(
            "เปิดโหมดเลือกกรอบไม่สำเร็จ: %s",
            "Could not start region selection: %s",
            "无法启动框选：%s",
            "範囲選択を開始できません：%s",
            "영역 선택을 시작할 수 없습니다: %s"
        ),
        "grab_fail" to arrayOf(
            "จับภาพหน้าจอไม่สำเร็จ ลองอีกครั้ง",
            "Screen capture failed. Try again",
            "截屏失败，请重试",
            "画面のキャプチャに失敗しました。もう一度お試しください",
            "화면 캡처에 실패했습니다. 다시 시도하세요"
        ),
        "timeout" to arrayOf(
            "แปลนานเกินไป ยกเลิกแล้ว ลองอีกครั้ง (ครั้งแรกต้องมีเน็ตเพื่อโหลดโมเดลภาษา)",
            "Translation took too long and was cancelled. Try again (first use needs internet to download models)",
            "翻译耗时过长已取消，请重试（首次使用需联网下载模型）",
            "翻訳に時間がかかりすぎたため中止しました。再試行してください（初回はモデルのダウンロードにネット接続が必要です）",
            "번역이 너무 오래 걸려 취소되었습니다. 다시 시도하세요 (처음에는 모델 다운로드를 위해 인터넷 필요)"
        ),
        "none_found" to arrayOf(
            "ไม่พบข้อความที่ต้องแปล",
            "No text to translate was found",
            "未找到需要翻译的文字",
            "翻訳する文字が見つかりません",
            "번역할 글자를 찾지 못했습니다"
        ),
        "done_in" to arrayOf(
            "เสร็จใน %.1f วินาที (อ่านภาพ %.1f)",
            "Done in %.1f s (reading %.1f)",
            "用时 %.1f 秒（识别 %.1f）",
            "%.1f 秒で完了（読み取り %.1f）",
            "%.1f초 만에 완료 (인식 %.1f)"
        ),
        "error_msg" to arrayOf("เกิดข้อผิดพลาด: %s", "Error: %s", "出错：%s", "エラー：%s", "오류: %s"),
        "pop_src" to arrayOf("ต้นฉบับ (%s)", "Original (%s)", "原文 (%s)", "原文 (%s)", "원문 (%s)"),
        "pop_tr" to arrayOf("คำแปล (%s)", "Translation (%s)", "译文 (%s)", "翻訳 (%s)", "번역 (%s)"),
        "pop_listen" to arrayOf("🔊 ฟัง", "🔊 Listen", "🔊 朗读", "🔊 聞く", "🔊 듣기"),
        "pop_edit" to arrayOf(
            "✏️ แก้คำแปล (เปิดแอป)",
            "✏️ Edit translation (opens app)",
            "✏️ 修改译文（打开应用）",
            "✏️ 訳を編集（アプリを開く）",
            "✏️ 번역 수정 (앱 열기)"
        ),
        "pop_close" to arrayOf("ปิด", "Close", "关闭", "閉じる", "닫기"),
        "popup_fail" to arrayOf(
            "เปิดกล่องข้อความไม่สำเร็จ: %s",
            "Could not open the popup: %s",
            "无法打开弹窗：%s",
            "ポップアップを開けません：%s",
            "팝업을 열 수 없습니다: %s"
        ),
        "edit_fail" to arrayOf(
            "เปิดหน้าแก้ไขไม่สำเร็จ: %s",
            "Could not open the edit page: %s",
            "无法打开修改页面：%s",
            "編集画面を開けません：%s",
            "수정 화면을 열 수 없습니다: %s"
        ),
        "tts_notready" to arrayOf(
            "เสียงอ่านยังไม่พร้อม ลองอีกครั้ง",
            "Text-to-speech isn't ready. Try again",
            "语音朗读尚未就绪，请重试",
            "音声読み上げの準備ができていません。もう一度お試しください",
            "음성 읽기가 아직 준비되지 않았습니다. 다시 시도하세요"
        ),
        "tts_nolang" to arrayOf(
            "เครื่องไม่มีเสียงอ่านภาษานี้ ติดตั้งได้ในตั้งค่าเสียงพูดของเครื่อง",
            "This device has no voice for this language. Install one in Text-to-speech settings",
            "本设备没有该语言的语音，可在文字转语音设置中安装",
            "この言語の音声がありません。端末の音声読み上げ設定でインストールできます",
            "이 기기에 해당 언어의 음성이 없습니다. 텍스트 음성 변환 설정에서 설치할 수 있습니다"
        )
    )

    fun lang(c: Context): Int {
        val saved = Prefs.getInt(c, "uiLang", -1)
        if (saved in 0..4) return saved
        return when (Locale.getDefault().language) {
            "th" -> 0
            "zh" -> 2
            "ja" -> 3
            "ko" -> 4
            else -> 1
        }
    }

    fun t(c: Context, key: String): String {
        val a = m[key] ?: return key
        return a[lang(c)]
    }

    fun f(c: Context, key: String, vararg args: Any): String =
        String.format(Locale.US, t(c, key), *args)
}
