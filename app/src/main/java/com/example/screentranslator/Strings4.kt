package com.example.screentranslator

import android.content.Context

// ข้อความของหน้าช่วยเหลือเรื่องสิทธิ์ (ถ้าไม่เจอคีย์ จะไปหาใน Strings3.kt, Strings2.kt, Strings.kt ต่อ)
object S4 {
    private val m: Map<String, Array<String>> = mapOf(
        "perm_title" to arrayOf(
            "ต้องเปิดสิทธิ์แสดงทับแอปอื่น",
            "Display-over-other-apps permission needed",
            "需要开启“显示在其他应用上层”权限",
            "「他のアプリの上に重ねて表示」の許可が必要です",
            "'다른 앱 위에 표시' 권한이 필요합니다"
        ),
        "perm_msg" to arrayOf(
            "แอปนี้ต้องแสดงปุ่มลอยทับแอปอื่น\n\n" +
                "ถ้าสวิตช์เป็นสีเทา กดไม่ได้ หรือขึ้นว่า \"การเข้าถึงแอปนี้ถูกปฏิเสธ\" แสดงว่ามือถือจำกัดสิทธิ์ของแอปที่ติดตั้งจากไฟล์ APK (ไม่ได้มาจาก Play Store) ให้ทำตามนี้:\n\n" +
                "1. กด \"เปิดหน้ารายละเอียดแอป\"\n" +
                "2. กดเมนู ⋮ มุมขวาบน แล้วเลือก \"อนุญาตการตั้งค่าที่ถูกจำกัด\" (ถ้าไม่เห็นเมนูนี้ ให้ลองกดเปิดสวิตช์แสดงทับหนึ่งครั้งก่อน แล้วกลับมาดูใหม่)\n" +
                "3. กลับมากด \"เปิดหน้าตั้งค่าแสดงทับ\" แล้วเปิดสวิตช์ของแอปนี้\n\n" +
                "ชื่อเมนูอาจต่างกันตามยี่ห้อมือถือ",
            "This app shows floating buttons over other apps.\n\n" +
                "If the switch is greyed out, can't be turned on, or you see \"Access denied\", your phone is restricting apps installed from an APK file (not from the Play Store). Do this:\n\n" +
                "1. Tap \"Open app info\".\n" +
                "2. Tap the ⋮ menu at the top right and choose \"Allow restricted settings\". (If you don't see it, first try turning on the overlay switch once, then come back and look again.)\n" +
                "3. Come back and tap \"Open overlay settings\", then turn the switch on for this app.\n\n" +
                "Menu names can differ between phone brands.",
            "本应用需要在其他应用上层显示悬浮按钮。\n\n" +
                "如果开关是灰色、无法打开，或提示“访问被拒绝”，说明手机限制了通过 APK 文件（非应用商店）安装的应用。请这样做：\n\n" +
                "1. 点击“打开应用详情”。\n" +
                "2. 点击右上角 ⋮ 菜单，选择“允许受限制的设置”。（如果没有此选项，请先尝试打开一次悬浮窗开关，再回来查看。）\n" +
                "3. 返回后点击“打开悬浮窗设置”，为本应用打开开关。\n\n" +
                "不同品牌手机的菜单名称可能不同。",
            "このアプリは他のアプリの上にフローティングボタンを表示します。\n\n" +
                "スイッチがグレーで操作できない、または「アクセスが拒否されました」と表示される場合、APK ファイル（ストア以外）からインストールしたアプリが端末に制限されています。次の手順で解除できます：\n\n" +
                "1.「アプリ情報を開く」をタップ。\n" +
                "2. 右上の ⋮ メニューから「制限付き設定を許可」を選択。（表示されない場合は、先に「重ねて表示」のスイッチを一度オンにしようとしてから、戻って確認してください。）\n" +
                "3. 戻って「重ねて表示の設定を開く」をタップし、このアプリのスイッチをオンにします。\n\n" +
                "メニュー名は機種によって異なる場合があります。",
            "이 앱은 다른 앱 위에 떠 있는 버튼을 표시합니다.\n\n" +
                "스위치가 회색이라 켤 수 없거나 '액세스가 거부되었습니다'라고 표시되면, APK 파일(스토어 아님)로 설치한 앱을 휴대폰이 제한하고 있는 것입니다. 다음과 같이 하세요:\n\n" +
                "1. '앱 정보 열기'를 누릅니다.\n" +
                "2. 오른쪽 위 ⋮ 메뉴에서 '제한된 설정 허용'을 선택합니다. (보이지 않으면 먼저 오버레이 스위치를 한 번 켜 보고 돌아와서 다시 확인하세요.)\n" +
                "3. 돌아와 '오버레이 설정 열기'를 누르고 이 앱의 스위치를 켭니다.\n\n" +
                "메뉴 이름은 휴대폰 제조사마다 다를 수 있습니다."
        ),
        "btn_open_appinfo" to arrayOf(
            "เปิดหน้ารายละเอียดแอป",
            "Open app info",
            "打开应用详情",
            "アプリ情報を開く",
            "앱 정보 열기"
        ),
        "btn_open_overlay" to arrayOf(
            "เปิดหน้าตั้งค่าแสดงทับ",
            "Open overlay settings",
            "打开悬浮窗设置",
            "重ねて表示の設定を開く",
            "오버레이 설정 열기"
        ),
        "btn_perm_help" to arrayOf(
            "❓ เปิดสิทธิ์ไม่ได้? ดูวิธีแก้",
            "❓ Can't enable the permission? See how",
            "❓ 无法开启权限？查看方法",
            "❓ 許可できない？対処法を見る",
            "❓ 권한을 켤 수 없나요? 해결 방법"
        )
    )

    fun t(c: Context, key: String): String {
        val a = m[key] ?: return S3.t(c, key)
        return a[S.lang(c)]
    }
}
