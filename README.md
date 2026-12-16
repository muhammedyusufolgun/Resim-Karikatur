# Resim Efekt 5.0

Muhammed Yusuf OLGUN için hazırlanmış, Android 8+ çevrimdışı fotoğraf efektleri ve çizim canlandırma uygulaması.

## 5.0
- Modern açık arayüz: beyaz kartlar, indigo aktif seçimler, fotoğraf efektleri ve canlandırma için ayrı aktif sekmeler; telefon yatay çevrildiğinde başlık ve ana kontroller korunur.
- Her iki ekranda başlığa veya yanındaki × işaretine dokunmak, yalnızca düzenleyicideki fotoğrafı kaldırır. Galeri dosyaları silinmez. Devam eden kaydetme/MP4 oluşturma işleminde kaldırma engellenir.
- Fotoğraf efektlerinde ince ayar kaydırıcıları kaldırıldı. Efektler sabit ayarlarla uygulanır; orijinal fotoğraf için ilk seçenek Yok. Fotoğraf seçildiğinde filtre kartları gerçek fotoğraftan oluşturulmuş küçük önizlemeler gösterir.
- Türkçe metin komutu ve çözümleyicisi kaldırıldı. Canlandırma yalnızca Otomatik ve Manuel alan yöntemlerinden, hareket düğmelerinden yönetilir.
- Önceki hareket rotaları, ses/görsel dosya ekleme ve MP4 çıkışı korunmuştur.

## Fotoğraf efektleri
- Yeni fotoğraf orijinal haliyle açılır. Altı filtre, Yok, Tek, Sıralı ve Toplu modları; sıralı modda kartların üzerinde seçim sırası görünür.
- Canlı sonuç, orijinal karşılaştırması, PNG kaydetme ve paylaşım. Mevcut sonuç canlandırmaya aktarılabilir.

## Canlandırma
- Otomatik: kâğıttaki şekiller için bölge algılama, diğer fotoğraflarda kamera hareketi veya açıkça seçilmiş hareket.
- Manuel alan: dikdörtgen, kare, serbest el ile seçim. En fazla sekiz alan. Alanı dokunarak seçin, sürükleyin, köşelerinden veya iki parmakla boyutlandırın. Alan seç/düzenle ile büyük düzenleyici açılır.
- Hareket düğmeleri: Dolaş, dört köşe, merkez, yönler, dönme, uçma, zıplama vb. Tekli, sıralı, toplu uygulama. Büyük alanlar hareket için küçültülebilir.
- Ses: cihazın okuyabildiği müzik ve ses efekti dosyaları ayrı seçilir; ilk 10 saniye, kısa müzik tekrarlanır, efekt başta bir kez oynar. Hazır ses ve harici ses karışımı önizlemede ve MP4'te kullanılır.
- Görsel efekt: ortam efektleri ve PNG/JPG gibi desteklenen sabit katmanlar; saydamlık ayarı. Hareketli katman dosyaları desteklenmez.
- MP4: 10 saniye, 30 FPS, 300 kare, sabit 720p (1280×720 veya 720×1280), H.264 ve AAC-LC 44,1 kHz. Android 10+ galeriye kayıt, eski Android belge seçicisi. Sistem paylaşımıyla WhatsApp ve e-posta.
- İnternet izni yok, sunucusuz, reklamsız. Hareketler 2D dönüşümlerdir, üretken video değildir.

## Derleme ve test
Android SDK 35, min SDK 26, JDK 17. GitHub Actions SDK araçlarıyla derler ve imzalı APK üretir. Kullanıcıya sunulan yerel APK önceki yerel sürümle aynı anahtarla imzalanır; CI imzası farklıdır.

```sh
mkdir -p out/test
javac -encoding UTF-8 -d out/test app/src/main/java/com/olgun/akillikarikatur/ImageEngine.java app/src/main/java/com/olgun/akillikarikatur/MotionPlan.java app/src/main/java/com/olgun/akillikarikatur/MotionPath.java app/src/main/java/com/olgun/akillikarikatur/AudioMix.java tests/EngineTest.java tests/FeatureTest.java
java -cp out/test EngineTest
java -cp out/test FeatureTest
```

Fiziksel Android cihazda dokunma, ekran yerleşimi, video kodlama, ses ve üçüncü taraf paylaşımı ayrıca doğrulanmalıdır.
