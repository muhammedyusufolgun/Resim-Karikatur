# Resim Efekt 2.0

Android fotoğraf efektleri ve çevrimdışı çizim canlandırma uygulaması. Muhammed Yusuf OLGUN için hazırlanmıştır.

## Kullanım
- Fotoğraf efektleri: galeri, Karikatür, Renkli çizgi, Kurşun kalem, Mürekkep, Poster ve Pastel; güç/çizgi ayarı, karşılaştırma, PNG kaydetme ve paylaşma.
- Canlandırma: kameradan tam çözünürlüklü çekim ya da galeriden seçim. Beyaz/açık kâğıtta bilgisayarlı görü ile en fazla beş bölge otomatik ayrılır; manuel seçimde kutu çizilerek ayrı bölge ve hareket seçilir. Fotoğrafın tamamında kamera hareketi kullanılabilir.
- Türkçe komutlar: anahtar kelimelerle desteklenen hareketler (ilerle, zıpla, yürü, dans, uç, salla, dön, yakınlaş, titre) ve yağmur/kar/ışıltı ortamı. Bütün belirtilen hareketler 2B geometrik efektlerdir; anatomik iskelet, gerçekçi yürüyüş, tekerlek veya göz bağımsız takibi yoktur.
- Video: 1280×720 ya da 720×1280, sabit 450 kare/30 FPS/15 saniye. Android H.264 video (öncelik Baseline) ve AAC-LC mono 44.1 kHz ses. Özgün sentezlenmiş müzik ve ses efektleri, sessiz seçeneği. Her dosyada iki parça ve görüntü kare sayısı/süre/çözünürlük kontrol edilir.
- Sesli video önizlemesi ve Android sistem paylaşımı ile WhatsApp, Gmail/e-posta ve benzeri uygulamalar (alıcıda standart MP4 oynatıcı yeterli). Android 10+ galerisine Movies/ResimEfekt klasöründe otomatik kayıt; Android 8–9 sistem belge seçicisi ile kayıt.
- İnternet izni, sunucu, hesap, reklam ve filigran yok. Fotoğraflar cihaz dışına otomatik gönderilmez.

## Sınırlar
Açık kâğıt üzerinde bölge algılama şekil/kontrast tabanlıdır, insan/hayvan/araç için eğitilmiş semantik model değildir. Komutlar serbest metin üretken yapay zekâ değildir. Gerçekçi üretken video AI için ayrıca model veya API gerekir. Cihazın H.264 ve AAC kodlayıcı desteği, depolama alanı ve bellek gerekir; bütün cihazlarda ve üçüncü taraf paylaşım uygulamalarında gerçek cihaz doğrulaması henüz yapılmadı. 15 saniyelik AAC çerçeve yuvarlaması nedeniyle kapsayıcı süresi birkaç milisaniye sapabilir.

## Android derleme
Android Studio: SDK 35, min SDK 26 (Android 8), JDK 17, Gradle 8.9, Android Gradle Plugin 8.7.3.
```sh
gradle :app:assembleDebug
```
CI debug imzası yerel teslim edilen APK imzasından farklı olabilir. Üretim anahtarını hiçbir zaman açık depoya koymayın.

## Test
```sh
mkdir -p out/test
javac -encoding UTF-8 -d out/test app/src/main/java/com/olgun/akillikarikatur/ImageEngine.java tests/EngineTest.java
java -cp out/test EngineTest
```
Görüntü efektleri farklı boyutlarda test edilir. Gerçek Android cihazında kamera, MP4 oluşturma, video izleme ve WhatsApp/e-posta paylaşımı ayrıca denenmelidir.
