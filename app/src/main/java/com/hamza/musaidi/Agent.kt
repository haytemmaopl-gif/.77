package com.hamza.musaidi

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

class Agent(private val s: AssistantService) {
    suspend fun run(command: String) {
        val prefs = s.getSharedPreferences("settings", Context.MODE_PRIVATE)
        val key = prefs.getString("key", "").orEmpty()
        val model = prefs.getString("model", "claude-haiku-5-5").orEmpty()
        if (key.isBlank()) return s.say("أضف مفتاح API من الإعدادات")
        val history = mutableListOf<String>()
        try {
            repeat(15) {
                Ui.status = "أفكر..."
                val prompt = "الأمر: $command\nالتطبيقات: ${s.apps().keys.joinToString("، ")}\n" +
                    "الخطوات السابقة:\n${history.joinToString("\n")}\nالشاشة الآن:\n${s.screenText()}"
                val r = AiClient.next(key, model, prompt)
                val action = r.optString("action")
                val target = r.optString("target")
                val reply = r.optString("say")
                if (action == "done") return s.say(reply.ifBlank { "تم" })
                if (action == "tap" && s.isRisky(target)) return s.say("هذه خطوة حساسة، أكملها بنفسك")
                if (reply.isNotBlank()) s.say(reply)
                val ok = when (action) {
                    "open_app" -> s.openApp(target)
                    "tap" -> s.tap(target)
                    "type" -> s.type(r.optString("text"))
                    "scroll" -> s.scroll(target)
                    "back" -> s.back()
                    "draw" -> s.draw(r.optString("shape"))
                    else -> false
                }
                history.add("$action $target ${r.optString("text")} ${r.optString("shape")} => ${if (ok) "نجح" else "فشل"}")
                delay(1800)
            }
            s.say("توقفت بعد خمس عشرة خطوة")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            s.say("حدث خطأ")
            Ui.status = e.message ?: "خطأ غير معروف"
        }
    }
}