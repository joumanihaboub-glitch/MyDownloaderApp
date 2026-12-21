package com.joumani.mydownloaderapp

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {

    private val store = DownloadStoreHolder.store
    private lateinit var content: FrameLayout
    private lateinit var downloadsTab: Button
    private lateinit var sitesTab: Button
    private lateinit var settingsTab: Button
    private var browserView: BrowserView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store.load(this)

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        val title = TextView(this).apply {
            text = "محمّل الوسائط"
            textSize = 19f
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(30, 60, 110))
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }

        content = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }

        val tabs = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.rgb(240, 240, 240))
        }

        downloadsTab = Button(this).apply {
            text = "التحميلات"
            textSize = 13f
            isAllCaps = false
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        sitesTab = Button(this).apply {
            text = "المواقع"
            textSize = 13f
            isAllCaps = false
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        settingsTab = Button(this).apply {
            text = "الإعدادات"
            textSize = 13f
            isAllCaps = false
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        downloadsTab.setOnClickListener { selectTab(0) }
        sitesTab.setOnClickListener { selectTab(1) }
        settingsTab.setOnClickListener { selectTab(2) }

        tabs.addView(downloadsTab)
        tabs.addView(sitesTab)
        tabs.addView(settingsTab)

        root.addView(title)
        root.addView(content)
        root.addView(tabs)
        setContentView(root)

        selectTab(0)
    }

    private fun showView(view: View) {
        content.removeAllViews()
        content.addView(
            view,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
    }

    private fun selectTab(index: Int) {
        updateTabStyles(index)
        when (index) {
            0 -> showView(DownloadsView(this, store))
            1 -> showView(SitesView(this) { url, name -> openBrowser(url, name) })
            2 -> showView(SettingsView(this, store))
        }
    }

    private fun openBrowser(url: String, name: String) {
        browserView = BrowserView(
            context = this,
            store = store,
            siteName = name,
            initialUrl = url,
            onClose = {
                browserView = null
                selectTab(1)
            }
        )
        showView(browserView ?: return)
        updateTabStyles(-1)
    }

    private fun updateTabStyles(selected: Int) {
        val tabs = listOf(downloadsTab, sitesTab, settingsTab)
        tabs.forEachIndexed { index, tab ->
            tab.setBackgroundColor(
                if (index == selected) Color.rgb(200, 220, 255) else Color.TRANSPARENT
            )
        }
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (browserView?.handleBack() == true) return
        if (browserView != null) {
            browserView = null
            selectTab(1)
            return
        }
        super.onBackPressed()
    }
}
