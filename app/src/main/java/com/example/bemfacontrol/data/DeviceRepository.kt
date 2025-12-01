package com.example.bemfacontrol.data

import com.example.bemfacontrol.model.Device
import com.example.bemfacontrol.model.PowerState

/**
 * 临时数据源，用于演示界面
 * 后续可以改成从服务器/MQTT/TCP 获取
 */
object DeviceRepository {

    // 所有设备（模拟数据）
    private val devices = mutableListOf(
        Device("1", "客厅灯", "客厅", "已关闭", true, PowerState.OFF),
        Device("2", "卧室灯", "卧室", "已开启", true, PowerState.ON),
        Device("3", "厨房插座", "厨房", "已关闭", false, PowerState.OFF),
        Device("4", "书房灯", "书房", "动作中", true, PowerState.CHANGING),
        Device("5", "阳台灯", "阳台", "已关闭", true, PowerState.OFF)
    )

    // 已添加设备的 id 集合（用来判断重复、区分“未添加”）
    private val addedDeviceIds = mutableSetOf<String>()

    /** 获取所有设备（用于主页面展示） */
    fun getAllDevices(): List<Device> = devices

    /** 根据 id 获取单个设备（用于详情页） */
    fun getDeviceById(id: String): Device? = devices.find { it.id == id }

    /** 判断某个设备是否已添加 */
    fun isDeviceAdded(id: String): Boolean = addedDeviceIds.contains(id)

    /** 获取已添加的设备列表（用于推送页展示） */
    fun getAddedDevices(): List<Device> =
        devices.filter { addedDeviceIds.contains(it.id) }

    /**
     * 添加一批设备：
     * 返回真正“新添加”的数量（自动去除重复）
     */
    fun addDevices(devicesToAdd: List<Device>): Int {
        val beforeSize = addedDeviceIds.size
        devicesToAdd.forEach { device ->
            addedDeviceIds.add(device.id)
        }
        val afterSize = addedDeviceIds.size
        return (afterSize - beforeSize).coerceAtLeast(0)
    }
}
