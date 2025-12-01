package com.example.bemfacontrol.ui.main

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.bemfacontrol.R
import com.example.bemfacontrol.data.BemfaApi
import com.example.bemfacontrol.data.BemfaCommandHelper
import com.example.bemfacontrol.data.BemfaDeviceManager
import com.example.bemfacontrol.model.BemfaDevice
import com.example.bemfacontrol.ui.device.SingleDeviceActivity
import android.content.Context

class MainFragment : Fragment() {

    private lateinit var rvDevices: RecyclerView
    private lateinit var btnRefresh: ImageButton
    private lateinit var tvGroupName: TextView

    private lateinit var adapter: DeviceAdapter
    private val deviceList = mutableListOf<BemfaDevice>()

    private val handler = Handler(Looper.getMainLooper())

    // ⭐ 当前选中的本地分组；null 表示全部设备
    private var currentGroup: String? = null

    // 每分钟自动刷新一次所有设备状态
    // 自动刷新任务：每次执行前都从本地读取间隔
    private val autoRefreshRunnable = object : Runnable {
        override fun run() {
            val ctx = context ?: return

            // 刷新一次
            refreshFromServer(showErrorToast = false)

            // 读取本地设置的主页面自动刷新间隔（秒），默认 30s，最小 5s
            val sp = ctx.getSharedPreferences("bemfa_prefs", Context.MODE_PRIVATE)
            val sec = sp.getInt("main_auto_refresh_sec", 30).coerceAtLeast(5)
            val delayMs = sec * 1000L

            handler.postDelayed(this, delayMs)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val view = inflater.inflate(R.layout.fragment_main, container, false)

        rvDevices = view.findViewById(R.id.rvDevices)
        btnRefresh = view.findViewById(R.id.btnRefresh)
        tvGroupName = view.findViewById(R.id.tvGroupName)

        rvDevices.layoutManager = GridLayoutManager(context, 2)

        adapter = DeviceAdapter(
            devices = deviceList,
            onCardClick = { device ->
                val intent = Intent(requireContext(), SingleDeviceActivity::class.java)
                intent.putExtra("device_topic", device.topic)
                startActivity(intent)
            },
            onPowerClick = { device ->
                handlePowerClick(device)
            }
        )

        rvDevices.adapter = adapter

        // 初始显示：全部设备
        updateGroupTitle()

        // ⭐ 点击“设备分组”文本，弹出分组选择
        tvGroupName.setOnClickListener {
            showGroupSelectDialog()
        }

        // 刷新按钮：这里仍然用简单版本（按需求：发 CheckState，然后拉 allTopic）
        btnRefresh.setOnClickListener {
            val ctx = requireContext()
            Toast.makeText(ctx, "正在刷新设备状态...", Toast.LENGTH_SHORT).show()

            Thread {
                val visibleDevices = BemfaDeviceManager.getVisibleDevices(ctx, currentGroup)

                visibleDevices.forEach { d ->
                    if (!d.online) return@forEach
                    // 这里可以以后换成 BemfaCommandHelper.sendWithRetry(...)
                    BemfaApi.postMsg(ctx, d.topic, "CheckState") { _, _ -> }
                    Thread.sleep(300)
                }

                Thread.sleep(1000)

                BemfaApi.fetchAllTopics(ctx) { ok, err ->
                    activity?.runOnUiThread {
                        if (!ok) {
                            Toast.makeText(
                                ctx,
                                "刷新失败：${err ?: "未知错误"}",
                                Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            rebuildList(ctx)
                            Toast.makeText(ctx, "刷新完成", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }.start()
        }

        // 进入页面时，先主动拉一次数据
        refreshFromServer(showErrorToast = true)

        return view
    }

    override fun onStart() {
        super.onStart()
        handler.post(autoRefreshRunnable)
    }

    override fun onStop() {
        super.onStop()
        handler.removeCallbacks(autoRefreshRunnable)
    }

    override fun onResume() {
        super.onResume()
        // 从单设备页面返回时，重新按当前分组刷新一次（不必访问网络）
        context?.let { rebuildList(it) }
    }

    /**
     * 从服务器获取所有主题信息，并刷新列表
     */
    private fun refreshFromServer(showErrorToast: Boolean) {
        val ctx = context ?: return
        BemfaApi.fetchAllTopics(ctx) { ok, err ->
            activity?.runOnUiThread {
                if (!ok) {
                    if (showErrorToast) {
                        Toast.makeText(
                            ctx,
                            "获取设备列表失败：${err ?: "未知错误"}",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    return@runOnUiThread
                }

                rebuildList(ctx)
            }
        }
    }

    /**
     * 根据 currentGroup 从全局管理器取数据，刷新列表
     */
    private fun rebuildList(ctx: android.content.Context) {
        deviceList.clear()
        deviceList.addAll(BemfaDeviceManager.getVisibleDevices(ctx, currentGroup))
        adapter.notifyDataSetChanged()
        updateGroupTitle()
    }

    /**
     * 更新顶部分组标题文案
     */
    private fun updateGroupTitle() {
        tvGroupName.text = if (currentGroup.isNullOrBlank()) {
            "设备分组：全部设备"
        } else {
            "设备分组：$currentGroup"
        }
    }

    /**
     * 分组选择弹窗：
     * - 第一项：全部设备
     * - 后续项：所有存在的本地分组名称
     */
    private fun showGroupSelectDialog() {
        val ctx = requireContext()
        val groups = BemfaDeviceManager.getAllLocalGroups(ctx).toMutableList().sorted()

        val items = mutableListOf<String>()
        items.add("全部设备")
        items.addAll(groups)

        AlertDialog.Builder(ctx)
            .setTitle("选择分组")
            .setItems(items.toTypedArray()) { _, which ->
                currentGroup = if (which == 0) null else items[which]
                rebuildList(ctx)
            }
            .show()
    }

    /**
     * 主页面点击设备卡片中的电源按钮
     * 这里使用 BemfaCommandHelper 实现“丢包重试 + 状态更新”
     */
    private fun handlePowerClick(device: BemfaDevice) {
        val ctx = context ?: return

        if (!device.online) {
            Toast.makeText(ctx, "设备离线，无法操作", Toast.LENGTH_SHORT).show()
            return
        }

        val currentState = device.state
        val sendMsg: String
        val targetFinalState: Int

        when (currentState) {
            0 -> {
                sendMsg = "on"
                targetFinalState = 2
            }
            2 -> {
                sendMsg = "off"
                targetFinalState = 0
            }
            1 -> {
                Toast.makeText(ctx, "设备正在动作中，请稍后再试", Toast.LENGTH_SHORT).show()
                return
            }
            else -> {
                sendMsg = "on"
                targetFinalState = 2
            }
        }

        // ⭐ 使用丢包重试 Helper
        BemfaCommandHelper.sendWithRetry(
            context = ctx,
            topic = device.topic,
            msgToSend = sendMsg,
            maxRetry = 3,
            onSuccess = { lastMsg, time, unix ->
                // 收到“不是回显”的最新消息 => 更新全局设备信息
                BemfaDeviceManager.updateSingleDeviceMsg(device.topic, lastMsg, time, unix)

                activity?.runOnUiThread {
                    rebuildList(ctx)
                }

                // 如果是“动作中”，18 秒后再尝试把状态拉到目标最终值
                if (lastMsg.contains("开启中") ||
                    lastMsg.contains("关闭中") ||
                    lastMsg.contains("动作中") ||
                    lastMsg.contains("正在动作中")
                ) {
                    handler.postDelayed({
                        BemfaDeviceManager.setDeviceState(device.topic, targetFinalState)
                        activity?.runOnUiThread {
                            rebuildList(ctx)
                        }
                    }, 18_000)
                }
            },
            onFail = { errMsg ->
                activity?.runOnUiThread {
                    Toast.makeText(ctx, errMsg, Toast.LENGTH_SHORT).show()
                }
            }
        )
    }
}
