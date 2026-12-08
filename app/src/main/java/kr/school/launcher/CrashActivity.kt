package kr.school.launcher

import android.os.Bundle
import android.widget.Button
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

// 오류가 났을 때 보여 주는 화면. 이 글을 캡처해서 보내 주세요.
class CrashActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val trace = intent.getStringExtra("trace") ?: "(오류 내용 없음)"
        val text = TextView(this).apply {
            text = "간단 런처 오류 내용입니다. 이 화면을 캡처해서 보내 주세요.\n\n$trace"
            textSize = 11f
            setTextIsSelectable(true)
            setPadding(32, 32, 32, 32)
        }
        val button = Button(this).apply {
            text = "닫기"
            setOnClickListener { finishAffinity() }
        }
        val scroll = ScrollView(this).apply { addView(text) }
        val layout = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            addView(scroll, android.widget.LinearLayout.LayoutParams(-1, 0, 1f))
            addView(button)
        }
        setContentView(layout)
    }
}
