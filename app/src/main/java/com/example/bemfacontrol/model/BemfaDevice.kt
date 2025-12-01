package com.example.bemfacontrol.model

/**
 * 巴法云设备信息 + 本地扩展字段
 *
 * state: 0=已关闭, 1=动作中, 2=已开启
 * localGroup: App 本地分组名（用户在“设备分组”里设置）
 */
data class BemfaDevice(
    val topic: String,
    var name: String,
    var online: Boolean,
    var msg: String,
    var deviceType: String? = null,
    var group: String? = null,          // 云平台的 group（如有）
    var createTime: String? = null,
    var lastMsgTime: String? = null,
    var lastMsgUnix: Long? = null,
    var state: Int = 0,
    var localGroup: String? = null      // ⭐ App 本地分组
)
