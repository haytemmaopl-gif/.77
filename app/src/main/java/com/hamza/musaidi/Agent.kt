package com.hamza.musaidi

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

val GEMINI_API_KEY = "لصق_المفتاح_هنا"

class Agent(private val s: AssistantService) {
    suspend fun run(command: String) {
        val key = GEMINI_API_KEY.trim()
        val model = "gemini-3.5-flash-lite"
        val noKey = key.isBlank() || key.startsWith("لصق")

        val match = Regex("^(افتح|إفتح|فتح|شغل|شغّل)\\s+(.+)$").find(command.trim())
        if (match != null) {
            val rest = match.groupValues[2]
            val simple = !rest.contains(" و")
            if (simple || noKey) {
                val name = rest.substringBefore(" و")
                if (!s.openApp(name)) return s.say("لم أجد التطبيق $name")
                return s.say(if (simple) "فتحت $name" else "فتحت $name، وباقي الأمر يحتاج مفتاح Gemini")
            }
        }
        if (noKey) return s.say("دون مفتاح أنفذ أوامر الفتح فقط، مثل: افتح يوتيوب")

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