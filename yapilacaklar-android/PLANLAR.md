# Ajanda+ – Bekleyen planlar

Sonraki güncellemede birlikte ele alınacak istekler. Son güncelleme: 27 Aralık 2026 (uygulama sürümü 9.0).

## Sürüm 7.0'da yapılanlar

- [x] **Bugün ekranı:** İşler sekmesinde "Bugün": gecikenler, bugünkü ve yarınki işler,
  7 gün içindeki borç ödemeleri, bugünün yemekleri, alışveriş sayısı.
- [x] **Ana ekran widget'ı:** "Ajanda+ Bugün"; bugünkü ve geciken işler, "+" ile yeni iş.
- [x] **Sesle ekleme:** İşlerde mikrofon ("yarın saat 3'te annemi ara" → tarihli iş);
  alışverişte mikrofon ("2 kilo domates, ekmek ve süt" → üç ürün).
- [x] **Fotoğraf ekleme:** İşlere, inşaat kalemlerine ve satın almalara (fatura/irsaliye).
  Firebase Storage (ücretli plan) yerine küçültülmüş fotoğraflar Firestore'da tutuluyor.
- [x] **İnşaat özeti:** İnşaat → Özet: harcanan, ödenen, kalan borç, tahmini toplam maliyet,
  kategori / ödeme şekli / firma dağılımı, aylara göre borç ödemeleri.
- [x] **Google Sheets yedeği:** Apps Script köprüsü (google-sheets-yedek.gs), günde bir
  otomatik + "Şimdi yedekle". Tüm modüller yedekleniyor. Tek yönlü yedek.
- [x] **Yemek planı:** Alışveriş → Yemek planı / Tarifler. Haftalık öğle/akşam, ortak
  tarifler, 14 hazır örnek tarif, malzemeleri tek dokunuşla alışveriş listesine ekleme.

Sonraya kalanlar:
- Yemek planında kişi sayısına göre ölçekleme, tarif sitesinden "Paylaş → Ajanda+" ile alma.
- İnşaat özetinde bütçe tanımlama ve bütçe aşımı uyarısı.

## Sürüm 8.0: Bulmacalar

- [x] Taçlar (her satır/sütun/renkte bir taç), İz (sayıları sırayla birleştiren tek çizgi),
  Güneş–Ay (eşit güneş/ay, üçü yan yana olmaz, =/× ipuçları), Mini Sudoku (6×6).
- [x] Günün bulmacası (iki eşte aynı), süre ve ipucu karşılaştırması, seri sayacı, serbest oyun.
- Giriş: alttaki "Oyunlar" sekmesi ve Bugün ekranındaki "Günün bulmacaları" kartı.
- [x] 8.1: 9×9 klasik Sudoku; Sudoku'da bütün kutulara yerleşen rakamın tuşu pasif;
  Taçlar'da sürükleyerek × koyma; Oyunlar ayrı sekme (Kategoriler Ayarlar'da).
- [x] 8.2: ekran dönünce oyun ilerlemesi korunuyor.
- [x] 8.3: Kelime (günün 5 harfli kelimesi, 6 deneme, Türkçe klavye, paylaş) ve
  Dört Taş (bilgisayara karşı Kolay/Orta/Zor; eşle Firebase üzerinden sırayla,
  sıra gelince bildirim). Firebase kurallarına 'connect4' eklendi.
- [x] 9.0: yeni tasarım (Plus Jakarta Sans yazı tipi, yumuşak gri zemin, beyaz yuvarlak
  kartlar, sade üst çubuklar, Bugün ekranında renkli karşılama kartı); alışveriş
  ürünlerinin adı/miktarı düzenlenebiliyor. Ekran görüntüsü testi:
  ./gradlew testDebugUnitTest --tests '*DesignScreenshotTest*' -Pscreenshots
- Sonraya: zorluk seçimi (Taçlar 8×8, Sudoku daha az ipucu), haftalık skor tablosu,
  bulmacalarda sekme değişince ilerlemenin korunması.

## Kıymetli maden portföyü – v6'da yapıldı

"Altın" sekmesi eklendi (Kategoriler Ayarlar'a taşındı). Eşle ortak; alış/satış,
banka ve fiziki altın ayrı ayrı, maliyet / güncel değer / kâr-zarar, gerçekleşen
kâr-zarar, fiyat alarmları. Kuyumcu fiyatları malatyakuyumcular.net'ten otomatik.

Açık kalanlar:
- VakıfBank ve Dünya Katılım fiyatları otomatik alınamıyor (bankaların iç API'si,
  token gerektiriyor); şimdilik elle giriliyor. Resmi/herkese açık bir kaynak bulunursa otomatikleşebilir.
- Gümüş için otomatik fiyat kaynağı yok.

## Önerilen diğer fikirler (henüz seçilmedi)

- Faturalar ve düzenli ödemeler (son ödeme hatırlatması, fatura geçmişi)
- Tekrarlanan işler (her gün / hafta / ay)
- Bakım takvimi (kombi, klima, araç muayenesi, sigorta yenileme)
- Önemli günler (doğum günü, yıldönümü)
- Garanti ve belgeler (bitiş tarihi uyarısı)
- Ev stoku (azalınca alışveriş listesine ekleme)
- Aile bütçesi ve birikim hedefleri
- Sağlık (ilaç saatleri, randevular)
- Ortak notlar (Wi-Fi şifresi, usta telefonları)
