package com.example.bemfacontrol.model

/**
 * 设备数据模型
 * status: 设备状态（如：已开启/已关闭/动作中）
 * online: 是否在线
 */
data class Device(
    val id: String,
    var name: String,
    var groupName: String,
    var status: String,
    var online: Boolean,
    var powerState: PowerState     // 三态开关状态
)

/**
 * 电源按钮三种状态
 */
enum class PowerState {
    ON,
    OFF,
    CHANGING
}
