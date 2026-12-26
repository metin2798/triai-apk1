package com.triai.komuta

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var store: AppStore
    private lateinit var webViewsContainer: LinearLayout
    private lateinit var progressBar: ProgressBar
    private lateinit var promptInput: EditText
    private lateinit var sendBtn: Button
    private lateinit var splitToggleBtn: Button
    private lateinit var roleToggleBtn: Button

    private val webViews = mutableMapOf<AiProvider, WebView>()
    private val tabButtons = mutableMapOf<AiProvider, Button>()
    private val targetChips = mutableMapOf<AiProvider, CheckBox>()

    private var activeProvider: AiProvider = AiProvider.GEMINI
    private var splitMode: Boolean = false
    private var filePathCallback: ValueCallback<Array<Uri>>? = null

    private val fileChooserLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val callback = filePathCallback ?: return@registerForActivityResult
            val uris = WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
            callback.onReceiveValue(uris)
            filePathCallback = null
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        store = AppStore(this)

        bindViews()
        setupInsets()
        setupWebViews()
        setupControls()
        setupBackNavigation()
        updateLayoutMode()
        updateRoleToggleUi()
        updateSendButtonText()
    }

    private fun bindViews() {
        webViewsContainer = findViewById(R.id.webViewsContainer)
        progressBar = findViewById(R.id.progressBar)
        promptInput = findViewById(R.id.promptInput)
        sendBtn = findViewById(R.id.sendBtn)
        splitToggleBtn = findViewById(R.id.splitToggleBtn)
        roleToggleBtn = findViewById(R.id.roleToggleBtn)

        tabButtons[AiProvider.GEMINI] = findViewById(R.id.tabGemini)
        tabButtons[AiProvider.CLAUDE] = findViewById(R.id.tabClaude)
        tabButtons[AiProvider.CHATGPT] = findViewById(R.id.tabChatGpt)

        targetChips[AiProvider.GEMINI] = findViewById(R.id.chipGemini)
        targetChips[AiProvider.CLAUDE] = findViewById(R.id.chipClaude)
        targetChips[AiProvider.CHATGPT] = findViewById(R.id.chipChatGpt)
    }

    private fun setupInsets() {
        val root = findViewById<View>(R.id.rootLayout)
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            v.updatePadding(
                left = bars.left,
                top = bars.top,
                right = bars.right,
                bottom = maxOf(bars.bottom, ime.bottom)
            )
            insets
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebViews() {
        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)

        AiProvider.entries.forEach { provider ->
            val wv = WebView(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    0,
                    1f
                )
                setBackgroundColor(0xFF0B0F17.toInt())

                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.databaseEnabled = true
                settings.cacheMode = WebSettings.LOAD_DEFAULT
                settings.useWideViewPort = true
                settings.loadWithOverviewMode = true
                settings.builtInZoomControls = true
                settings.displayZoomControls = false
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                settings.mediaPlaybackRequiresUserGesture = false

                // Remove the generic '; wv' marker so mobile sites render properly
                val baseUa = settings.userAgentString ?: ""
                settings.userAgentString = baseUa.replace("; wv", "")

                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        val url = request?.url ?: return false
                        val scheme = url.scheme?.lowercase(Locale.ROOT) ?: ""
                        return if (scheme == "http" || scheme == "https") {
                            false
                        } else {
                            try {
                                startActivity(Intent(Intent.ACTION_VIEW, url))
                            } catch (_: Exception) {
                            }
                            true
                        }
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        CookieManager.getInstance().flush()
                        if (provider == activeProvider) {
                            progressBar.visibility = View.GONE
                        }
                    }
                }

                webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                        if (provider == activeProvider && !splitMode) {
                            progressBar.visibility = if (newProgress < 100) View.VISIBLE else View.GONE
                            progressBar.progress = newProgress
                        }
                    }

                    override fun onShowFileChooser(
                        webView: WebView?,
                        callback: ValueCallback<Array<Uri>>?,
                        params: FileChooserParams?
                    ): Boolean {
                        filePathCallback?.onReceiveValue(null)
                        filePathCallback = callback
                        return try {
                            val intent = params?.createIntent() ?: return false
                            fileChooserLauncher.launch(intent)
                            true
                        } catch (_: Exception) {
                            filePathCallback = null
                            false
                        }
                    }
                }
            }

            cookieManager.setAcceptThirdPartyCookies(wv, true)
            webViews[provider] = wv
            webViewsContainer.addView(wv)
            wv.loadUrl(provider.url)
        }
    }

    private fun setupControls() {
        tabButtons.forEach { (provider, btn) ->
            btn.setOnClickListener {
                activeProvider = provider
                splitMode = false
                updateLayoutMode()
            }
        }

        splitToggleBtn.setOnClickListener {
            splitMode = !splitMode
            updateLayoutMode()
        }

        findViewById<Button>(R.id.reloadBtn).setOnClickListener {
            if (splitMode) {
                webViews.values.forEach { it.reload() }
            } else {
                webViews[activeProvider]?.reload()
            }
            toast("Sayfa yenileniyor...")
        }

        findViewById<Button>(R.id.rolesBtn).setOnClickListener { showRolesDialog() }
        findViewById<Button>(R.id.templatesBtn).setOnClickListener { showTemplatesDialog() }
        findViewById<Button>(R.id.compareBtn).setOnClickListener { compareLatestResponses() }
        findViewById<Button>(R.id.historyBtn).setOnClickListener { showHistoryDialog() }

        roleToggleBtn.setOnClickListener {
            store.applyRoles = !store.applyRoles
            updateRoleToggleUi()
            toast(if (store.applyRoles) "Roller aktif" else "Roller kapalı")
        }

        targetChips.forEach { (provider, cb) ->
            cb.isChecked = store.isTargetSelected(provider)
            cb.setOnCheckedChangeListener { _, checked ->
                store.setTargetSelected(provider, checked)
                updateSendButtonText()
            }
        }

        sendBtn.setOnClickListener { broadcastPrompt() }
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val activeWv = webViews[activeProvider]
                if (!splitMode && activeWv != null && activeWv.canGoBack()) {
                    activeWv.goBack()
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
    }

    private fun updateLayoutMode() {
        AiProvider.entries.forEach { provider ->
            val wv = webViews[provider] ?: return@forEach
            val params = wv.layoutParams as LinearLayout.LayoutParams
            if (splitMode) {
                wv.visibility = View.VISIBLE
                params.weight = 1f
                params.bottomMargin = if (provider != AiProvider.CHATGPT) 4 else 0
            } else {
                wv.visibility = if (provider == activeProvider) View.VISIBLE else View.GONE
                params.weight = 1f
                params.bottomMargin = 0
            }
            wv.layoutParams = params

            val tab = tabButtons[provider] ?: return@forEach
            val isSelected = !splitMode && provider == activeProvider
            tab.setBackgroundResource(if (isSelected) R.drawable.bg_chip_selected else R.drawable.bg_chip)
            tab.setTextColor(if (isSelected) provider.colorHex else 0xFFB6C2D6.toInt())
        }

        splitToggleBtn.setBackgroundResource(if (splitMode) R.drawable.bg_chip_selected else R.drawable.bg_btn_ghost)
        splitToggleBtn.text = if (splitMode) "Tek Görünüm" else "3'lü Böl"
    }

    private fun updateRoleToggleUi() {
        roleToggleBtn.setBackgroundResource(
            if (store.applyRoles) R.drawable.bg_chip_selected else R.drawable.bg_btn_ghost
        )
        roleToggleBtn.text = if (store.applyRoles) "Rol: Açık" else "Rol: Kapalı"
    }

    private fun selectedTargets(): List<AiProvider> {
        return AiProvider.entries.filter { targetChips[it]?.isChecked == true }
    }

    private fun updateSendButtonText() {
        val count = selectedTargets().size
        sendBtn.isEnabled = count > 0
        sendBtn.text = when (count) {
            0 -> "AI Seç"
            1 -> "${selectedTargets().first().displayName}'a Gönder"
            else -> "$count AI'ya Gönder"
        }
    }

    private fun broadcastPrompt() {
        val raw = promptInput.text.toString().trim()
        if (raw.isEmpty()) {
            toast("Önce bir prompt yaz.")
            return
        }
        val targets = selectedTargets()
        if (targets.isEmpty()) {
            toast("En az bir AI seç.")
            return
        }

        store.addHistory(raw, targets)
        val failures = mutableListOf<String>()
        var remaining = targets.size

        targets.forEach { provider ->
            val wv = webViews[provider]
            if (wv == null) {
                failures.add(provider.displayName)
                remaining--
                return@forEach
            }
            val prepared = store.formatPromptFor(provider, raw)
            val js = JsBridge.buildInjectPromptJs(provider, prepared, store.autoSend)
            wv.evaluateJavascript(js) { rawResult ->
                try {
                    val decoded = decodeEvaluateJsResult(rawResult)
                    val json = JSONObject(decoded)
                    if (!json.optBoolean("ok", false)) {
                        failures.add(provider.displayName)
                    }
                } catch (_: Exception) {
                }
                remaining--
                if (remaining <= 0) {
                    runOnUiThread {
                        if (failures.isEmpty()) {
                            toast("${targets.size} AI'ya prompt gönderildi!")
                        } else {
                            toast("Gönderilemedi: ${failures.joinToString(", ")} (giriş yapıp tekrar dene)")
                        }
                    }
                }
            }
        }

        promptInput.setText("")
    }

    private fun decodeEvaluateJsResult(raw: String?): String {
        if (raw == null || raw == "null") return "{}"
        return try {
            org.json.JSONTokener(raw).nextValue().toString()
        } catch (_: Exception) {
            raw
        }
    }

    // -----------------------------------------------------------------------
    // Roles Dialog (with 4 preset teams + custom editors)
    // -----------------------------------------------------------------------
    private fun showRolesDialog() {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 20, 36, 12)
        }

        val presetTitle = TextView(this).apply {
            text = "Hazır Rol Takımları"
            setTextColor(0xFFE8EDF6.toInt())
            textSize = 14f
            setPadding(0, 0, 0, 10)
        }
        container.addView(presetTitle)

        val titleInputs = mutableMapOf<AiProvider, EditText>()
        val promptInputs = mutableMapOf<AiProvider, EditText>()

        store.presets.forEach { preset ->
            val btn = Button(this).apply {
                text = preset.name
                isAllCaps = false
                setTextColor(0xFFE8EDF6.toInt())
                setBackgroundResource(
                    if (store.activePresetId == preset.id) R.drawable.bg_chip_selected else R.drawable.bg_btn_ghost
                )
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = 8 }
                setOnClickListener {
                    store.applyPreset(preset)
                    AiProvider.entries.forEach { p ->
                        val r = preset.roles[p]
                        titleInputs[p]?.setText(r?.title ?: "")
                        promptInputs[p]?.setText(r?.prompt ?: "")
                    }
                    toast("Takım seçildi: ${preset.name}")
                }
            }
            container.addView(btn)
        }

        AiProvider.entries.forEach { provider ->
            val current = store.getRole(provider)
            val header = TextView(this).apply {
                text = "\n${provider.displayName} Rolü"
                setTextColor(provider.colorHex)
                textSize = 14f
                setPadding(0, 10, 0, 4)
            }
            val tIn = EditText(this).apply {
                hint = "Rol adı (ör: Araştırmacı)"
                setText(current.title)
                setTextColor(0xFFE8EDF6.toInt())
                setHintTextColor(0xFF7B8BA3.toInt())
                setBackgroundResource(R.drawable.bg_input)
                setPadding(24, 18, 24, 18)
            }
            val pIn = EditText(this).apply {
                hint = "Bu AI için talimat..."
                setText(current.prompt)
                minLines = 2
                maxLines = 4
                setTextColor(0xFFE8EDF6.toInt())
                setHintTextColor(0xFF7B8BA3.toInt())
                setBackgroundResource(R.drawable.bg_input)
                setPadding(24, 18, 24, 18)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = 8 }
            }
            titleInputs[provider] = tIn
            promptInputs[provider] = pIn
            container.addView(header)
            container.addView(tIn)
            container.addView(pIn)
        }

        val autoSendCb = CheckBox(this).apply {
            text = "Yazdıktan sonra otomatik Gönder'e bas"
            isChecked = store.autoSend
            setTextColor(0xFFE8EDF6.toInt())
            setPadding(0, 16, 0, 0)
        }
        container.addView(autoSendCb)

        val scroll = ScrollView(this).apply { addView(container) }
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Yapay Zeka Rolleri")
            .setView(scroll)
            .setNegativeButton("İptal", null)
            .setPositiveButton("Kaydet") { _, _ ->
                val map = mutableMapOf<AiProvider, RoleConfig>()
                AiProvider.entries.forEach { p ->
                    map[p] = RoleConfig(
                        titleInputs[p]?.text?.toString()?.trim().orEmpty().ifBlank { "Genel" },
                        promptInputs[p]?.text?.toString()?.trim().orEmpty()
                    )
                }
                store.saveRoles(map)
                store.autoSend = autoSendCb.isChecked
                toast("Roller kaydedildi!")
            }
            .show()
    }

    // -----------------------------------------------------------------------
    // Templates Dialog (list, fill placeholders, add new, delete)
    // -----------------------------------------------------------------------
    private fun showTemplatesDialog() {
        val templates = store.getTemplates()
        val labels = templates.map { "${it.title}  [${it.tag}]" }.toTypedArray()

        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Hazır Prompt Şablonları")
            .setItems(labels) { _, which ->
                useTemplate(templates[which])
            }
            .setNeutralButton("+ Yeni Şablon") { _, _ ->
                showNewTemplateDialog()
            }
            .setNegativeButton("Kapat", null)
            .show()
    }

    private fun useTemplate(tpl: PromptTemplate) {
        val regex = Regex("\\{\\{\\s*([^}]+?)\\s*\\}\\}")
        val vars = regex.findAll(tpl.content).map { it.groupValues[1] }.distinct().toList()
        if (vars.isEmpty()) {
            promptInput.setText(tpl.content)
            promptInput.setSelection(promptInput.text.length)
            return
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 20, 36, 12)
        }
        val fields = mutableMapOf<String, EditText>()
        vars.forEach { v ->
            val lbl = TextView(this).apply {
                text = v
                setTextColor(0xFFE8EDF6.toInt())
                setPadding(0, 10, 0, 4)
            }
            val inp = EditText(this).apply {
                hint = "$v değerini yaz..."
                setTextColor(0xFFE8EDF6.toInt())
                setHintTextColor(0xFF7B8BA3.toInt())
                setBackgroundResource(R.drawable.bg_input)
                setPadding(24, 16, 24, 16)
            }
            fields[v] = inp
            container.addView(lbl)
            container.addView(inp)
        }

        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle(tpl.title)
            .setView(ScrollView(this).apply { addView(container) })
            .setNegativeButton("İptal", null)
            .setPositiveButton("Kutuya Aktar") { _, _ ->
                var filled = tpl.content
                vars.forEach { v ->
                    val valStr = fields[v]?.text?.toString()?.trim().orEmpty().ifBlank { "{{$v}}" }
                    val esc = Regex.escape(v)
                    filled = filled.replace(
                        Regex("\\{\\{\\s*$esc\\s*\\}\\}"),
                        Regex.escapeReplacement(valStr)
                    )
                }
                promptInput.setText(filled)
                promptInput.setSelection(promptInput.text.length)
            }
            .setNeutralButton("Sil") { _, _ ->
                val list = store.getTemplates().filterNot { it.id == tpl.id }
                store.saveTemplates(list)
                toast("Şablon silindi.")
            }
            .show()
    }

    private fun showNewTemplateDialog() {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 20, 36, 12)
        }
        val titleIn = EditText(this).apply {
            hint = "Başlık (ör: Ürün Tanıtımı)"
            setTextColor(0xFFE8EDF6.toInt())
            setHintTextColor(0xFF7B8BA3.toInt())
            setBackgroundResource(R.drawable.bg_input)
            setPadding(24, 16, 24, 16)
        }
        val tagIn = EditText(this).apply {
            hint = "Kategori (ör: Pazarlama)"
            setTextColor(0xFFE8EDF6.toInt())
            setHintTextColor(0xFF7B8BA3.toInt())
            setBackgroundResource(R.drawable.bg_input)
            setPadding(24, 16, 24, 16)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 10 }
        }
        val contentIn = EditText(this).apply {
            hint = "Metin (değişken için {{konu}} yaz)"
            minLines = 4
            gravity = Gravity.TOP
            setTextColor(0xFFE8EDF6.toInt())
            setHintTextColor(0xFF7B8BA3.toInt())
            setBackgroundResource(R.drawable.bg_input)
            setPadding(24, 16, 24, 16)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 10 }
        }
        container.addView(titleIn)
        container.addView(tagIn)
        container.addView(contentIn)

        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Yeni Şablon Oluştur")
            .setView(container)
            .setNegativeButton("İptal", null)
            .setPositiveButton("Kaydet") { _, _ ->
                val title = titleIn.text.toString().trim()
                val content = contentIn.text.toString().trim()
                if (title.isEmpty() || content.isEmpty()) {
                    toast("Başlık ve metin boş olamaz.")
                    return@setPositiveButton
                }
                val list = store.getTemplates()
                list.add(
                    0,
                    PromptTemplate(
                        id = "tpl-${System.currentTimeMillis()}",
                        title = title,
                        tag = tagIn.text.toString().trim().ifBlank { "Genel" },
                        content = content
                    )
                )
                store.saveTemplates(list)
                toast("Şablon kaydedildi!")
            }
            .show()
    }

    // -----------------------------------------------------------------------
    // Side-by-side / Combined Response Comparison Dialog
    // -----------------------------------------------------------------------
    private fun compareLatestResponses() {
        val results = mutableMapOf<AiProvider, String>()
        var remaining = AiProvider.entries.size

        AiProvider.entries.forEach { provider ->
            val wv = webViews[provider]
            if (wv == null) {
                remaining--
                return@forEach
            }
            wv.evaluateJavascript(JsBridge.buildReadLatestResponseJs(provider)) { raw ->
                try {
                    val decoded = decodeEvaluateJsResult(raw)
                    val obj = JSONObject(decoded)
                    if (obj.optBoolean("ok", false)) {
                        val txt = obj.optString("text", "").trim()
                        if (txt.isNotEmpty()) results[provider] = txt
                    }
                } catch (_: Exception) {
                }
                remaining--
                if (remaining <= 0) {
                    runOnUiThread { showCompareDialog(results) }
                }
            }
        }
    }

    private fun showCompareDialog(results: Map<AiProvider, String>) {
        if (results.isEmpty()) {
            toast("Henüz okunabilir bir AI cevabı bulunamadı. İstersen '3'lü Böl' ile yan yana görebilirsin.")
            return
        }

        val combined = buildString {
            AiProvider.entries.forEach { p ->
                val txt = results[p] ?: return@forEach
                append("=== ${p.displayName} (${store.getRole(p).title}) ===\n")
                append(txt)
                append("\n\n")
            }
        }.trim()

        val textView = TextView(this).apply {
            text = combined
            setTextColor(0xFFE8EDF6.toInt())
            textSize = 13f
            setTextIsSelectable(true)
            setPadding(36, 24, 36, 24)
        }

        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Cevapları Karşılaştır (${results.size}/3)")
            .setView(ScrollView(this).apply { addView(textView) })
            .setNegativeButton("Kapat", null)
            .setNeutralButton("Kopyala") { _, _ ->
                copyToClipboard(combined)
                toast("3 AI cevabı kopyalandı!")
            }
            .setPositiveButton("Sentezle Promptu") { _, _ ->
                promptInput.setText(
                    "Aşağıdaki AI cevaplarını karşılaştır, en güçlü yanlarını birleştir ve en iyi tek sonucu üret:\n\n$combined"
                )
                promptInput.setSelection(promptInput.text.length)
            }
            .show()
    }

    // -----------------------------------------------------------------------
    // History Dialog
    // -----------------------------------------------------------------------
    private fun showHistoryDialog() {
        val history = store.getHistory()
        if (history.isEmpty()) {
            toast("Henüz kayıtlı geçmiş yok.")
            return
        }
        val fmt = SimpleDateFormat("dd.MM HH:mm", Locale.getDefault())
        val labels = history.map { item ->
            val shortPrompt = if (item.prompt.length > 60) item.prompt.take(60) + "…" else item.prompt
            "[${fmt.format(Date(item.timestamp))}] $shortPrompt\n→ ${item.targets.joinToString(", ")}"
        }.toTypedArray()

        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Son Gönderimler")
            .setItems(labels) { _, which ->
                promptInput.setText(history[which].prompt)
                promptInput.setSelection(promptInput.text.length)
            }
            .setNeutralButton("Temizle") { _, _ ->
                store.clearHistory()
                toast("Geçmiş temizlendi.")
            }
            .setNegativeButton("Kapat", null)
            .show()
    }

    private fun copyToClipboard(text: String) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("TriAI", text))
    }

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    override fun onPause() {
        super.onPause()
        CookieManager.getInstance().flush()
    }

    override fun onDestroy() {
        webViews.values.forEach { it.destroy() }
        webViews.clear()
        super.onDestroy()
    }
}
