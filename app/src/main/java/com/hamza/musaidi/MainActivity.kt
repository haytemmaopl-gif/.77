package com.hamza.musaidi

import android.Manifest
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    private var recognizer: SpeechRecognizer? = null
    private var heard by mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Surface(Modifier.fillMaxSize()) { App() }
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
            Ui.status = "خدمة التعرف على الصوت غير متوفرة"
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
            override fun onError(error: Int) { Ui.status = "لم أسمعك (رمز $error)" }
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
        Text("١. اسمح باستخدام المايك.\n٢. افتح إعدادات إمكانية الوصول، واختر «مساعدي» ثم فعّله.\n" +
            "٣. إن ظهر أنه إعداد مقيّد: افتح معلومات التطبيق، ثم قائمة النقاط الثلاث، ثم «السماح بالإعدادات المقيّدة».\n" +
            "تنبيه: تُرسَل نصوص الشاشة إلى النموذج، فلا تستخدمه على شاشات خاصة. زر خفض الصوت يوقف التنفيذ.")
        Button(onClick = { ask.launch(Manifest.permission.RECORD_AUDIO) }) { Text("منح صلاحية المايك") }
        Button(onClick = { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) { Text("إمكانية الوصول") }
        Button(onClick = {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
        }) { Text("معلومات التطبيق") }
        Text(if (Ui.service != null) "الخدمة مفعّلة ✓" else "الخدمة غير مفعّلة")
        Text(Ui.status)
    }

    @Composable
    private fun Assistant() {
        Button(onClick = {
            when {
                checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED ->
                    Ui.status = "امنح صلاحية المايك أولا"
                Ui.service == null -> Ui.status = "فعّل خدمة إمكانية الوصول أولا"
                else -> listen()
            }
        }, shape = CircleShape, modifier = Modifier.size(180.dp)) { Text("🎤", fontSize = 64.sp) }
        Text(heard, fontSize = 22.sp)
        Text(Ui.status)
    }

    @Composable
    private fun Config() {
        val prefs = remember { getSharedPreferences("settings", Context.MODE_PRIVATE) }
        var key by remember { mutableStateOf(prefs.getString("key", "").orEmpty()) }
        var model by remember { mutableStateOf(prefs.getString("model", "claude-haiku-5-5").orEmpty()) }
        OutlinedTextField(key, { key = it }, Modifier.fillMaxWidth(), label = { Text("مفتاح Anthropic API") },
            visualTransformation = PasswordVisualTransformation(), singleLine = true)
        OutlinedTextField(model, { model = it }, Modifier.fillMaxWidth(), label = { Text("اسم النموذج") }, singleLine = true)
        Button(onClick = {
            prefs.edit().putString("key", key.trim()).putString("model", model.trim()).apply()
            Ui.status = "تم الحفظ"
        }) { Text("حفظ") }
        Text(Ui.status)
    }
}