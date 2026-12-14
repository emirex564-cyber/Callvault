# CallVault — Türkçe

CallVault, Android cihazlarda mikrofon üzerinden ses kaydı oluşturmak ve bu kayıtları uygulama içinde arşivlemek için geliştirilen bir prototiptir.

**Emir Parla tarafından geliştirilmiştir.**

## Özellikler
- Türkçe ve İngilizce uygulama arayüzü; dil Ayarlar bölümünden değiştirilebilir.
- Siyah-altın renk paletine sahip Material 3 arayüz.
- Kullanıcı tarafından başlatılan/durdurulan mikrofon kaydı.
- Telefon uygulamasının ürettiği ses kayıtlarını Android dosya seçicisiyle arşive içe aktarma.
- M4A/AAC formatında yerel kayıt.
- Uygulama içinden kayıt arşivini görüntüleme ve kayıtları dinleme.
- Telefon arama durumunu görüntüleme.
- KernelSU / root erişim durumunu kontrol etme.
- Android 16 (API 36) hedefi; Xiaomi 13T ve HyperOS 3.0 / 4.0 için uyumluluk hedefi.

## Önemli teknik sınırlar
- Mevcut sürüm **hücresel aramaları otomatik kaydetmez** ve dahili çift yönlü ses akışını yakalamaz; yalnızca mikrofon kaydı yapar.
- Xiaomi/Google Telefon uygulamasında cihaz, bölge ve operatör destekliyorsa yerleşik arama kaydını kullanabilir; oluşan ses dosyasını CallVault > Kayıtlar > Telefon kayıtlarını içe aktar yoluyla arşivleyebilirsin.
- Android ve HyperOS, üçüncü taraf uygulamaların telefon görüşmesinin karşılıklı sesine erişimini kısıtlayabilir. Hoparlör bazı cihazlarda yardımcı olabilir; sonuç gerçek cihazda doğrulanmalıdır.
- Kayıt otomatik veya gizli başlamaz. Kullanıcı uygulama içinden kaydı başlatır.
- Android'in mikrofon gizlilik göstergesi ve ön plan kayıt bildirimi açık kalır.
- KernelSU entegrasyonu yalnızca root erişim durumunu kontrol eder; ses veya gizlilik korumalarını aşmaz.
- HyperOS 3.0 / 4.0 uyumluluğu bir geliştirme hedefidir; her sürümde test edilmiş olduğu anlamına gelmez.

Kayıttan önce görüşmedeki kişilerin açık rızasını alın ve yerel mevzuata uyun.

## Gereksinimler
- JDK 17
- Android SDK Platform 36
- Android Studio
- Gradle 8.11.1 veya uyumlu Android Studio Gradle kurulumu

## APK derleme
Projeyi Android Studio ile açıp Gradle senkronizasyonunu tamamlayın. Ardından:

```bash
gradle assembleDebug
```

APK yolu: `app/build/outputs/apk/debug/app-debug.apk`

GitHub Actions, `main` dalına gönderilen commit'lerde ve elle başlatıldığında debug APK üretir. `CallVault-debug-apk` artifact'ini Actions çalıştırmasından indirebilirsiniz.

## Geliştirici
**Emir Parla**
