package com.example.bemfacontrol.data

import android.content.Context
import android.util.Log
import com.example.bemfacontrol.model.BemfaDevice
import org.json.JSONObject
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

object BemfaApi {

    private const val TAG = "BemfaApi"

    /** 从 SharedPreferences 取 openID 和 typeCode */
    private fun getUidAndType(context: Context): Pair<String, Int>? {
        val sp = context.getSharedPreferences("bemfa_prefs", Context.MODE_PRIVATE)
        val uid = sp.getString("open_id", "") ?: ""
        val typeStr = sp.getString("device_type", "MQTT") ?: "MQTT"
        val typeCode = if (typeStr == "MQTT") 1 else 3
        if (uid.isBlank()) return null
        return uid to typeCode
    }

    /**
     * 1. 获取所有主题信息：allTopic
     * 结果写入 BemfaDeviceManager
     */
    fun fetchAllTopics(context: Context, onFinish: ((Boolean, String?) -> Unit)? = null) {
        val pair = getUidAndType(context)
        if (pair == null) {
            onFinish?.invoke(false, "未设置密钥或设备类型")
            return
        }
        val (uid, typeCode) = pair

        Thread {
            try {
                val urlStr =
                    "https://apis.bemfa.com/vb/api/v2/allTopic?openID=$uid&type=$typeCode"
                val url = URL(urlStr)
                val conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "GET"
                conn.connectTimeout = 5000
                conn.readTimeout = 5000

                val code = conn.responseCode
                if (code != 200) {
                    onFinish?.invoke(false, "HTTP状态码：$code")
                    conn.disconnect()
                    return@Thread
                }

                val reader = BufferedReader(InputStreamReader(conn.inputStream))
                val sb = StringBuilder()
                var line: String? = reader.readLine()
                while (line != null) {
                    sb.append(line)
                    line = reader.readLine()
                }
                reader.close()
                conn.disconnect()

                val jsonStr = sb.toString()
                Log.d(TAG, "allTopic response = $jsonStr")

                val root = JSONObject(jsonStr)
                val resultCode = root.optInt("code", -1)
                if (resultCode != 0) {
                    val msg = root.optString("message", root.optString("msg", "未知错误"))
                    onFinish?.invoke(false, "接口错误：$msg")
                    return@Thread
                }

                // 有两种 data 结构：一种直接是数组，一种是 { data:[...] }
                val dataNode = root.opt("data")
                val dataArray = when (dataNode) {
                    is org.json.JSONArray -> dataNode
                    is JSONObject -> dataNode.optJSONArray("data")
                    else -> null
                } ?: run {
                    onFinish?.invoke(false, "data 为空")
                    return@Thread
                }

                val list = mutableListOf<BemfaDevice>()

                for (i in 0 until dataArray.length()) {
                    val obj = dataArray.getJSONObject(i)
                    val topic = obj.optString("topic", "")
                    if (topic.isBlank()) continue
                    val name = obj.optString("name", topic)
                    val online = obj.optBoolean("online", false)
                    val msg = obj.optString("msg", "")
                    val deviceType = obj.optString("deviceType", null)
                    val group = obj.optString("group", null)
                    val createTime = obj.optString("createTime", null)
                    val time = obj.optString("time", null)
                    val unix = obj.optLong("unix", 0L)

                    val dev = BemfaDevice(
                        topic = topic,
                        name = name,
                        online = online,
                        msg = msg,
                        deviceType = deviceType,
                        group = group,
                        createTime = createTime,
                        lastMsgTime = time,
                        lastMsgUnix = unix
                    )
                    dev.state = BemfaDeviceManager.computeStateFromMsg(online, msg)
                    list.add(dev)
                }

                BemfaDeviceManager.updateFromAllTopics(list)
                onFinish?.invoke(true, null)

            } catch (e: Exception) {
                e.printStackTrace()
                onFinish?.invoke(false, e.message)
            }
        }.start()
    }

    /**
     * 2. 获取单个主题历史消息（getmsg）
     * 默认获取 num=1，即最新一条
     */
    fun fetchLastMsg(
        context: Context,
        topic: String,
        num: Int = 1,
        onFinish: (Boolean, String?, String?, Long?) -> Unit
    ) {
        val pair = getUidAndType(context)
        if (pair == null) {
            onFinish(false, "未设置密钥或设备类型", null, null)
            return
        }
        val (uid, typeCode) = pair

        Thread {
            try {
                val urlStr =
                    "https://apis.bemfa.com/va/getmsg?uid=$uid&topic=$topic&type=$typeCode&num=$num"
                val url = URL(urlStr)
                val conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "GET"
                conn.connectTimeout = 5000
                conn.readTimeout = 5000

                val code = conn.responseCode
                if (code != 200) {
                    onFinish(false, "HTTP状态码：$code", null, null)
                    conn.disconnect()
                    return@Thread
                }

                val reader = BufferedReader(InputStreamReader(conn.inputStream))
                val sb = StringBuilder()
                var line: String? = reader.readLine()
                while (line != null) {
                    sb.append(line)
                    line = reader.readLine()
                }
                reader.close()
                conn.disconnect()

                val jsonStr = sb.toString()
                Log.d(TAG, "getmsg($topic) response = $jsonStr")

                val root = JSONObject(jsonStr)
                val resultCode = root.optInt("code", -1)
                if (resultCode != 0) {
                    val msg = root.optString("message", "接口错误")
                    onFinish(false, msg, null, null)
                    return@Thread
                }

                val dataArray = root.optJSONArray("data")
                if (dataArray == null || dataArray.length() == 0) {
                    onFinish(false, "没有历史消息", null, null)
                    return@Thread
                }

                val obj = dataArray.getJSONObject(0)
                val msg = obj.optString("msg", "")
                val time = obj.optString("time", null)
                val unix = obj.optLong("unix", 0L)

                onFinish(true, msg, time, unix)

            } catch (e: Exception) {
                e.printStackTrace()
                onFinish(false, e.message, null, null)
            }
        }.start()
    }

