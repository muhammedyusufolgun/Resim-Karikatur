# Resim Efekt 4.0

Android 8+ çevrimdışı fotoğraf ve çizim canlandırma stüdyosu. Muhammed Yusuf OLGUN için hazırlanmıştır.

## 4.0 güncellemesi
- Seçili alan dört köşe ve merkez arasında dolaşabilir; yönler resim kenarlarına kadar ilerler. Sıralı hareketler önceki konumu korur. Büyük alanlar hareket edebilmek için küçültülür.
- Manuel ve Türkçe komut modunda metin girişi, canlı önizleme ve numaralı alan komutları birlikte çalışır. Örnek: “Önce sağ üst, sonra sağ alt, sonra sol alt, sonra sol üst”. “Her köşeyi dolaş” otomatik rota oluşturur.
- Hareket, Ses, Görsel efekt sekmeleri. Sistem dosya seçicisinden müzik ve ses efekti ayrı ayrı eklenir; Android'in okuyabildiği ses dosyaları 44,1 kHz mono PCM'e çevrilir. İlk 10 saniye; kısa müzik tekrar eder, ses efekti bir kez oynar. Ses seviyesi ve hazır sesler karıştırılabilir. Aynı karışım önizleme ve AAC çıktısında kullanılır.
- Dışarıdan PNG/JPG veya desteklenen sabit görsel, fotoğraf üzerine transparan katman olarak eklenir, saydamlığı düzenlenebilir. Hareketli görsel efekt dosyaları desteklenmez.
- Komutlar çevrimdışı kural temelli çalışır; üretken yapay zekâ veya yeni anatomik hareket üretmez.

## Fotoğraf efektleri
- Başlangıç ve yeni fotoğraf için **Yok**: orijinal görüntüyü geri getirir; altı filtre korunur.
- Tek: bir filtre. Sıralı: seçilen sırada zincir. Toplu: filtreleri ayrı ayrı orijinale işleyip eşit ağırlıkla birleştirir. Alt listede seçili filtreye dokunarak güç ve kontur ayarlanır. Filtre kartına yeniden dokunmak çoklu modda filtreyi kaldırır.
- Sabit önizleme, yüz algılama, sürüklenebilir orijinal karşılaştırması, PNG kaydetme, paylaşma; mevcut sonuç doğrudan canlandırmaya aktarılabilir.

## Canlandırma
- Otomatik, Manuel ve Türkçe komut aynı satırda.
- Kâğıda çizilen şekiller için otomatik bölge algılama, normal fotoğrafta kamera hareketi.
- Manuel: dikdörtgen, kare, serbest el ile kapalı çokgen maskesi; en fazla sekiz alan. Alanı dokunarak seçin, içine dokunup sürükleyin, köşe tutamacıyla veya iki parmakla büyütüp küçültün. Alanı büyüt ile büyük düzenleyici açılır. Her alan için ayrı hareketler seçilebilir; canlı video önizleme düzenleyicinin yanındadır.
- Tekli, sıralı veya toplu hareket ve hava efekti. Sıralı modda seçim sırası numaralıdır. Her ayar ve Türkçe metin değişiminden sonra önizleme yeniden hesaplanır. Ses önizleme düğmesi PCM müziği/ses efektini oynatır.
- Türkçe komut örnekleri: “1. alan sağa gitsin, 2. alan zıplasın”; “Önce dön sonra yukarı çık”; “Aynı anda dans et ve yağmur yağsın.” Hızlı/yavaş ve temel yön/hareket/ortam ifadeleri işlenir. Tanınmayan komut durumunda bilgi gösterilir. Üretken AI, anatomik iskelet, semantik nesne modeli ve sınırsız komutlar mevcut değildir.
- Video: sabit 720p, 30 FPS, 300 kare, 10 saniye. Yatay 1280×720/dikey 720×1280, H.264 (Baseline öncelikli) ve AAC-LC 44,1 kHz. MP4 dosyası oluşturulduktan sonra çözünürlük, kare sayısı ve ses parçası doğrulanır. Android 10+ galeriye otomatik kayıt; eski Android'de belge seçicisi. WhatsApp ve e-posta için Android sistem paylaşımı.
- İnternet izni yok, sunucusuz, reklamsız ve filigransız. Normal fotoğraftan alan koparmada arka plan komşu renklerle yaklaşık doldurulur; gerçekçi üretken video değildir.

## Derleme ve test
Android Studio: SDK 35, min SDK 26, JDK 17, Gradle 8.9. GitHub Actions SDK komut satırı araçlarını kullanır ve debug imzalı APK oluşturur. Ana kullanıcının yerel APK'sı önceki yerel sürümle aynı anahtarla imzalanır; CI imzası farklıdır.

```sh
mkdir -p out/test
javac -encoding UTF-8 -d out/test app/src/main/java/com/olgun/akillikarikatur/ImageEngine.java app/src/main/java/com/olgun/akillikarikatur/MotionPlan.java app/src/main/java/com/olgun/akillikarikatur/MotionPath.java app/src/main/java/com/olgun/akillikarikatur/AudioMix.java tests/EngineTest.java tests/FeatureTest.java
java -cp out/test EngineTest
java -cp out/test FeatureTest
```

Cihazın H.264/AAC kodlayıcı desteği, bellek ve disk alanı gerekir. Fiziksel cihazda kamera, dokunma jestleri, sesli MP4 ve üçüncü taraf paylaşım uygulaması testi ayrıca yapılmalıdır.
