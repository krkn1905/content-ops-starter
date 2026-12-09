# Yapılacaklar – Android uygulaması

Unutulan işleri hatırlatan, tamamen telefonda (yerel) çalışan bir yapılacaklar ve alışveriş listesi uygulaması.
İnternet, hesap ya da sunucu gerekmez; tüm veriler telefondaki yerel veritabanında tutulur.

## Özellikler

**Yapılacaklar sekmesi**
- İş ekleme, düzenleme, tamamlandı olarak işaretleme, silme
- Her işe tarih ve saat ekleme
- Zamanı gelince telefonda **bildirimle hatırlatma** (telefon yeniden başlasa da kurulu kalır)
- **Telefon takvimine ekleme**: iş eklerken "Telefon takvimine de ekle" seçeneği ya da listedeki takvim simgesi.
  Telefonun takvim uygulaması bilgiler dolu olarak açılır, kaydet demeniz yeterli.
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
