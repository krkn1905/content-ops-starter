# Yapılacaklar – Android uygulaması

Unutulan işleri hatırlatan, eşinizle **ortak** kullanılan bir yapılacaklar ve alışveriş listesi uygulaması.
Listeler Firebase Firestore üzerinden eşitlenir: birinizin eklediğini diğeri birkaç saniye içinde görür.
İnternet yokken de çalışır, bağlantı gelince eşitlenir.

## Özellikler

**Ortak kullanım**
- İlk açılışta adınızı yazıp "Yeni ortak liste oluştur" deyin. Ayarlar sekmesinde 10 karakterlik bir liste kodu görünür.
- Eşiniz uygulamayı kurup kendi adını ve bu kodu girerek "Listeye katıl" der.
- Her işe **kim yapacak** seçilir (siz, eşiniz ya da herkes).
- **Takvime ekle** işaretli bir iş, **yapacak kişinin** telefonunda o kişinin takvimine otomatik eklenir
  (değişince güncellenir, iş silinince takvimden de kalkar). "Herkes" seçilirse iki telefona da eklenir.
- Hatırlatma bildirimi yalnızca işi yapacak kişiye gelir.
- Eşiniz size yeni bir iş verdiğinde "Yeni iş" bildirimi gelir.
- Uygulama kapalıyken de yaklaşık 15 dakikada bir liste kontrol edilir.

**Yapılacaklar sekmesi**
- İş ekleme, düzenleme, tamamlandı olarak işaretleme, silme
- Her işe tarih ve saat ekleme
- Zamanı gelince telefonda **bildirimle hatırlatma** (telefon yeniden başlasa da kurulu kalır)
- "Sadece benim işlerim" filtresi
- Kategoriye göre filtreleme, geciken işler kırmızı gösterilir
- Tamamlananları gizleme / toplu silme

**Alışveriş sekmesi (ikinci sayfa)**
- Ürün ve miktar ekleme, alındı işaretleme, silme
- Alınanları silme, listeyi temizleme
- Listeyi WhatsApp/SMS vb. ile paylaşma

**Kategoriler sekmesi**
- Kategori ekleme, adını/rengini değiştirme, silme
  (silinen kategorideki işler silinmez, "kategorisiz" kalır)
- Hazır kategoriler: Genel, İş, Ev, Sağlık, Ödemeler

## Firebase kurulumu (bir kez)

1. https://console.firebase.google.com adresinde yeni bir proje oluşturun (Google Analytics gerekmez).
2. Projeye **Android uygulaması** ekleyin, paket adı: `com.yapilacaklar.app`.
   İndirilen `google-services.json` dosyasını `yapilacaklar-android/app/` klasörüne koyun (depoya eklenmez).
3. **Authentication → Sign-in method → Anonymous (Anonim)** girişini etkinleştirin.
4. **Firestore Database** oluşturun (konum: ör. `eur3` / Avrupa), **Kurallar** sekmesine
   [`firestore.rules`](firestore.rules) dosyasının içeriğini yapıştırıp yayınlayın.

GitHub Actions ile derlemek için `google-services.json` içeriğini `GOOGLE_SERVICES_JSON` adlı gizli değişkene ekleyin.

## APK'yı indirme

Bu klasörde bir değişiklik push edildiğinde GitHub Actions uygulamayı otomatik derler:

1. GitHub'da depo sayfasında **Actions** → **Yapılacaklar Android APK** → en son başarılı çalıştırmayı açın.
2. Sayfanın altındaki **Artifacts** bölümünden `Yapilacaklar-apk` dosyasını indirin ve zip'i açın.
3. `app-release.apk` dosyasını telefona aktarıp açın. Telefon "bilinmeyen kaynaklardan yükleme" izni isteyebilir; izin verin.

İlk açılışta uygulama bildirim izni ister; hatırlatmaların gelmesi için **izin verin**.
Android 12 ve üstünde "Alarm ve hatırlatıcılar" iznini de açmanız önerilir (yoksa bildirimler birkaç dakika gecikebilir).

## Android Studio ile derleme

`yapilacaklar-android` klasörünü Android Studio ile açın ve **Run** deyin, ya da komut satırından:

```
./gradlew assembleRelease
```

Teknik: Kotlin, Jetpack Compose (Material 3), SQLite, AlarmManager. En düşük Android sürümü 8.0 (API 26).

## İmza anahtarı

İmza anahtarı (`app/yapilacaklar.keystore`) ve şifresi (`keystore.properties`) **depoda tutulmaz**.
Yeni sürümlerin eski sürümün üzerine (veriler silinmeden) kurulabilmesi için hep aynı anahtar kullanılmalıdır.

GitHub Actions'ın da aynı anahtarla imzalaması için depo ayarlarında
(**Settings → Secrets and variables → Actions**) şu gizli değişkenleri ekleyin:

- `SIGNING_KEYSTORE_BASE64`: keystore dosyasının base64 hali
- `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD`

Bu değişkenler yoksa Actions geçici bir anahtarla imzalar; o APK'yı kurmak için önce eski sürümü kaldırmak gerekir.
