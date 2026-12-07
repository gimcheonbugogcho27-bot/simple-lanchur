package kr.school.launcher

import android.content.Context

// 저장 공간: 홈 화면 배치, 독, 배경 색을 휴대폰에 기억해 둡니다.
object Prefs {
    private const val NAME = "launcher"

    private fun sp(context: Context) = context.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    fun list(context: Context, key: String): MutableList<String> =
        (sp(context).getString(key, "") ?: "")
            .split(",")
            .filter { it.isNotBlank() }
            .toMutableList()

    fun save(context: Context, key: String, items: List<String>) {
        sp(context).edit().putString(key, items.joinToString(",")).apply()
    }

    fun isFirstRun(context: Context): Boolean = !sp(context).getBoolean("initialized", false)

    fun markInitialized(context: Context) {
        sp(context).edit().putBoolean("initialized", true).apply()
    }

    fun wallpaper(context: Context): Int = sp(context).getInt("wallpaper", 0)

    fun setWallpaper(context: Context, index: Int) {
        sp(context).edit().putInt("wallpaper", index).apply()
    }
}
