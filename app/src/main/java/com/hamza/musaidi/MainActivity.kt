package com.hamza.musaidi

import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val logLines = mutableStateListOf<String>()

class MainActivity : ComponentActivity() {
    private var recognizer: SpeechRecognizer? = null
    private var heard by mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme()) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Surface(Modifier.fillMaxSize(), color = Color.White, contentColor = Color.Black) { App() }
                }
            }
        }
    }

    override fun onDestroy() {
        recognizer?.destroy()
        super.onDestroy()
    }

    private fun listen() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            Ui.status = "خطأ: خدمة التعرف على الصوت غير متوفرة"
            return
        }
        recognizer?.destroy()
        val r = SpeechRecognizer.createSpeechRecognizer(this)
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            private fun first(b: Bundle?) =
                b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
            override fun onResults(results: Bundle?) {
                heard = first(results)
                if (heard.isNotBlank()) Ui.service?.run(heard)
            }
            override fun onPartialResults(partialResults: Bundle?) { heard = first(partialResults) }
            override fun onError(error: Int) { Ui.status = "خطأ: لم أسمعك (رمز $error)" }
            override fun onReadyForSpeech(params: Bundle?) { Ui.status = "أستمع..." }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        r.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-SA")
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true))
    }

    @Composable
    private fun App() {
        var page by remember { mutableStateOf("setup") }
        LaunchedEffect(Unit) {
            snapshotFlow { Ui.status }.collect {
                logLines.add(0, it)
                if (logLines.size > 50) logLines.removeAt(logLines.lastIndex)
            }
        }
        Column(Modifier.safeDrawingPadding().padding(20.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Row {
                TextButton(onClick = { page = "setup" }) { Text("التفعيل") }
                TextButton(onClick = { page = "main" }) { Text("المساعد") }
                TextButton(onClick = { page = "settings" }) { Text("الإعدادات") }
            }
            when (page) {
                "setup" -> Setup()
                "settings" -> Config()
                else -> Assistant()
            }
        }
    }

    @Composable
    private fun Setup() {
        val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            Ui.status = if (it) "تم منح المايك" else "المايك مرفوض"
        }
        Text("١. اسمح باستخدام المايك.\n٢. فعّل «مساعدي» من إمكانية الوصول.\n" +
            "٣. إن ظهر أنه إعداد مقيّد، فاسمح به من معلومات التطبيق.")
        Button(onClick = { ask.launch(Manifest.permission.RECORD_AUDIO) }) { Text("منح صلاحية المايك") }
        Button(onClick = { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) { Text("إمكانية الوصول") }
        Button(onClick = {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
        }) { Text("معلومات التطبيق") }
        Text(if (Ui.service != null) "خدمة التحكم مفعلة ✓" else "خدمة التحكم غير مفعلة")
    }

    @Composable
    private fun Assistant() {
        val scope = rememberCoroutineScope()
        Button(onClick = {
            when {
                checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED ->
                    Ui.status = "امنح صلاحية المايك أولا"
                Ui.service == null -> Ui.status = "فعّل خدمة إمكانية الوصول أولا"
                else -> listen()
            }
        }, shape = CircleShape, modifier = Modifier.size(160.dp)) { Text("🎤", fontSize = 56.sp) }
        Text(heard, fontSize = 22.sp)
        Button(onClick = {
            Ui.service?.say("الصوت يعمل") ?: run { Ui.status = "فعّل الخدمة أولا" }
        }) { Text("جرب الصوت") }
        Button(onClick = {
            val s = Ui.service
            Ui.status = when {
                s == null -> "فعّل الخدمة أولا"
                s.openApp("youtube") -> "تم طلب فتح يوتيوب"
                else -> "خطأ: لم أجد يوتيوب"
            }
        }) { Text("جرب التحكم") }
        Button(onClick = {
            val s = Ui.service
            if (s == null) Ui.status = "فعّل الخدمة أولا" else scope.launch {
                Ui.status = "افتح لوحة رسم خلال 8 ثوان"
                delay(8000)
                Ui.status = if (s.draw("heart")) "تم رسم القلب" else "خطأ: فشل الرسم"
            }
        }) { Text("جرب الرسم") }
        Text("السجل:", fontSize = 20.sp)
        Surface(Modifier.fillMaxWidth(), color = Color(0xFFEEEEEE), contentColor = Color.Black) {
            Column(Modifier.padding(12.dp)) { logLines.forEach { Text(it) } }
        }
    }

    @Composable
    private fun Config() {
        val prefs = remember { getSharedPreferences("settings", Context.MODE_PRIVATE) }
        var key by remember { mutableStateOf(prefs.getString("gemini_key", "").orEmpty()) }
        val scope = rememberCoroutineScope()
        Text("لصق مفتاح Gemini هنا", fontSize = 22.sp)
        OutlinedTextField(key, { key = it }, Modifier.fillMaxWidth(),
            visualTransformation = PasswordVisualTransformation(), minLines = 2)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = {
                val clipboard = getSystemService(ClipboardManager::class.java)
                val text = clipboard.primaryClip?.getItemAt(0)?.coerceToText(this@MainActivity)?.toString()
                if (text.isNullOrBlank()) Ui.status = "الحافظة فارغة" else key = text.trim()
            }) { Text("لصق") }
            Button(onClick = {
                prefs.edit().putString("gemini_key", key.trim()).apply()
                Ui.status = "تم حفظ المفتاح"
            }) { Text("حفظ") }
        }
        Button(onClick = {
            scope.launch {
                Ui.status = "أجرب الربط..."
                try {
                    AiClient.next(key.trim(), "gemini-3.5-flash-lite", "أعد {\"action\":\"done\"}")
                    Ui.status = "متصل ✓"
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Ui.status = "خطأ: ${e.message}"
                }
            }
        }) { Text("جرب الربط") }
        Text(Ui.status)
    }
}