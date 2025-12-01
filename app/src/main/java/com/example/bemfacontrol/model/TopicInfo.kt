package com.example.bemfacontrol.model

/**
 * 主题信息（从 allTopic 接口取出的精简版）
 */
data class TopicInfo(
    val topic: String,
    val name: String,
    val online: Boolean
)