    /**
     * 3. 推送消息 postJsonMsg
     */
    fun postMsg(
        context: Context,
        topic: String,
        msg: String,
        onFinish: (Boolean, String?) -> Unit
    ) {
        val pair = getUidAndType(context)
        if (pair == null) {
            onFinish(false, "未设置密钥或设备类型")
            return
        }
        val (uid, typeCode) = pair

        Thread {
            try {
                val urlStr = "https://apis.bemfa.com/va/postJsonMsg"
                val url = URL(urlStr)
                val conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.connectTimeout = 5000
                conn.readTimeout = 5000
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")

                val json = JSONObject()
                json.put("uid", uid)
                json.put("topic", topic)
                json.put("type", typeCode)
                json.put("msg", msg)

                val writer = BufferedWriter(OutputStreamWriter(conn.outputStream))
                writer.write(json.toString())
                writer.flush()
                writer.close()

                val code = conn.responseCode
                if (code != 200) {
                    onFinish(false, "HTTP状态码：$code")
                    conn.disconnect()
                    return@Thread
                }

                val reader = BufferedReader(InputStreamReader(conn.inputStream))
                val sb = StringBuilder()
                var line: String? = reader.readLine()
                while (line != null) {
                    sb.append(line)
                    line = reader.readLine()
                }
                reader.close()
                conn.disconnect()

                val resp = JSONObject(sb.toString())
                val resultCode = resp.optInt("code", -1)
                val message = resp.optString("message", "未知")
                onFinish(resultCode == 0, message)

            } catch (e: Exception) {
                e.printStackTrace()
                onFinish(false, e.message)
            }
        }.start()
    }

    /**
     * 4. 修改主题昵称 modifyName
     */
    fun modifyName(
        context: Context,
        topic: String,
        newName: String,
        onFinish: (Boolean, String?) -> Unit
    ) {
        val pair = getUidAndType(context)
        if (pair == null) {
            onFinish(false, "未设置密钥或设备类型")
            return
        }
        val (uid, typeCode) = pair

        Thread {
            try {
                val urlStr = "https://apis.bemfa.com/va/modifyName"
                val url = URL(urlStr)
                val conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.connectTimeout = 5000
                conn.readTimeout = 5000
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")

                val json = JSONObject()
                json.put("uid", uid)
                json.put("topic", topic)
                json.put("type", typeCode)
                json.put("name", newName)

                val writer = BufferedWriter(OutputStreamWriter(conn.outputStream))
                writer.write(json.toString())
                writer.flush()
                writer.close()

                val code = conn.responseCode
                if (code != 200) {
                    onFinish(false, "HTTP状态码：$code")
                    conn.disconnect()
                    return@Thread
                }

                val reader = BufferedReader(InputStreamReader(conn.inputStream))
                val sb = StringBuilder()
                var line: String? = reader.readLine()
                while (line != null) {
                    sb.append(line)
                    line = reader.readLine()
                }
                reader.close()
                conn.disconnect()

                val resp = JSONObject(sb.toString())
                val resultCode = resp.optInt("code", -1)
                val message = resp.optString("message", "未知")
                onFinish(resultCode == 0, message)

            } catch (e: Exception) {
                e.printStackTrace()
                onFinish(false, e.message)
            }
        }.start()
    }
    /**
     * 同步删除云端设备主题：
     * POST https://pro.bemfa.com/v1/deleteTopic
     *
     * @return Pair<成功与否, 错误信息(可空)>
     */
    fun deleteTopicSync(
        context: Context,
        uid: String,
        topic: String,
        typeCode: Int
    ): Pair<Boolean, String?> {
        return try {
            val url = URL("https://pro.bemfa.com/v1/deleteTopic")
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.connectTimeout = 5000
            conn.readTimeout = 5000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")

            val bodyJson = JSONObject().apply {
                put("uid", uid)
                put("topic", topic)
                put("type", typeCode)
            }

            val writer = BufferedWriter(OutputStreamWriter(conn.outputStream, "UTF-8"))
            writer.write(bodyJson.toString())
            writer.flush()
            writer.close()

            val code = conn.responseCode
            if (code != 200) {
                conn.disconnect()
                return Pair(false, "HTTP 状态码：$code")
            }

            val reader = BufferedReader(InputStreamReader(conn.inputStream))
            val sb = StringBuilder()
            var line: String? = reader.readLine()
            while (line != null) {
                sb.append(line)
                line = reader.readLine()
            }
            reader.close()
            conn.disconnect()

            val json = JSONObject(sb.toString())
            val resultCode = json.optInt("code", -1)
            val msg = json.optString("message", "未知错误")
            if (resultCode == 0) {
                Pair(true, null)
            } else {
                Pair(false, "接口错误：code=$resultCode, $msg")
            }
        } catch (e: Exception) {
            e.printStackTrace()
            Pair(false, "异常：${e.message}")
        }
    }
}
