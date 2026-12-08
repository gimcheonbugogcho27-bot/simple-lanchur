package kr.school.launcher

import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.PopupMenu
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

class MainActivity : AppCompatActivity() {

    private lateinit var root: FrameLayout
    private lateinit var clockText: TextView
    private lateinit var dateText: TextView
    private lateinit var homeGrid: RecyclerView
    private lateinit var dockGrid: RecyclerView
    private lateinit var drawer: View
    private lateinit var drawerGrid: RecyclerView
    private lateinit var search: EditText

    private var allApps: List<AppItem> = emptyList()
    private val homeIds = mutableListOf<String>()   // 홈 화면에 있는 앱의 패키지 이름
    private val dockIds = mutableListOf<String>()   // 아래 독에 있는 앱 (최대 5개)

    private val homeAdapter = AppAdapter(::launch, ::showAppMenu)
    private val dockAdapter = AppAdapter(::launch, ::showAppMenu, showLabel = false)
    private val drawerAdapter = AppAdapter(::launch, ::showAppMenu)

    private val handler = Handler(Looper.getMainLooper())
    private val clockTick = object : Runnable {
        override fun run() {
            updateClock()
            handler.postDelayed(this, 15_000)
        }
    }

    // 위로 밀기 / 아래로 밀기를 알아내는 도구
    // by lazy: 화면이 준비된 뒤에 만들어야 해서 나중에 만듭니다.
    private val swipe by lazy { GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
        override fun onFling(e1: MotionEvent?, e2: MotionEvent, vx: Float, vy: Float): Boolean {
            val dy = e2.y - (e1?.y ?: e2.y)
            if (drawer.visibility != View.VISIBLE && dy < -150 && abs(vy) > 400) {
                openDrawer()
                return true
            }
            if (drawer.visibility == View.VISIBLE && dy > 150 && abs(vy) > 400) {
                closeDrawer()
                return true
            }
            return false
        }
    }) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        root = findViewById(R.id.root)
        clockText = findViewById(R.id.clockText)
        dateText = findViewById(R.id.dateText)
        homeGrid = findViewById(R.id.homeGrid)
        dockGrid = findViewById(R.id.dockGrid)
        drawer = findViewById(R.id.drawer)
        drawerGrid = findViewById(R.id.drawerGrid)
        search = findViewById(R.id.search)

        homeGrid.layoutManager = GridLayoutManager(this, 5)
        homeGrid.adapter = homeAdapter
        dockGrid.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        dockGrid.adapter = dockAdapter
        drawerGrid.layoutManager = GridLayoutManager(this, 5)
        drawerGrid.adapter = drawerAdapter

        search.doAfterTextChanged { filterDrawer(it?.toString() ?: "") }
        findViewById<View>(R.id.drawerScrim).setOnClickListener { closeDrawer() }
        findViewById<View>(R.id.btnStart).setOnClickListener {
            if (drawer.visibility == View.VISIBLE) closeDrawer() else openDrawer()
        }
        findViewById<View>(R.id.btnSettings).setOnClickListener { openHomeSettings() }
        root.setOnLongClickListener { showWallpaperMenu(); true }

        // 뒤로 가기: 모든 앱 화면이 열려 있으면 닫고, 홈 화면에서는 아무것도 하지 않아요.
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (drawer.visibility == View.VISIBLE) closeDrawer()
            }
        })
    }

    override fun onResume() {
        super.onResume()
        allApps = AppLoader.load(this)
        loadLists()
        refreshAll()
        handler.post(clockTick)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(clockTick)
    }

    // 홈 버튼을 누르면 이 함수가 불려요. 열려 있던 모든 앱 화면을 닫습니다.
    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        closeDrawer()
    }

    // 화면 어디서든 손가락 움직임을 먼저 살펴봅니다.
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        swipe.onTouchEvent(ev)
        return super.dispatchTouchEvent(ev)
    }

    private fun loadLists() {
        val installed = allApps.map { it.pkg }.toSet()
        homeIds.clear()
        dockIds.clear()
        homeIds.addAll(Prefs.list(this, "home").filter { it in installed })
        dockIds.addAll(Prefs.list(this, "dock").filter { it in installed })
        if (Prefs.isFirstRun(this)) {
            // 처음 실행하면 앱을 자동으로 배치해요.
            homeIds.addAll(allApps.take(16).map { it.pkg })
            dockIds.addAll(allApps.take(4).map { it.pkg })
            saveLists()
            Prefs.markInitialized(this)
        }
    }

    private fun saveLists() {
        Prefs.save(this, "home", homeIds)
        Prefs.save(this, "dock", dockIds)
    }

    private fun refreshAll() {
        val byPkg = allApps.associateBy { it.pkg }
        homeAdapter.submit(homeIds.mapNotNull { byPkg[it] })
        dockAdapter.submit(dockIds.mapNotNull { byPkg[it] })
        filterDrawer(search.text.toString())
        root.findViewById<android.widget.ImageView>(R.id.wallpaperView)
            .setImageResource(WALLPAPERS[Prefs.wallpaper(this) % WALLPAPERS.size])
    }

    private fun filterDrawer(query: String) {
        drawerAdapter.submit(allApps.filter { it.label.contains(query, ignoreCase = true) })
    }

    private fun launch(item: AppItem) {
        val intent = packageManager.getLaunchIntentForPackage(item.pkg)
        if (intent == null) {
            Toast.makeText(this, "이 앱은 열 수 없어요", Toast.LENGTH_SHORT).show()
            return
        }
        closeDrawer()
        startActivity(intent)
    }

    // 앱을 길게 누르면 나오는 메뉴
    private fun showAppMenu(item: AppItem, anchor: View) {
        val inHome = item.pkg in homeIds
        val inDock = item.pkg in dockIds
        val popup = PopupMenu(this, anchor)
        popup.menu.add(0, 1, 0, if (inHome) "홈 화면에서 빼기" else "홈 화면에 추가")
        popup.menu.add(0, 2, 1, if (inDock) "아래 독에서 빼기" else "아래 독에 추가 (최대 5개)")
        popup.menu.add(0, 3, 2, "앱 정보")
        popup.menu.add(0, 4, 3, "앱 삭제")
        popup.setOnMenuItemClickListener { menuItem ->
            when (menuItem.itemId) {
                1 -> {
                    if (inHome) homeIds.remove(item.pkg) else homeIds.add(item.pkg)
                    saveLists()
                    refreshAll()
                }
                2 -> {
                    if (inDock) {
                        dockIds.remove(item.pkg)
                    } else if (dockIds.size < 5) {
                        dockIds.add(item.pkg)
                    } else {
                        Toast.makeText(this, "독에는 최대 5개까지 넣을 수 있어요", Toast.LENGTH_SHORT).show()
                    }
                    saveLists()
                    refreshAll()
                }
                3 -> startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${item.pkg}"))
                )
                4 -> startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:${item.pkg}")))
            }
            true
        }
        popup.show()
    }

    // 빈 바탕화면을 길게 누르면 배경 고르기
    private fun showWallpaperMenu() {
        AlertDialog.Builder(this)
            .setTitle("배경 고르기")
            .setItems(arrayOf("배경 1", "배경 2")) { _, which ->
                Prefs.setWallpaper(this, which)
                refreshAll()
            }
            .show()
    }

    private fun openDrawer() {
        drawer.visibility = View.VISIBLE
        drawer.alpha = 0f
        drawer.animate().alpha(1f).setDuration(150).start()
    }

    private fun closeDrawer() {
        if (drawer.visibility != View.VISIBLE) return
        search.setText("")
        drawer.visibility = View.GONE
    }

    // 휴대폰의 "기본 홈 앱" 설정 화면을 엽니다.
    private fun openHomeSettings() {
        try {
            startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
        } catch (e: Exception) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }

    private fun updateClock() {
        val now = Date()
        clockText.text = SimpleDateFormat("HH:mm", Locale.KOREA).format(now)
        dateText.text = SimpleDateFormat("M월 d일 (E)", Locale.KOREA).format(now)
    }

    companion object {
        // 기본 배경은 사용자가 준 두 이미지입니다. 첫 번째 그림이 기본으로 보입니다.
        private val WALLPAPERS = intArrayOf(R.drawable.wp_1, R.drawable.wp_2)
    }
}
