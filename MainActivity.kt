package com.collin.musclemap

import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object C {
    val BG = Color.parseColor("#0F1115")
    val NAV = Color.parseColor("#161920")
    val CARD = Color.parseColor("#1A1D24")
    val TEXT = Color.parseColor("#F2F4F8")
    val SUB = Color.parseColor("#9AA3B2")
    val ACCENT = Color.parseColor("#FF4D4D")
    val AMBER = Color.parseColor("#FFB020")
}

class MainActivity : AppCompatActivity() {

    private val MP = ViewGroup.LayoutParams.MATCH_PARENT
    private val WC = ViewGroup.LayoutParams.WRAP_CONTENT

    private lateinit var prefs: SharedPreferences
    private lateinit var content: FrameLayout
    private lateinit var navBar: LinearLayout

    private var tab = 0
    private var detail: Exercise? = null

    // Muscle map state
    private var selected: Muscle? = null
    private var showBack = false
    private var body: BodyView? = null
    private var toggleHolder: LinearLayout? = null
    private var chipHolder: LinearLayout? = null
    private var listTitle: TextView? = null
    private var listBox: LinearLayout? = null

    // Library state
    private var query = ""
    private var equipFilter = "All"
    private var levelFilter = "All"
    private var libBox: LinearLayout? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("musclemap", MODE_PRIVATE)
        window.statusBarColor = C.BG
        window.navigationBarColor = C.NAV

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(C.BG)
        }
        content = FrameLayout(this)
        root.addView(content, LinearLayout.LayoutParams(MP, 0, 1f))
        navBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(C.NAV)
        }
        root.addView(navBar, LinearLayout.LayoutParams(MP, dp(60)))
        setContentView(root)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    detail != null -> { detail = null; render() }
                    tab == 0 && selected != null -> { selected = null; render() }
                    else -> finish()
                }
            }
        })
        render()
    }

    // ---------- helpers ----------
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun tv(t: String, size: Float = 14f, color: Int = C.TEXT, bold: Boolean = false): TextView =
        TextView(this).apply {
            text = t
            textSize = size
            setTextColor(color)
            if (bold) typeface = Typeface.DEFAULT_BOLD
        }

    private fun bg(color: Int, r: Int = 14): GradientDrawable = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(r).toFloat()
    }

    private fun lp(w: Int = MP, h: Int = WC) = LinearLayout.LayoutParams(w, h)

    private fun col(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(0, dp(16), 0, dp(24))
    }

    private fun scroll(inner: View): ScrollView = ScrollView(this).apply { addView(inner) }

    private fun pad(v: View, l: Int, t: Int, r: Int, b: Int): View {
        v.setPadding(dp(l), dp(t), dp(r), dp(b))
        return v
    }

    private fun chip(label: String, on: Boolean, click: () -> Unit): TextView =
        tv(label, 13f, if (on) Color.WHITE else C.SUB, on).apply {
            setPadding(dp(14), dp(8), dp(14), dp(8))
            background = bg(if (on) C.ACCENT else C.CARD, 20)
            layoutParams = LinearLayout.LayoutParams(WC, WC).apply { rightMargin = dp(8) }
            setOnClickListener { click() }
        }

    private fun chipRow(labels: List<String>, current: String, pick: (String) -> Unit): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(16), dp(4), dp(8), dp(4))
        }
        labels.forEach { l -> row.addView(chip(l, l == current) { pick(l) }) }
        return HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(row)
        }
    }

    private fun btn(label: String, filled: Boolean, click: () -> Unit): TextView =
        tv(label, 15f, if (filled) Color.WHITE else C.TEXT, true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(14), 0, dp(14))
            background = bg(if (filled) C.ACCENT else C.CARD, 14)
            layoutParams = LinearLayout.LayoutParams(0, WC, 1f).apply { setMargins(dp(6), 0, dp(6), 0) }
            setOnClickListener { click() }
        }

    private fun exRow(e: Exercise): View = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(14), dp(16), dp(14))
        background = bg(C.CARD)
        layoutParams = lp().apply { setMargins(dp(16), dp(5), dp(16), dp(5)) }
        addView(tv(e.name, 16f, C.TEXT, true))
        addView(tv("${e.primary.label}  ·  ${e.equipment}  ·  ${e.level}", 12f, C.SUB))
        addView(tv(e.sets, 12f, C.ACCENT))
        setOnClickListener { detail = e; render() }
    }

    // ---------- root render ----------
    private fun render() {
        navBar.removeAllViews()
        listOf("Muscle Map", "Library", "Log").forEachIndexed { i, label ->
            navBar.addView(
                tv(label, 13f, if (tab == i && detail == null) C.ACCENT else C.SUB, tab == i && detail == null).apply {
                    gravity = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(0, MP, 1f)
                    setOnClickListener { tab = i; detail = null; render() }
                }
            )
        }
        content.removeAllViews()
        val d = detail
        content.addView(
            when {
                d != null -> detailScreen(d)
                tab == 0 -> mapScreen()
                tab == 1 -> libraryScreen()
                else -> logScreen()
            }
        )
    }

    // ---------- MUSCLE MAP ----------
    private fun mapScreen(): View {
        val c = col()
        c.addView(pad(tv("Muscle Map", 26f, C.TEXT, true), 16, 0, 16, 0))
        c.addView(pad(tv("Tap a muscle to see exercises that target it", 13f, C.SUB), 16, 2, 16, 10))

        toggleHolder = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        c.addView(toggleHolder)

        val bv = BodyView(this)
        bv.onTap = { m -> pick(m) }
        body = bv
        c.addView(bv, lp(MP, dp(460)))

        chipHolder = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        c.addView(chipHolder)

        listTitle = tv("", 16f, C.TEXT, true).apply { setPadding(dp(16), dp(14), dp(16), dp(6)) }
        c.addView(listTitle)
        listBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        c.addView(listBox)

        refreshMap()
        return scroll(c)
    }

    private fun pick(m: Muscle) {
        selected = m
        val inFront = Body.FRONT.any { it.m == m }
        val inBack = Body.BACK.any { it.m == m }
        if (showBack && !inBack) showBack = false
        else if (!showBack && !inFront) showBack = true
        refreshMap()
    }

    private fun refreshMap() {
        body?.let { it.showBack = showBack; it.primary = selected }
        toggleHolder?.let { h ->
            h.removeAllViews()
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(dp(16), 0, dp(8), dp(4))
            }
            row.addView(chip("Front", !showBack) { showBack = false; refreshMap() })
            row.addView(chip("Back", showBack) { showBack = true; refreshMap() })
            h.addView(row)
        }
        chipHolder?.let { h ->
            h.removeAllViews()
            h.addView(chipRow(Muscle.values().map { it.label }, selected?.label ?: "") { l ->
                pick(Muscle.values().first { it.label == l })
            })
        }
        fillMapList()
    }

    private fun fillMapList() {
        val box = listBox ?: return
        box.removeAllViews()
        val m = selected
        if (m == null) {
            listTitle?.text = "Pick a muscle above"
            return
        }
        val main = Library.all.filter { it.primary == m }
        val extra = Library.all.filter { it.primary != m && m in it.secondary }
        listTitle?.text = "${m.label} · ${main.size} exercises"
        main.forEach { box.addView(exRow(it)) }
        if (extra.isNotEmpty()) {
            box.addView(pad(tv("Also works ${m.label.lowercase()}", 13f, C.SUB), 16, 14, 16, 4))
            extra.forEach { box.addView(exRow(it)) }
        }
    }

    // ---------- LIBRARY ----------
    private fun libraryScreen(): View {
        val wrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        wrap.addView(pad(tv("Exercise Library", 26f, C.TEXT, true), 16, 16, 16, 8))

        val et = EditText(this).apply {
            hint = "Search exercises or muscles"
            setHintTextColor(C.SUB)
            setTextColor(C.TEXT)
            setSingleLine()
            setText(query)
            background = bg(C.CARD, 12)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = lp().apply { setMargins(dp(16), 0, dp(16), dp(8)) }
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
                override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    query = s?.toString() ?: ""
                    fillLibList()
                }
            })
        }
        wrap.addView(et)

        wrap.addView(chipRow(listOf("All", "Bodyweight", "Dumbbell", "Barbell", "Cable", "Machine"), equipFilter) {
            equipFilter = it; render()
        })
        wrap.addView(chipRow(listOf("All", "Beginner", "Intermediate", "Advanced"), levelFilter) {
            levelFilter = it; render()
        })

        libBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(8), 0, dp(24))
        }
        wrap.addView(scroll(libBox!!), LinearLayout.LayoutParams(MP, 0, 1f))
        fillLibList()
        return wrap
    }

    private fun fillLibList() {
        val box = libBox ?: return
        box.removeAllViews()
        val q = query.trim().lowercase()
        val res = Library.all.filter { e ->
            (equipFilter == "All" || e.equipment == equipFilter) &&
                (levelFilter == "All" || e.level == levelFilter) &&
                (q.isEmpty() || e.name.lowercase().contains(q) ||
                    e.primary.label.lowercase().contains(q) ||
                    e.secondary.any { it.label.lowercase().contains(q) })
        }.sortedBy { it.name }
        box.addView(pad(tv("${res.size} exercises", 12f, C.SUB), 16, 0, 16, 4))
        res.forEach { box.addView(exRow(it)) }
    }

    // ---------- DETAIL ----------
    private fun detailScreen(e: Exercise): View {
        val c = col()
        c.addView(pad(tv("← Back", 15f, C.ACCENT, true).apply {
            setOnClickListener { detail = null; render() }
        }, 16, 0, 16, 10))
        c.addView(pad(tv(e.name, 26f, C.TEXT, true), 16, 0, 16, 4))
        c.addView(pad(tv("${e.primary.label} · ${e.equipment} · ${e.level}", 13f, C.SUB), 16, 0, 16, 8))

        val views = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(16), 0, dp(16), 0)
        }
        for (isBack in listOf(false, true)) {
            val bv = BodyView(this)
            bv.showBack = isBack
            bv.interactive = false
            bv.primary = e.primary
            bv.secondary = e.secondary.toSet()
            views.addView(bv, LinearLayout.LayoutParams(0, dp(300), 1f))
        }
        c.addView(views)

        val legend = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(8))
        }
        legend.addView(tv("●  Primary    ", 13f, C.ACCENT, true))
        legend.addView(tv("●  Secondary", 13f, C.AMBER, true))
        c.addView(legend)

        val stat = tv("Sets × Reps:  ${e.sets}", 15f, C.TEXT, true).apply {
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = bg(C.CARD)
            layoutParams = lp().apply { setMargins(dp(16), dp(4), dp(16), dp(8)) }
        }
        c.addView(stat)

        if (e.secondary.isNotEmpty()) {
            c.addView(pad(tv("Also works: " + e.secondary.joinToString(", ") { it.label }, 13f, C.SUB), 16, 0, 16, 8))
        }

        c.addView(pad(tv("How to do it", 18f, C.TEXT, true), 16, 8, 16, 4))
        e.steps.forEachIndexed { i, s ->
            c.addView(pad(tv("${i + 1}.  $s", 15f, C.TEXT).apply { setLineSpacing(0f, 1.15f) }, 16, 6, 16, 6))
        }

        val tip = tv("Tip: ${e.tip}", 14f, C.TEXT).apply {
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = bg(C.CARD)
            layoutParams = lp().apply { setMargins(dp(16), dp(12), dp(16), dp(12)) }
        }
        c.addView(tip)

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(10), dp(4), dp(10), 0)
        }
        row.addView(btn("Watch demo", false) {
            val url = "https://www.youtube.com/results?search_query=" + Uri.encode(e.name + " exercise form")
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        })
        row.addView(btn("Log it", true) { logDialog(e) })
        c.addView(row)
        return scroll(c)
    }

    // ---------- LOG ----------
    private fun loadLog(): JSONArray = JSONArray(prefs.getString("log", "[]"))
    private fun saveLog(a: JSONArray) = prefs.edit().putString("log", a.toString()).apply()

    private fun logDialog(e: Exercise) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(10), dp(20), 0)
        }
        fun field(h: String) = EditText(this).apply {
            hint = h
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        val sets = field("Sets")
        val reps = field("Reps per set")
        val weight = field("Weight (optional)")
        listOf(sets, reps, weight).forEach { box.addView(it) }

        AlertDialog.Builder(this)
            .setTitle("Log ${e.name}")
            .setView(box)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save") { _, _ ->
                val s = sets.text.toString().trim()
                val r = reps.text.toString().trim()
                if (s.isEmpty() || r.isEmpty()) {
                    Toast.makeText(this, "Enter sets and reps", Toast.LENGTH_SHORT).show()
                } else {
                    val o = JSONObject()
                        .put("t", System.currentTimeMillis())
                        .put("n", e.name)
                        .put("s", s)
                        .put("r", r)
                        .put("w", weight.text.toString().trim())
                    val old = loadLog()
                    val neu = JSONArray().put(o)
                    for (i in 0 until old.length()) neu.put(old.get(i))
                    saveLog(neu)
                    Toast.makeText(this, "Logged", Toast.LENGTH_SHORT).show()
                }
            }
            .show()
    }

    private fun logScreen(): View {
        val c = col()
        c.addView(pad(tv("Workout Log", 26f, C.TEXT, true), 16, 0, 16, 4))
        val log = loadLog()
        if (log.length() == 0) {
            c.addView(pad(tv("Nothing logged yet. Open any exercise and tap \"Log it\".", 14f, C.SUB), 16, 8, 16, 8))
            return scroll(c)
        }
        c.addView(pad(tv("${log.length()} entries · long-press one to delete", 13f, C.SUB), 16, 0, 16, 8))
        val dayFmt = SimpleDateFormat("EEEE, d MMM", Locale.getDefault())
        var last = ""
        for (i in 0 until log.length()) {
            val o = log.getJSONObject(i)
            val day = dayFmt.format(Date(o.getLong("t")))
            if (day != last) {
                c.addView(pad(tv(day, 14f, C.ACCENT, true), 16, 12, 16, 4))
                last = day
            }
            val w = o.optString("w")
            val detailLine = "${o.getString("s")} sets × ${o.getString("r")} reps" + if (w.isNotEmpty()) "  @ $w" else ""
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(16), dp(12), dp(16), dp(12))
                background = bg(C.CARD)
                layoutParams = lp().apply { setMargins(dp(16), dp(4), dp(16), dp(4)) }
                addView(tv(o.getString("n"), 16f, C.TEXT, true))
                addView(tv(detailLine, 13f, C.SUB))
                setOnLongClickListener {
                    AlertDialog.Builder(this@MainActivity)
                        .setTitle("Delete this entry?")
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Delete") { _, _ ->
                            val a = loadLog()
                            a.remove(i)
                            saveLog(a)
                            render()
                        }
                        .show()
                    true
                }
            }
            c.addView(row)
        }
        return scroll(c)
    }
}
