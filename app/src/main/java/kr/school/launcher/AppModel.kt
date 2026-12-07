package kr.school.launcher

import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable

// 앱 한 개의 정보: 이름, 패키지 이름(앱의 고유 주소), 아이콘
data class AppItem(val label: String, val pkg: String, val icon: Drawable)

object AppLoader {
    // 휴대폰에 설치된 앱 중 실행 가능한 앱을 가나다순으로 가져옵니다.
    fun load(context: Context): List<AppItem> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(intent, 0)
            .filter { it.activityInfo.packageName != context.packageName }
            .map { AppItem(it.loadLabel(pm).toString(), it.activityInfo.packageName, it.loadIcon(pm)) }
            .distinctBy { it.pkg }
            .sortedBy { it.label.lowercase() }
    }
}
