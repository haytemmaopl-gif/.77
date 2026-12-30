package com.hamza.musaidi

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.graphics.PointF
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.Locale
import kotlin.coroutines.resume

object Ui {
    var service by mutableStateOf<AssistantService?>(null)
    var status by mutableStateOf("اضغط المايك وتكلم")
    val logs = mutableStateListOf<String>()

    fun log(message: String) {
        status = message
        logs.add(0, message)
        while (logs.size > 100) logs.removeAt(logs.lastIndex)
    }
}

fun norm(text: String): String = text.lowercase()
    .replace(Regex("[\u064B-\u0652]"), "")
    .replace(Regex("[أإآ]"), "ا")
    .replace('ة', 'ه')
    .replace('ى', 'ي')
    .trim()

class AssistantService : AccessibilityService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null
    private var tts: TextToSpeech? = null
    private val risky = listOf("ادفع", "الدفع", "شراء", "تأكيد", "إتمام", "حذف", "إرسال",
        "pay", "buy", "checkout", "order", "confirm", "delete", "send")
    private val aliases = mapOf(
        "يوتيوب" to "youtube", "واتساب" to "whatsapp", "فيسبوك" to "facebook",
        "انستغرام" to "instagram", "انستقرام" to "instagram", "تيليجرام" to "telegram",
        "تلغرام" to "telegram", "كروم" to "chrome", "طلبات" to "talabat",
        "تيكتوك" to "tiktok", "اعدادات" to "settings", "خرائط" to "maps")

    override fun onServiceConnected() {
        Ui.service = this
        Ui.log("خدمة التحكم مفعلة")
        tts = TextToSpeech(this) { code ->
            if (code != TextToSpeech.SUCCESS) {
                Ui.log("خطأ: تعذر تشغيل محرك النطق")
            } else {
                val result = tts?.setLanguage(Locale("ar", "SA")) ?: TextToSpeech.LANG_NOT_SUPPORTED
                if (result < TextToSpeech.LANG_AVAILABLE) Ui.log("خطأ: الصوت العربي غير متوفر في محرك النطق")
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() {
        job?.cancel()
        Ui.log("تمت مقاطعة الخدمة")
    }

    override fun onDestroy() {
        Ui.service = null
        Ui.log("توقفت خدمة التحكم")
        scope.cancel()
        tts?.shutdown()
        super.onDestroy()
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode != KeyEvent.KEYCODE_VOLUME_DOWN || job?.isActive != true) return false
        job?.cancel()
        say("تم الإيقاف")
        return true
    }

    fun say(text: String) {
        Ui.log(text)
        val result = tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "musaidi")
        if (result != TextToSpeech.SUCCESS) Ui.log("خطأ: تعذر نطق الرد")
    }

    fun run(command: String) {
        job?.cancel()
        Ui.log("الأمر: $command")
        job = scope.launch { Agent(this@AssistantService).run(command) }
    }

    private fun nodes(): List<AccessibilityNodeInfo> {
        val out = mutableListOf<AccessibilityNodeInfo>()
        fun walk(n: AccessibilityNodeInfo?) {
            if (n == null || out.size >= 400) return
            out.add(n)
            for (i in 0 until n.childCount) walk(n.getChild(i))
        }
        walk(rootInActiveWindow)
        return out
    }

    private fun label(n: AccessibilityNodeInfo) =
        if (n.isPassword) "" else (n.text ?: n.contentDescription)?.toString().orEmpty()

    fun screenText(): String = nodes().filter { it.isVisibleToUser }
        .mapNotNull { n ->
            val t = label(n).take(80)
            if (n.isEditable) "[حقل] $t" else t.ifBlank { null }
        }.distinct().take(80).joinToString("\n")

    fun apps(): Map<String, String> {
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return packageManager.queryIntentActivities(i, 0).associate {
            it.loadLabel(packageManager).toString() to it.activityInfo.packageName
        }
    }

    fun openApp(name: String): Boolean {
        fun key(s: String) = norm(s).replace(" ", "")
        val base = key(name.removePrefix("تطبيق "))
        val short = base.removePrefix("ال")
        val wanted = listOfNotNull(base, short, aliases[base], aliases[short]).filter { it.isNotBlank() }
        val all = apps().entries
        val pkg = wanted.firstNotNullOfOrNull { w -> all.firstOrNull { key(it.key) == w }?.value }
            ?: wanted.firstNotNullOfOrNull { w -> all.firstOrNull { key(it.key).contains(w) }?.value }
        val intent = pkg?.let { packageManager.getLaunchIntentForPackage(it) }
        if (intent == null) {
            Ui.log("خطأ: لم أجد التطبيق «$name»")
            return false
        }
        return try {
            startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            Ui.log("تم طلب فتح «$name»")
            true
        } catch (e: Exception) {
            Ui.log("خطأ في فتح التطبيق: ${e.message}")
            false
        }
    }

    fun isRisky(text: String) = risky.any { text.contains(it, true) }

    suspend fun tap(target: String): Boolean {
        if (target.isBlank()) return false
        val visible = nodes().filter { it.isVisibleToUser }
        val node = visible.firstOrNull { label(it).equals(target, true) }
            ?: visible.firstOrNull { label(it).contains(target, true) } ?: return false
        if (isRisky(label(node))) return false
        var n: AccessibilityNodeInfo? = node
        while (n != null && !n.isClickable) n = n.parent
        if (n?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true) return true
        val r = Rect()
        node.getBoundsInScreen(r)
        return gesture(listOf(PointF(r.exactCenterX(), r.exactCenterY())), 80)
    }

    fun type(text: String): Boolean {
        val fields = nodes().filter { it.isEditable && !it.isPassword && it.isVisibleToUser }
        val field = fields.firstOrNull { it.isFocused } ?: fields.firstOrNull() ?: return false
        val args = Bundle()
        args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        val ok = field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        if (ok && Build.VERSION.SDK_INT >= 30) {
            field.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
        }
        return ok
    }

    fun back() = performGlobalAction(GLOBAL_ACTION_BACK)

    suspend fun scroll(direction: String): Boolean {
        val m = resources.displayMetrics
        val x = m.widthPixels / 2f
        val low = PointF(x, m.heightPixels * 0.75f)
        val high = PointF(x, m.heightPixels * 0.3f)
        return gesture(if (direction == "up") listOf(high, low) else listOf(low, high), 350)
    }

    suspend fun draw(shape: String): Boolean {
        val m = resources.displayMetrics
        val strokes = Shapes.strokes(shape, m.widthPixels, m.heightPixels)
        return strokes.isNotEmpty() && strokes.all { gesture(it, 700) }
    }

    private suspend fun gesture(points: List<PointF>, ms: Long): Boolean =
        suspendCancellableCoroutine { cont ->
            val path = Path()
            path.moveTo(points[0].x, points[0].y)
            points.drop(1).forEach { path.lineTo(it.x, it.y) }
            val g = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0, ms)).build()
            val callback = object : GestureResultCallback() {
                override fun onCompleted(d: GestureDescription?) { if (cont.isActive) cont.resume(true) }
                override fun onCancelled(d: GestureDescription?) { if (cont.isActive) cont.resume(false) }
            }
            if (!dispatchGesture(g, callback, null)) cont.resume(false)
        }
}