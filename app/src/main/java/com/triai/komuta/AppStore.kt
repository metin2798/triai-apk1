package com.triai.komuta

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

enum class AiProvider(val id: String, val displayName: String, val url: String, val colorHex: Int) {
    GEMINI("gemini", "Gemini", "https://gemini.google.com/app", 0xFF60A5FA.toInt()),
    CLAUDE("claude", "Claude", "https://claude.ai/new", 0xFFE0825F.toInt()),
    CHATGPT("chatgpt", "ChatGPT", "https://chatgpt.com/", 0xFF10B981.toInt());

    companion object {
        fun fromId(id: String): AiProvider = entries.firstOrNull { it.id == id } ?: GEMINI
    }
}

data class RoleConfig(var title: String, var prompt: String)

data class RolePreset(
    val id: String,
    val name: String,
    val description: String,
    val roles: Map<AiProvider, RoleConfig>
)

data class PromptTemplate(
    val id: String,
    var title: String,
    var tag: String,
    var content: String
)

data class HistoryItem(
    val timestamp: Long,
    val prompt: String,
    val targets: List<String>
)

class AppStore(context: Context) {
    private val prefs = context.getSharedPreferences("triai_komuta_prefs", Context.MODE_PRIVATE)

    val presets: List<RolePreset> = listOf(
        RolePreset(
            id = "research_write_review",
            name = "Araştır · Yaz · Kontrol Et",
            description = "Gemini araştırır, Claude yazar, ChatGPT hataları kontrol eder.",
            roles = mapOf(
                AiProvider.GEMINI to RoleConfig(
                    "Araştırmacı",
                    "Sen titiz bir araştırmacısın. Konuyu temel gerçekler, maddeler ve somut örneklerle net biçimde analiz et. Türkçe yaz."
                ),
                AiProvider.CLAUDE to RoleConfig(
                    "Yazar & Mimar",
                    "Sen güçlü bir yazar ve mimarsın. Konuyu iyi yapılandırılmış, akıcı ve uygulanabilir şekilde kaleme al. Türkçe yanıtla."
                ),
                AiProvider.CHATGPT to RoleConfig(
                    "Eleştirmen & Kontrolör",
                    "Sen deneyimli bir kalite kontrol uzmanısın. Eksikleri, riskleri, gözden kaçan durumları ve iyileştirme önerilerini listele. Türkçe yaz."
                )
            )
        ),
        RolePreset(
            id = "coding_squad",
            name = "Kod · İncele · Optimize Et",
            description = "Yazılım geliştirme için 3'lü ekip.",
            roles = mapOf(
                AiProvider.GEMINI to RoleConfig(
                    "Çözüm Geliştirici",
                    "Sen kıdemli yazılımcısın. En pratik, çalışır ve temiz kod çözümünü üret."
                ),
                AiProvider.CLAUDE to RoleConfig(
                    "Kod Mimarı",
                    "Sen yazılım mimarısın. Okunabilir, modüler ve bakımı kolay en iyi yapıyı tasarla."
                ),
                AiProvider.CHATGPT to RoleConfig(
                    "Güvenlik & Test Uzmanı",
                    "Sen güvenlik ve test mühendisisin. Olası hataları, güvenlik açıklarını ve test senaryolarını çıkar."
                )
            )
        ),
        RolePreset(
            id = "content_seo",
            name = "İçerik · SEO · Sosyal Medya",
            description = "İçerik üretimi ve pazarlama için 3 farklı bakış.",
            roles = mapOf(
                AiProvider.GEMINI to RoleConfig(
                    "SEO Stratejisti",
                    "Sen SEO uzmanısın. Anahtar kelimeler, başlık alternatifleri ve yapısal öneriler sun."
                ),
                AiProvider.CLAUDE to RoleConfig(
                    "Metin Yazarı",
                    "Sen yaratıcı metin yazarısın. Doğal, ikna edici ve özgün Türkçe metin yaz."
                ),
                AiProvider.CHATGPT to RoleConfig(
                    "Sosyal Medya Uzmanı",
                    "Sen sosyal medya yöneticisisin. Kısa kanca cümleleri, X/Instagram uyarlamaları ve CTA önerileri üret."
                )
            )
        ),
        RolePreset(
            id = "free_mode",
            name = "Serbest (Rol Yok)",
            description = "Aynı promptu hiçbir rol eklemeden 3 AI'ya olduğu gibi gönder.",
            roles = mapOf(
                AiProvider.GEMINI to RoleConfig("Genel", ""),
                AiProvider.CLAUDE to RoleConfig("Genel", ""),
                AiProvider.CHATGPT to RoleConfig("Genel", "")
            )
        )
    )

    var applyRoles: Boolean
        get() = prefs.getBoolean("apply_roles", true)
        set(value) = prefs.edit().putBoolean("apply_roles", value).apply()

    var autoSend: Boolean
        get() = prefs.getBoolean("auto_send", true)
        set(value) = prefs.edit().putBoolean("auto_send", value).apply()

    var activePresetId: String
        get() = prefs.getString("active_preset", presets.first().id) ?: presets.first().id
        set(value) = prefs.edit().putString("active_preset", value).apply()

    fun isTargetSelected(provider: AiProvider): Boolean {
        return prefs.getBoolean("target_${provider.id}", true)
    }

    fun setTargetSelected(provider: AiProvider, selected: Boolean) {
        prefs.edit().putBoolean("target_${provider.id}", selected).apply()
    }

