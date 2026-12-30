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