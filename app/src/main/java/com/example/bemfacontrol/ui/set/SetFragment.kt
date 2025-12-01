package com.example.bemfacontrol.ui.set

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.*
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.example.bemfacontrol.R

class SetFragment : Fragment() {

    private lateinit var itemKeySetting: TextView
    private lateinit var itemTypeSetting: TextView
    private lateinit var itemHideDevice: TextView      // 原来叫 itemAddDevice，变量名可以这么起
    private lateinit var itemPushCommand: TextView
    private lateinit var itemDeleteDeviceView: TextView

    // 保存在内存里的值（同时会写到 SharedPreferences）
    private var secretKey: String = ""
    private var deviceType: String = "MQTT" // 或 TCP

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val view = inflater.inflate(R.layout.fragment_set, container, false)

        itemKeySetting = view.findViewById(R.id.itemKeySetting)
        itemTypeSetting = view.findViewById(R.id.itemTypeSetting)
        itemHideDevice = view.findViewById(R.id.itemAddDevice)   // 布局 id 仍是 itemAddDevice
        itemPushCommand = view.findViewById(R.id.itemPushCommand)
        itemDeleteDeviceView = view.findViewById(R.id.itemDeleteDevice)

        // 从 SharedPreferences 读取之前保存的密钥和设备类型
        val sp = requireContext().getSharedPreferences("bemfa_prefs", Context.MODE_PRIVATE)
        secretKey = sp.getString("open_id", "") ?: ""
        deviceType = sp.getString("device_type", "MQTT") ?: "MQTT"

        // 密钥设置
        itemKeySetting.setOnClickListener {
            showKeyDialog()
        }

        // 设备类型设置
        itemTypeSetting.setOnClickListener {
            showTypeDialog()
        }

        // 隐藏设备（原来的添加设备）
        itemHideDevice.setOnClickListener {
            startActivity(Intent(requireContext(), HideDeviceActivity::class.java))
        }

        // 推送指令页面
        itemPushCommand.setOnClickListener {
            startActivity(Intent(requireContext(), SetPushActivity::class.java))
        }

        // 删除设备 -> 进入设备管理页面
        itemDeleteDeviceView.setOnClickListener {
            val intent = Intent(requireContext(), DeviceManageActivity::class.java)
            startActivity(intent)
        }

        return view
    }

    /**
     * 密钥设置对话框（openID）
     */
    private fun showKeyDialog() {
        val editText = EditText(requireContext())
        editText.hint = "请输入密钥（openID）"
        editText.setText(secretKey)

        AlertDialog.Builder(requireContext())
            .setTitle("密钥设置")
            .setView(editText)
            .setPositiveButton("确定") { _, _ ->
                secretKey = editText.text.toString()
                val sp = requireContext().getSharedPreferences("bemfa_prefs", Context.MODE_PRIVATE)
                sp.edit().putString("open_id", secretKey).apply()
                Toast.makeText(context, "密钥已保存", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("取消", null)
            .show()
    }

    /**
     * 设备类型选择对话框（MQTT=type=1 / TCP=type=3）
     */
    private fun showTypeDialog() {
        val types = arrayOf("MQTT", "TCP")
        var checkedIndex = if (deviceType == "MQTT") 0 else 1

        AlertDialog.Builder(requireContext())
            .setTitle("设备类型设置")
            .setSingleChoiceItems(types, checkedIndex) { _, which ->
                checkedIndex = which
            }
            .setPositiveButton("确定") { _, _ ->
                deviceType = types[checkedIndex]
                val sp = requireContext().getSharedPreferences("bemfa_prefs", Context.MODE_PRIVATE)
                sp.edit().putString("device_type", deviceType).apply()
                Toast.makeText(context, "设备类型已设置为 $deviceType", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("取消", null)
            .show()
    }
}