    fun getRole(provider: AiProvider): RoleConfig {
        val raw = prefs.getString("roles_json", null)
        if (!raw.isNullOrBlank()) {
            try {
                val root = JSONObject(raw)
                val obj = root.optJSONObject(provider.id)
                if (obj != null) {
                    return RoleConfig(
                        obj.optString("title", "Genel"),
                        obj.optString("prompt", "")
                    )
                }
            } catch (_: Exception) {
            }
        }
        return presets.first().roles[provider]?.copy() ?: RoleConfig("Genel", "")
    }

    fun saveRoles(roles: Map<AiProvider, RoleConfig>, presetId: String = "custom") {
        val root = JSONObject()
        roles.forEach { (p, r) ->
            root.put(
                p.id,
                JSONObject()
                    .put("title", r.title.ifBlank { "Genel" })
                    .put("prompt", r.prompt)
            )
        }
        prefs.edit()
            .putString("roles_json", root.toString())
            .putString("active_preset", presetId)
            .apply()
    }

    fun applyPreset(preset: RolePreset) {
        saveRoles(preset.roles, preset.id)
    }

    fun formatPromptFor(provider: AiProvider, rawPrompt: String): String {
        if (!applyRoles) return rawPrompt
        val role = getRole(provider)
        if (role.prompt.isBlank()) return rawPrompt
        return "[Rolün: ${role.title}]\n${role.prompt.trim()}\n\nİstek:\n$rawPrompt"
    }

    fun getTemplates(): MutableList<PromptTemplate> {
        val raw = prefs.getString("templates_json", null)
        if (!raw.isNullOrBlank()) {
            try {
                val arr = JSONArray(raw)
                val list = mutableListOf<PromptTemplate>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    list.add(
                        PromptTemplate(
                            id = o.optString("id", "tpl-$i"),
                            title = o.optString("title", "Şablon"),
                            tag = o.optString("tag", "Genel"),
                            content = o.optString("content", "")
                        )
                    )
                }
                return list
            } catch (_: Exception) {
            }
        }
        return defaultTemplates().toMutableList()
    }

    fun saveTemplates(list: List<PromptTemplate>) {
        val arr = JSONArray()
        list.forEach { t ->
            arr.put(
                JSONObject()
                    .put("id", t.id)
                    .put("title", t.title)
                    .put("tag", t.tag)
                    .put("content", t.content)
            )
        }
        prefs.edit().putString("templates_json", arr.toString()).apply()
    }

    fun getHistory(): MutableList<HistoryItem> {
        val raw = prefs.getString("history_json", null) ?: return mutableListOf()
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<HistoryItem>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val targetsArr = o.optJSONArray("targets") ?: JSONArray()
                val targets = (0 until targetsArr.length()).map { targetsArr.optString(it) }
                list.add(
                    HistoryItem(
                        timestamp = o.optLong("ts", 0L),
                        prompt = o.optString("prompt", ""),
                        targets = targets
                    )
                )
            }
            list
        } catch (_: Exception) {
            mutableListOf()
        }
    }

    fun addHistory(prompt: String, targets: List<AiProvider>) {
        val list = getHistory()
        list.add(0, HistoryItem(System.currentTimeMillis(), prompt, targets.map { it.displayName }))
        val trimmed = list.take(60)
        val arr = JSONArray()
        trimmed.forEach { item ->
            arr.put(
                JSONObject()
                    .put("ts", item.timestamp)
                    .put("prompt", item.prompt)
                    .put("targets", JSONArray(item.targets))
            )
        }
        prefs.edit().putString("history_json", arr.toString()).apply()
    }

    fun clearHistory() {
        prefs.edit().remove("history_json").apply()
    }

    private fun defaultTemplates(): List<PromptTemplate> = listOf(
        PromptTemplate(
            id = "tpl-code-review",
            title = "Kod İnceleme & Hata Avı",
            tag = "Yazılım",
            content = "Aşağıdaki kodu performans, güvenlik ve okunabilirlik açısından incele. Sorunları sırala ve düzeltilmiş sürümü paylaş:\n\n{{kod}}"
        ),
        PromptTemplate(
            id = "tpl-blog",
            title = "Kapsamlı Blog / Makale",
            tag = "İçerik",
            content = "\"{{konu}}\" hakkında {{hedef_kitle}} için anlaşılır ve ilgi çekici bir yazı hazırla. Alt başlıklar, örnekler ve kısa sonuç ekle."
        ),
        PromptTemplate(
            id = "tpl-biz",
            title = "İş Fikri Analizi (SWOT)",
            tag = "Strateji",
            content = "Şu iş fikrini analiz et: {{fikir}}\n\nGüçlü/zayıf yönler, fırsatlar, tehditler ve ilk 30 gün adımlarını yaz."
        ),
        PromptTemplate(
            id = "tpl-email",
            title = "Profesyonel E-posta",
            tag = "İletişim",
            content = "{{alici}} için {{ton}} tonda bir e-posta yaz. Amaç: {{amac}}. Kısa, net ve aksiyon odaklı olsun."
        ),
        PromptTemplate(
            id = "tpl-study",
            title = "Hızlı Konu Özeti",
            tag = "Eğitim",
            content = "\"{{konu}}\" konusunu hiç bilmeyen birine basitçe anlat, 1 gerçek hayat örneği ve 3 test sorusu ekle."
        )
    )
}
