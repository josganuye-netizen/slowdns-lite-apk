package com.custom.slowdns

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object LogBus {
    private val lines = ArrayList<String>()
    private val fmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    @Synchronized
    fun append(msg: String) {
        val time = fmt.format(Date())
        lines.add("[$time] $msg")
        if (lines.size > 200) {
            lines.removeAt(0)
        }
    }

    @Synchronized
    fun dump(): String = lines.joinToString("\n")
}
