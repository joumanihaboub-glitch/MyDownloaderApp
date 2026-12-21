package com.joumani.mydownloaderapp

import android.view.View

fun View.dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
