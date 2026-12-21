package com.joumani.mydownloaderapp

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class SitesView(
    context: Context,
    private val onOpen: (url: String, name: String) -> Unit
) : LinearLayout(context) {

    init {
        orientation = LinearLayout.VERTICAL
        setBackgroundColor(Color.rgb(250, 250, 250))
        setPadding(dp(16), dp(20), dp(16), dp(16))

        val youtube = Button(context).apply {
            text = "YouTube\nافتح وابحث عن المقطع اللي يعجبك"
            textSize = 17f
            isAllCaps = false
            setPadding(dp(16), dp(18), dp(16), dp(18))
            setBackgroundColor(Color.rgb(225, 40, 40))
            setTextColor(Color.WHITE)
            setOnClickListener { onOpen("https://m.youtube.com", "YouTube") }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val hint = TextView(context).apply {
            text = "عند ظهور رابط مقطع، اضغط تحميل. تقدر كمان الصق رابط مباشر من تبويب التحميلات."
            textSize = 13f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(110, 110, 110))
            setPadding(dp(8), dp(18), dp(8), dp(8))
        }

        addView(youtube)
        addView(hint)
    }
}
