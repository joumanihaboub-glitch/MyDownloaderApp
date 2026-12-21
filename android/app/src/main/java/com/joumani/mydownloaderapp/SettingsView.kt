package com.joumani.mydownloaderapp

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class SettingsView(
    context: Context,
    private val store: DownloadStore
) : ScrollView(context) {

    private lateinit var countText: TextView
    private lateinit var pathText: TextView

    init {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(250, 250, 250))
            setPadding(dp(16), dp(20), dp(16), dp(16))
        }

        countText = TextView(context).apply {
            textSize = 16f
            setTextColor(Color.rgb(30, 30, 30))
            setPadding(dp(4), dp(4), dp(4), dp(12))
        }

        val pathLabel = TextView(context).apply {
            text = "مسار الحفظ"
            textSize = 14f
            setTextColor(Color.rgb(90, 90, 90))
        }

        pathText = TextView(context).apply {
            textSize = 12f
            setTextColor(Color.rgb(40, 80, 150))
            setPadding(dp(4), dp(4), dp(4), dp(16))
        }

        val clear = Button(context).apply {
            text = "مسح كل التحميلات"
            setTextColor(Color.rgb(190, 40, 40))
            setAllCaps(false)
            setOnClickListener { confirmClear() }
        }

        val info = TextView(context).apply {
            text = "التطبيق يحفظ الملفات داخل مساحة التطبيق الخاصة به على الجهاز."
            textSize = 12f
            setTextColor(Color.rgb(110, 110, 110))
            setPadding(dp(4), dp(16), dp(4), dp(4))
        }

        root.addView(countText)
        root.addView(pathLabel)
        root.addView(pathText)
        root.addView(clear)
        root.addView(info)
        addView(
            root,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        )
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        refresh()
    }

    private fun refresh() {
        store.load(context)
        countText.text = "عدد الملفات: ${store.items.size}"
        pathText.text = store.downloadsFolder(context)
    }

    private fun confirmClear() {
        AlertDialog.Builder(context)
            .setTitle("مسح كل التحميلات؟")
            .setMessage("بيتم حذف كل سجلات التحميل والملفات المحفوظة.")
            .setPositiveButton("مسح") { _, _ ->
                store.clearAll(context)
                refresh()
                Toast.makeText(context, "تم المسح", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }
}
