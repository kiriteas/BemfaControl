package com.example.bemfacontrol.data

import android.content.Context
import com.example.bemfacontrol.model.BemfaDevice
import java.util.concurrent.ConcurrentHashMap

/**
 * 全局设备状态管理，所有页面共用
 */
object BemfaDeviceManager {

    /** topic -> BemfaDevice */
    private val deviceMap: MutableMap<String, BemfaDevice> = ConcurrentHashMap()

    /**
     * 获取当前所有本地已知设备（无论是否隐藏）
     */
    fun getAllLocalDevices(context: Context): List<BemfaDevice> {
        return deviceMap.values.toList()
    }

    // ---------- 状态 & 云端字段相关 ----------

    /**
     * 用 allTopic 返回的列表刷新全局设备表
     */
    @Synchronized
    fun updateFromAllTopics(list: List<BemfaDevice>) {
        for (d in list) {
            val old = deviceMap[d.topic]
            if (old == null) {
                d.state = computeStateFromMsg(d.online, d.msg, 0)
                deviceMap[d.topic] = d
            } else {
                old.name = d.name
                old.online = d.online
                old.msg = d.msg
                old.deviceType = d.deviceType
                old.group = d.group
                old.createTime = d.createTime
                old.lastMsgTime = d.lastMsgTime
                old.lastMsgUnix = d.lastMsgUnix
                // ⭐ localGroup 不覆盖，保留用户在 App 里设置的分组
                old.state = computeStateFromMsg(old.online, old.msg, old.state)
            }
        }
    }

    /**
     * 本地删除设备（不访问网络）：
     * - 从内存 map 移除
     * - 如有需要，也可以顺便清理本地分组 / 隐藏信息（根据你之前保存的 key）
     */
    fun removeDeviceLocal(context: Context, topic: String) {
        deviceMap.remove(topic)

        // 同时清理该 topic 的本地分组、隐藏等信息（根据之前定义的 key）
        val sp = context.getSharedPreferences("bemfa_prefs", Context.MODE_PRIVATE)
        // 隐藏列表
        val hiddenSet = sp.getStringSet("hidden_topics", emptySet())?.toMutableSet() ?: mutableSetOf()
        if (hiddenSet.remove(topic)) {
            sp.edit().putStringSet("hidden_topics", hiddenSet).apply()
        }

        // 分组信息（如果你是用 JSON 或 key 前缀存的，也可以在这里清理。
        // 例如：local_group_<topic> 这种）
        val groupKey = "local_group_$topic"
        if (sp.contains(groupKey)) {
            sp.edit().remove(groupKey).apply()
        }
    }


    /**
     * 更新单个主题最后一条消息（来自 getmsg）
     */
    @Synchronized
    fun updateSingleDeviceMsg(
        topic: String,
        msg: String,
        time: String?,
        unix: Long?
    ) {
        val d = deviceMap[topic] ?: return
        d.msg = msg
        d.lastMsgTime = time
        d.lastMsgUnix = unix
        d.state = computeStateFromMsg(d.online, msg, d.state)
    }

    /**
     * 设置某个设备的状态（0/1/2）
     */
    @Synchronized
    fun setDeviceState(topic: String, state: Int) {
        deviceMap[topic]?.state = state
    }

    /** 获取某个 topic 的设备 */
    fun getDevice(topic: String): BemfaDevice? = deviceMap[topic]

    /** 获取所有设备（不做隐藏过滤） */
    fun getAllDevices(): List<BemfaDevice> = deviceMap.values.toList()

    /**
     * 根据 online + msg 计算状态：
     * 0：已关闭；1：动作中；2：已开启
     *
     * ❗不再使用 "on"/"off" 来判断状态，避免与 App 发出的控制指令混淆
     */
    fun computeStateFromMsg(online: Boolean, msg: String?, oldState: Int = 0): Int {
        if (!online) {
            // 离线统一当作 0（UI 会单独用红字显示设备离线）
            return 0
        }

        val m = msg?.trim() ?: ""
        if (m.isEmpty()) return oldState

        val lower = m.lowercase()

        // ===== 先判断“已关闭”系列（不使用 off ）=====
        if (m.contains("已关闭") ||
            m.contains("阀门已关闭") ||
            m.contains("水泵已关闭")
        ) {
            return 0
        }

        // ===== 再判断“已开启 / 已打开”系列（不使用 on ）=====
        if (m.contains("已开启") ||
            m.contains("已打开") ||
            m.contains("阀门已开启") ||
            m.contains("水泵已开启")
        ) {
            return 2
        }

        // ===== 动作中：开启中 / 关闭中 / 正在动作中 =====
        if (m.contains("开启中") ||
            m.contains("关闭中") ||
            m.contains("动作中") ||
            m.contains("正在动作中")
        ) {
            return 1
        }

        // ===== 查询指令本身不应该改变状态 =====
        if (lower == "checkstate") {
            return oldState
        }

        // 其他未识别内容，不修改状态（避免误判）
        return oldState
    }

    // ---------- 本地隐藏设备 & 本地分组 ----------

    /**
     * 把 SharedPreferences 中保存的 localGroup 应用到内存里的 deviceMap
     */
    @Synchronized
    private fun applyLocalGroups(context: Context) {
        val sp = context.getSharedPreferences("bemfa_prefs", Context.MODE_PRIVATE)
        val all = sp.all // key -> Any

        all.forEach { (key, value) ->
            if (key.startsWith("group_")) {
                val topic = key.removePrefix("group_")
                val groupName = value as? String
                deviceMap[topic]?.localGroup = groupName
            }
        }
    }

    /**
     * 设置某个设备的本地分组：
     * - groupName 为 null 或空串 => 清除分组
     * - 否则保存到 SharedPreferences，并写入 device.localGroup
     */
    @Synchronized
    fun setLocalGroup(context: Context, topic: String, groupName: String?) {
        val sp = context.getSharedPreferences("bemfa_prefs", Context.MODE_PRIVATE)
        val editor = sp.edit()
        val key = "group_$topic"

        if (groupName.isNullOrBlank()) {
            editor.remove(key)
            deviceMap[topic]?.localGroup = null
        } else {
            editor.putString(key, groupName)
            deviceMap[topic]?.localGroup = groupName
        }
        editor.apply()
    }

    /**
     * 获取所有本地分组名称（去重）
     */
    fun getAllLocalGroups(context: Context): Set<String> {
        applyLocalGroups(context)
        return deviceMap.values
            .mapNotNull { it.localGroup?.takeIf { g -> g.isNotBlank() } }
            .toSet()
    }

    /**
     * 获取“应该在主页显示”的设备（不过滤分组，只过滤隐藏）
     * 兼容旧代码
     */
    fun getVisibleDevices(context: Context): List<BemfaDevice> =
        getVisibleDevices(context, null)

    /**
     * 获取按分组过滤后的设备列表：
     * @param groupName null => 全部分组；非空 => 只要 localGroup == groupName
     */
    fun getVisibleDevices(context: Context, groupName: String?): List<BemfaDevice> {
        val sp = context.getSharedPreferences("bemfa_prefs", Context.MODE_PRIVATE)
        val hidden = sp.getStringSet("hidden_topics", emptySet()) ?: emptySet()

        applyLocalGroups(context)

        return deviceMap.values
            .filter { !hidden.contains(it.topic) }
            .filter { d ->
                if (groupName.isNullOrBlank()) {
                    true
                } else {
                    d.localGroup == groupName
                }
            }
            .sortedBy { it.lastMsgUnix ?: 0L }
    }
}
