package com.joumani.mydownloaderapp

import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast

class DownloadsView(
    context: Context,
    private val store: DownloadStore
) : LinearLayout(context) {

    private val handler = Handler(Looper.getMainLooper())
    private val adapter = ItemsAdapter()

    private val poll = object : Runnable {
        override fun run() {
            store.refresh(context)
            adapter.notifyDataSetChanged()
            val error = store.consumeError()
            if (!error.isNullOrBlank()) {
                AlertDialog.Builder(context)
                    .setTitle("تنبيه")
                    .setMessage(error)
                    .setPositiveButton("حسنًا", null)
                    .show()
            }
            handler.postDelayed(this, 700)
        }
    }

    init {
        orientation = LinearLayout.VERTICAL
        setBackgroundColor(Color.rgb(250, 250, 250))

        val manualBar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(8))
        }

        val input = EditText(context).apply {
            hint = "الصق رابط فيديو مباشر..."
            isSingleLine = true
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            textSize = 14f
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        val addButton = Button(context).apply {
            text = "تنزيل"
            textSize = 13f
            setOnClickListener {
                val url = input.text.toString().trim()
                if (url.isBlank()) return@setOnClickListener
                store.enqueue(context, url, url)
                input.text.clear()
                adapter.notifyDataSetChanged()
            }
        }

        manualBar.addView(input)
        manualBar.addView(addButton)
        addView(
            manualBar,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        )

        val empty = TextView(context).apply {
            text = "ما فيه تحميلات\nافتح YouTube من تبويب المواقع وحمّل مقطع"
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(130, 130, 130))
        }

        val list = ListView(context).apply {
            this.adapter = this@DownloadsView.adapter
            this.emptyView = empty
            dividerHeight = dp(1)
            cacheColorHint = Color.TRANSPARENT
        }

        val listFrame = FrameLayout(context).apply {
            addView(list, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            addView(empty, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        }

        addView(
            listFrame,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        )
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        store.load(context)
        adapter.notifyDataSetChanged()
        poll.run()
    }

    override fun onDetachedFromWindow() {
        handler.removeCallbacks(poll)
        super.onDetachedFromWindow()
    }

    private fun openItem(item: DownloadRecord) {
        val uri = store.uriFor(context, item)
        if (uri == null) {
            Toast.makeText(context, "الملف غير متاح", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, store.mimeTypeFor(item.fileName))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "ما فيه تطبيق يفتح هذا النوع", Toast.LENGTH_SHORT).show()
        }
    }

    private fun confirmDelete(item: DownloadRecord) {
        AlertDialog.Builder(context)
            .setTitle("حذف التحميل؟")
            .setMessage(item.fileName)
            .setPositiveButton("حذف") { _, _ ->
                store.delete(context, item.id)
                adapter.notifyDataSetChanged()
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }

    private inner class ItemsAdapter : ArrayAdapter<DownloadRecord>(context, 0, store.items) {
        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val item = getItem(position) ?: return View(context)
            val row = (convertView as? LinearLayout) ?: LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(14), dp(10), dp(14), dp(10))
            }
            row.removeAllViews()
            row.setBackgroundColor(
                if (position % 2 == 0) Color.rgb(255, 255, 255) else Color.rgb(250, 250, 250)
            )

            val top = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
            val name = TextView(context).apply {
                text = item.fileName
                textSize = 15f
                setTextColor(Color.rgb(25, 25, 25))
                isSingleLine = true
                ellipsize = TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val status = TextView(context).apply {
                val (label, color) = when (item.status) {
                    "queued" -> "بالانتظار" to Color.rgb(180, 110, 0)
                    "downloading" -> "جاري التحميل" to Color.rgb(30, 90, 180)
                    "completed" -> "مكتمل" to Color.rgb(20, 140, 70)
                    "failed" -> "فشل" to Color.rgb(190, 40, 40)
                    else -> item.status to Color.rgb(100, 100, 100)
                }
                text = label
                textSize = 12f
                setTextColor(Color.WHITE)
                setBackgroundColor(color)
                setPadding(dp(6), dp(2), dp(6), dp(2))
            }
            val delete = Button(context).apply {
                text = "حذف"
                textSize = 12f
                setOnClickListener { confirmDelete(item) }
            }

            top.addView(name)
            top.addView(status)
            top.addView(delete)
            row.addView(top)

            if (item.status == "downloading" || item.status == "queued") {
                val progress = ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
                    max = 100
                    progress = item.progress
                }
                row.addView(
                    progress,
                    LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(8))
                )
                val percent = TextView(context).apply {
                    text = "${item.progress}%"
                    textSize = 12f
                    setTextColor(Color.rgb(110, 110, 110))
                }
                row.addView(percent)
            }

            if (item.status == "completed") {
                val bottom = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.END
                }
                val open = Button(context).apply {
                    text = "فتح"
                    textSize = 13f
                    setOnClickListener { openItem(item) }
                }
                bottom.addView(open)
                row.addView(bottom)
            }

            if (item.status == "failed") {
                val url = TextView(context).apply {
                    text = item.mediaUrl
                    textSize = 11f
                    setTextColor(Color.rgb(150, 70, 70))
                    isSingleLine = true
                    ellipsize = TextUtils.TruncateAt.END
                }
                row.addView(url)
            }

            return row
        }
    }
}
