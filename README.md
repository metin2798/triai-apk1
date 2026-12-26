# TriAI Komuta Merkezi — Android APK Projesi

Bilgisayarın kapalıyken bile **Android telefonunda tek başına** çalışan yerel Kotlin uygulamasının kaynak kodudur.

## İçindeki Özellikler
- **3 AI Tek Uygulamada:** Gemini, Claude ve ChatGPT sekmeleri aynı anda bellekte açık kalır; her birine ayrı ayrı giriş yapabilirsin (çerezler/oturumlar kalıcı olarak saklanır).
- **Tek Prompt → 3 AI'ya Aynı Anda Gönderim:** Alt kısımdan istediğin AI'ları işaretle, tek prompt yazıp **3 AI'ya Gönder** butonuna bas.
- **3'lü Bölünmüş Ekran:** **3'lü Böl** butonuyla 3 yapay zekayı alt alta aynı anda gör.
- **Her AI'ya Ayrı Rol / Talimat:** Hazır takımlar (`Araştır · Yaz · Kontrol Et`, `Kod · İncele · Optimize Et`, `İçerik · SEO · Sosyal Medya`, `Serbest`) + özel rol düzenleme.
- **Hazır Prompt Şablonları:** Arama, yeni şablon ekleme, silme ve `{{konu}}` değişken doldurma.
- **Karşılaştır & Sentezle:** 3 AI'nın son cevabını tek ekranda topla, kopyala veya sentez promptu oluştur.
- **Sohbet Geçmişi & Dosya Yükleme:** Son gönderimlere hızlı erişim ve görsel/dosya seçici desteği.

## En Kolay APK Alma Yöntemi (GitHub Actions — Ücretsiz, 2 Dakika)

Bilgisayarına Android Studio veya Java kurmana gerek kalmadan doğrudan `.apk` dosyasını oluşturabilirsin:

1. [github.com](https://github.com) adresinde ücretsiz hesabına giriş yap ve **New repository** diyerek yeni bir depo oluştur (ör. `triai-apk`).
2. Bu klasördeki **tüm dosya ve alt klasörleri** (`.github` klasörü dahil!) o depoya yükle (git push ile veya web'den).
   - Git ile yüklemek için bu klasörde terminal açıp:
     ```powershell
     git init
     git add .
     git commit -m "TriAI Android APK"
     git branch -M main
     git remote add origin https://github.com/KULLANICI_ADIN/triai-apk.git
     git push -u origin main
     ```
3. GitHub deponda üstteki **Actions** sekmesine tıkla.
4. **Android APK Derle** iş akışı otomatik başlar (yaklaşık 2-3 dakika sürer).
5. Yeşil tik çıkınca çalışmaya tıkla, en alttaki **Artifacts** bölümünden **`TriAI-Komuta-Merkezi-APK`** dosyasını indir ve ZIP içinden `TriAI-Komuta-Merkezi.apk` dosyasını çıkar.
6. APK dosyasını Android telefonuna gönder (WhatsApp Kendim, Telegram, Google Drive veya USB kablosu) ve üzerine dokunup kur (**"Bilinmeyen uygulamalara izin ver"** sorarsa onayla).

## Önemli Not
- **Android Studio ile derlemek istersen:** Bu klasörü doğrudan Android Studio'da açıp **Build → Build Bundle(s) / APK(s) → Build APK(s)** seçebilirsin.
- **Google Girişi Notu:** Gemini'de Google hesabı girişi bazen ek doğrulama veya geçiş anahtarı isteyebilir; giriş ekranında istenen normal adımları kendin tamamlayabilirsin.
