package com.abdo.zip

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.*
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

class MainActivity : Activity() {
    private val picked = ArrayList<Uri>()
    private lateinit var listBox: LinearLayout
    private lateinit var status: TextView
    private lateinit var bar: ProgressBar
    private lateinit var startBtn: TextView
    private val chips = ArrayList<TextView>()
    private var level = 9
    private val busy = AtomicBoolean(false)
    private val levels = listOf("سريع" to 3, "متوازن" to 6, "أقصى ضغط" to 9)

    private val RC_PICK = 1
    private val RC_SAVE = 2

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun bg(color: Int, r: Int = 22, stroke: Int = 0): GradientDrawable =
        GradientDrawable().apply { setColor(color); cornerRadius = dp(r).toFloat(); if (stroke != 0) setStroke(dp(1), stroke) }

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = bg(Color.argb(24, 255, 255, 255), 22, Color.argb(40, 255, 255, 255))
        setPadding(dp(18), dp(16), dp(18), dp(16))
        layoutDirection = View.LAYOUT_DIRECTION_RTL
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(14) }
    }

    private fun tv(t: String, size: Float = 16f, color: Int = Color.WHITE, bold: Boolean = false) = TextView(this).apply {
        text = t; textSize = size; setTextColor(color)
        if (bold) typeface = Typeface.DEFAULT_BOLD
        textDirection = View.TEXT_DIRECTION_RTL
    }

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        window.statusBarColor = Color.BLACK
        window.navigationBarColor = Color.BLACK
        val scroll = ScrollView(this).apply { setBackgroundColor(Color.parseColor("#050505")) }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(36), dp(18), dp(24))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        scroll.addView(root)
        root.addView(tv("ZiP AbDo iL PoLiCe", 26f, bold = true))
        root.addView(tv("أقوى ضغط بدون فقد للبيانات", 14f, Color.GRAY).apply { setPadding(0, dp(4), 0, dp(18)) })

        val pick = card().apply { gravity = Gravity.CENTER; setPadding(dp(18), dp(30), dp(18), dp(30)) }
        pick.addView(tv("＋", 34f).apply { gravity = Gravity.CENTER })
        pick.addView(tv("اختار الملفات", 18f).apply { gravity = Gravity.CENTER })
        pick.setOnClickListener {
            if (busy.get()) return@setOnClickListener
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE); type = "*/*"
                putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            }, RC_PICK)
        }
        root.addView(pick)

        listBox = card().also { root.addView(it) }
        renderList()

        val lv = card()
        lv.addView(tv("مستوى الضغط", 15f).apply { setPadding(0, 0, 0, dp(10)) })
        val row = LinearLayout(this).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL }
        levels.forEach { (name, v) ->
            val c = tv(name, 15f, Color.LTGRAY).apply {
                setPadding(dp(16), dp(10), dp(16), dp(10))
                layoutParams = LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(8) }
                setOnClickListener { level = v; refreshChips() }
            }
            chips.add(c); row.addView(c)
        }
        lv.addView(row)
        lv.addView(tv("الصيغة: 7z (LZMA2) - بتفتح على الكمبيوتر بـ 7-Zip", 12f, Color.GRAY).apply { setPadding(0, dp(10), 0, 0) })
        root.addView(lv)
        refreshChips()

        val st = card()
        status = tv("جاهز", 15f)
        bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply { max = 1000; progress = 0 }
        bar.progressDrawable.setColorFilter(Color.parseColor("#C0141F"), android.graphics.PorterDuff.Mode.SRC_IN)
        st.addView(status); st.addView(bar)
        root.addView(st)

        startBtn = tv("ابدأ الضغط", 20f, bold = true).apply {
            gravity = Gravity.CENTER
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(Color.parseColor("#8B0A14"), Color.parseColor("#4D0409"))).apply { cornerRadius = dp(22).toFloat() }
            setPadding(0, dp(18), 0, dp(18))
            setOnClickListener {
                if (busy.get()) return@setOnClickListener
                if (picked.isEmpty()) { Toast.makeText(this@MainActivity, "اختار ملفات الأول", Toast.LENGTH_SHORT).show(); return@setOnClickListener }
                startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE); type = "application/x-7z-compressed"
                    putExtra(Intent.EXTRA_TITLE, "archive.7z")
                }, RC_SAVE)
            }
        }
        root.addView(startBtn)
        setContentView(scroll)
    }

    private fun refreshChips() {
        chips.forEachIndexed { i, c ->
            val on = levels[i].second == level
            c.background = if (on) bg(Color.parseColor("#7A0912"), 16, Color.parseColor("#A50F1B")) else bg(Color.TRANSPARENT, 16, Color.parseColor("#444444"))
            c.setTextColor(if (on) Color.WHITE else Color.LTGRAY)
        }
    }

    private fun nameOf(u: Uri): String = contentResolver.query(u, null, null, null, null)?.use {
        if (it.moveToFirst()) it.getString(it.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME)) else null
    } ?: "file"

    private fun sizeOf(u: Uri): Long = contentResolver.query(u, null, null, null, null)?.use {
        if (it.moveToFirst()) it.getLong(it.getColumnIndexOrThrow(OpenableColumns.SIZE)) else 0L
    } ?: 0L

    private fun renderList() {
        listBox.removeAllViews()
        if (picked.isEmpty()) { listBox.addView(tv("مفيش ملفات متحددة", 14f, Color.GRAY)); return }
        var total = 0L
        picked.forEach { u ->
            val sz = sizeOf(u); total += sz
            listBox.addView(tv("${nameOf(u)}  -  ${Compressor.fmt(sz)}", 14f).apply { setPadding(0, dp(3), 0, dp(3)) })
        }
        listBox.addView(tv("الإجمالي: ${Compressor.fmt(total)}", 14f, Color.parseColor("#E0202C"), true).apply { setPadding(0, dp(8), 0, 0) })
    }

    override fun onActivityResult(rc: Int, res: Int, data: Intent?) {
        super.onActivityResult(rc, res, data)
        if (res != RESULT_OK || data == null) return
        if (rc == RC_PICK) {
            picked.clear()
            val cd = data.clipData
            if (cd != null) for (i in 0 until cd.itemCount) picked.add(cd.getItemAt(i).uri)
            else data.data?.let { picked.add(it) }
            renderList()
        } else if (rc == RC_SAVE) {
            val out = data.data ?: return
            runJob(out)
        }
    }

    private fun runJob(out: Uri) {
        if (!busy.compareAndSet(false, true)) return
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        startBtn.alpha = 0.5f
        val inputs = picked.map { Triple(it, nameOf(it), sizeOf(it)) }
        Thread {
            val tmp = File(cacheDir, "work.7z")
            try {
                val t0 = System.currentTimeMillis()
                val total = inputs.sumOf { it.third }
                Compressor.compress(this, inputs, tmp, level) { done ->
                    runOnUiThread {
                        bar.progress = if (total > 0) (done * 700 / total).toInt() else 0
                        status.text = "جاري الضغط... ${Compressor.fmt(done)} / ${Compressor.fmt(total)}"
                    }
                }
                runOnUiThread { status.text = "فحص السلامة..." }
                Compressor.verify(tmp) { done ->
                    runOnUiThread { bar.progress = 700 + (if (total > 0) (done * 250 / total).toInt() else 0) }
                }
                runOnUiThread { status.text = "حفظ الملف..." }
                contentResolver.openOutputStream(out)!!.use { o -> tmp.inputStream().use { it.copyTo(o, 1 shl 16) } }
                val secs = (System.currentTimeMillis() - t0) / 1000.0
                val saved = if (total > 0) 100.0 - tmp.length() * 100.0 / total else 0.0
                runOnUiThread {
                    bar.progress = 1000
                    status.text = "تمام ✓ سليم\nالأصلي: ${Compressor.fmt(total)}\nبعد الضغط: ${Compressor.fmt(tmp.length())}\nالتوفير: ${"%.1f".format(saved)}%  (${"%.0f".format(secs)} ثانية)"
                }
            } catch (t: Throwable) {
                runOnUiThread { status.text = "حصل خطأ: ${t.javaClass.simpleName} ${t.message ?: ""}" }
            } finally {
                tmp.delete()
                runOnUiThread { busy.set(false); startBtn.alpha = 1f; window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
            }
        }.start()
    }
}
