    @Composable
    private fun Config() {
        val prefs = remember { getSharedPreferences("settings", Context.MODE_PRIVATE) }
        var key by remember { mutableStateOf(prefs.getString("gemini_key", "").orEmpty()) }
        Text("لصق مفتاح Gemini هنا", fontSize = 22.sp)
        OutlinedTextField(key, { key = it }, Modifier.fillMaxWidth(),
            visualTransformation = PasswordVisualTransformation(), minLines = 2)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = {
                val clipboard = getSystemService(android.content.ClipboardManager::class.java)
                val text = clipboard.primaryClip?.getItemAt(0)?.coerceToText(this@MainActivity)?.toString()
                if (text.isNullOrBlank()) Ui.status = "الحافظة فارغة" else key = text.trim()
            }) { Text("لصق") }
            Button(onClick = {
                prefs.edit().putString("gemini_key", key.trim()).apply()
                Ui.status = "تم حفظ المفتاح"
            }) { Text("حفظ") }
        }
        Text(Ui.status)
    }
}