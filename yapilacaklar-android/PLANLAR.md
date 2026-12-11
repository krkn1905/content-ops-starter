# Ajanda+ – Bekleyen planlar

Sonraki güncellemede birlikte ele alınacak istekler. Son güncelleme: 11 Aralık 2026 (uygulama sürümü 5.0).

## Kullanıcının not aldırdığı iyileştirmeler

- [ ] **Ana sayfa (bugün ekranı):** Bugünkü işler, yaklaşan ödemeler ve faturalar tek bakışta.
- [ ] **Telefon ana ekranına widget:** Uygulamayı açmadan bugünün işleri.
- [ ] **Sesle ekleme:** "Yarın 10'da kombiyi kontrol ettir" deyince tarihli iş oluşur.
- [ ] **Fotoğraf ekleme:** İşlere, tekliflere, faturalara fotoğraf.
  Not: Fotoğrafların eşle ortak olması için Firebase Storage gerekir; bu da projeyi
  Blaze (kredi kartı tanımlı) plana geçirmeyi gerektirebilir. Aile kullanımında maliyet
  büyük ihtimalle sıfır kalır.

## Kıymetli maden (altın ve gümüş) portföy takibi

- [ ] **Alım kaydı:** Altın ve gümüş için banka, tarih, alış adedi (gram) ve maliyet.
- [ ] **Portföy:** Her bankadaki madenlerin maliyeti, o anki değeri, kâr/zararı ayrı ayrı;
  ayrıca toplam.
- [ ] **Anlık fiyatlar:** VakıfBank ve Dünya Katılım Bankası'nın altın ve gümüş alış/satış fiyatları.
- [ ] **Fiyat alarmı:** Bu iki banka için fiyat belirli bir değerin üstüne çıkınca ya da altına
  düşünce bildirim.

Başlamadan önce netleştirilecekler:
- Bankaların herkese açık bir fiyat servisi (API) olup olmadığı araştırılmalı. Yoksa fiyatlar
  bankaların internet sayfalarından okunmak zorunda kalır; bu, sayfa değişince bozulabilir ve
  bankaların kullanım koşullarına takılabilir. Alternatif: genel piyasa fiyatı + banka farkı.
- Alarmlar uygulama kapalıyken de çalışmalı: Android'de arka plan kontrolü en sık 15 dakikada
  bir yapılabilir, yani alarm anlık değil 15 dakikaya kadar gecikmeli olur.
- Portföy eşle ortak mı olacak, sadece kullanıcıya mı ait?
- Satışlar da kaydedilecek mi (kısmi satış, gerçekleşen kâr/zarar)?

## İnşaat modülünde kalan aşamalar

- [x] 1. Kalemler ve teklifler (sürüm 3.0)
- [x] 2. Satın alma, ödemeler, borç vadeleri ve bildirimleri (sürüm 4.0)
- [ ] 3. Özet ekranı: toplam harcama, ödenen, kalan borç, yaklaşan ödemeler, kategori dağılımı, isteğe bağlı bütçe
- [ ] 4. Google Sheets yedeği: Apps Script köprüsü; her değişiklik kullanıcının tablosuna yazılır
  (sayfalar: Kalemler, Teklifler, Satın Almalar, Ödemeler, Borç Taksitleri). Tek yönlü yedek.
  Yeni eklenen özelliklerin de yedeklenmesi bu aşamada birlikte kurulmalı.

## Konuşulan, karar bekleyen

- [ ] **Yemek planı:** Haftalık menü (öğle/akşam), tarifler, malzemeleri tek dokunuşla
  alışveriş listesine ekleme (aynı malzemeler birleştirilir, kişi sayısına göre ölçeklenir).
  Tarif kaynakları için önerilen: (1) kullanıcının kendi tarifleri, (2) uygulamayla gelen
  40–50 hazır Türk yemeği tarifi, (3) tarif sitesinden "Paylaş → Ajanda+" ile alma.
  (4) Yapay zekâ önerisi isteğe bağlı, sonra; API anahtarı ve küçük kullanım ücreti gerekir.
  Kullanıcı henüz hangi kaynakları istediğini söylemedi.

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
