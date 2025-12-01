package com.example.bemfacontrol.ui.mine

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.example.bemfacontrol.R

/**
 * “我的”页面：
 * - APP参数设置：进入 MineAppSetActivity
 * - APP更新：暂无功能
 */
class MineFragment : Fragment() {

    private lateinit var itemAppParams: LinearLayout
    private lateinit var itemAppUpdate: LinearLayout

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val view = inflater.inflate(R.layout.fragment_mine, container, false)

        itemAppParams = view.findViewById(R.id.itemAppParams)
        itemAppUpdate = view.findViewById(R.id.itemAppUpdate)

        // APP参数设置
        itemAppParams.setOnClickListener {
            val ctx = requireContext()
            val intent = Intent(ctx, MineAppSetActivity::class.java)
            startActivity(intent)
        }

        // APP更新：暂无功能
        itemAppUpdate.setOnClickListener {
            Toast.makeText(requireContext(), "APP更新：暂无功能", Toast.LENGTH_SHORT).show()
        }

        return view
    }
}
