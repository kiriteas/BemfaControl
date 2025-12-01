package com.example.bemfacontrol.ui.device

/**
 * 历史消息数据结构
 */
data class HistoryMessage(
    val time: String,
    val msg: String,
    val unix: Long
)
