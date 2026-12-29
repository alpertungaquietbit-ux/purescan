# PureScan — Google Play Store Yayın Kontrol Listesi (`RELEASE_CHECKLIST.md`)

Bu kontrol listesi, **QuietBit Studio — PureScan (`com.quietbit.purescan`, v1.0.0 / versionCode 1)** uygulamasını imzalayıp Google Play Console üzerinden yayına almak için gereken son adımları kapsar.

---

## 1. Release Keystore Oluşturma ve Güvenli Saklama

Uygulamayı imzalamak için `purescan-release` alias'ına sahip 4096-bit RSA anahtar deposunu oluşturun (`.gitignore` içinde `*.jks` ve `*.keystore` dışlanmıştır; **asla Git deposuna eklemeyin**):

```powershell
keytool -genkeypair -v `
  -keystore C:\secure-keys\purescan-release.jks `
  -alias purescan-release `
  -keyalg RSA `
  -keysize 4096 `
  -validity 10000 `
  -dname "CN=QuietBit Studio, OU=Mobile, O=QuietBit Studio, L=Istanbul, ST=Istanbul, C=TR"
```

### Güvenli Keystore Yedekleme Kuralları
- [ ] `purescan-release.jks` dosyasını ve parolalarını en az iki ayrı şifreli parola kasasında (örn. Bitwarden / 1Password + çevrimdışı şifreli USB) yedekleyin.
- [ ] Play Console'da **Play App Signing** (Google tarafından yönetilen uygulama imzalama) özelliğini etkinleştirin.

---

## 2. Ortam Değişkenleriyle İmzalı `.aab` (Android App Bundle) Üretimi

`app/build.gradle.kts` imza bilgilerini doğrudan ortam değişkenlerinden veya yerel `~/.gradle/gradle.properties` dosyasından okur:

```powershell
$env:PURESCAN_KEYSTORE_PATH = "C:\secure-keys\purescan-release.jks"
$env:PURESCAN_KEYSTORE_PASSWORD = "<KEYSTORE_SIFRENIZ>"
$env:PURESCAN_KEY_ALIAS = "purescan-release"
$env:PURESCAN_KEY_PASSWORD = "<KEY_SIFRENIZ>"

cd C:\Users\TCALERGELEN\Documents\KOD\purescan
.\gradlew.bat clean test lint bundleRelease
```

Üretilen imzalı paket yolu:
`app\build\outputs\bundle\release\app-release.aab`

İmzayı doğrulamak için:
```powershell
jarsigner -verify -verbose -certs app\build\outputs\bundle\release\app-release.aab
```

---

## 3. Google Play Console Uygulama İçi Ürünlerin (One-Time Products) Tanımlanması

**Monetize with Play → Products → In-app products** ekranından şu 2 tek seferlik ürünü oluşturup **Active** durumuna getirin:

1. **`pro_lifetime_unlock`**
   - **Ad:** PureScan Pro (Ömür Boyu Tek Seferlik Kilit Açma)
   - **Tür:** Tek seferlik ürün (Non-consumable)
   - **Önerilen Fiyat:** ₺149,99 / $4.99
2. **`tip_coffee`**
   - **Ad:** Bana Bir Kahve Ismarla / Buy Me a Coffee
   - **Tür:** Tekrar satın alınabilir (Multi-quantity / Consumable) tek seferlik destek ürünü
   - **Önerilen Fiyat:** ₺49,99 / $1.99

---

## 4. Mağaza Görselleri ve Gizlilik Politikası URL'si

- [ ] **Gizlilik Politikası Yayını:** `playstore/PRIVACY_POLICY.md` dosyasını bir statik sayfada (örn. GitHub Pages veya `quietbit.studio/purescan/privacy`) yayınlayıp URL'sini Play Console → **App content → Privacy policy** alanına girin.
- [ ] **Uygulama İkonu:** 512 × 512 px, 32-bit PNG (şeffaf olmayan arka plan, maks. 1 MB).
- [ ] **Özellik Grafiği (Feature Graphic):** 1024 × 500 px PNG/JPEG ("PureScan — Reklamsız & Çevrimdışı PDF Tarayıcı").
- [ ] **Telefon Ekran Görüntüleri (TR & EN için en az 4–6 adet, 1080 × 1920 veya 1080 × 2400):**
  1. Belgeler ana ekranı & tek dokunuşla tarama FAB vurgusu
  2. Sayfa düzenleyici (S/B belge filtresi, kontrast, sürükle-bırak sıralama)
  3. PDF Araç Kutusu (Birleştir, Böl, Sıkıştır, Görsel→PDF, OCR, Şifrele)
  4. Sıkıştırma öncesi/sonrası boyut tasarrufu ve el yazısı imza ekleme
  5. Gerçek OLED Siyah mod & "Verileriniz Cihazdan Çıkmaz" gizlilik kartı

---

## 5. Yayın Kanalı Akışı (Internal Testing → Production)

1. **Internal Testing (Dahili Test):**
   - `app-release.aab` dosyasını yükleyin.
   - Kendi Gmail hesabınızı **License testing** listesine ekleyin; böylece gerçek ücret ödemeden `pro_lifetime_unlock` ve `tip_coffee` akışlarını uçtan uca doğrulayın.
2. **Pre-launch Report (Ön Yayın Raporu):**
   - Closed/Internal kanalında Google Firebase Test Lab otomatik cihaz taramasının çökmesiz ve erişilebilirlik hatasız tamamlandığını kontrol edin.
3. **Production (Üretim Yayını):**
   - `STORE_LISTING_TR.md` ve `STORE_LISTING_EN.md` metinlerini ilgili dillere yapıştırın.
   - `DATA_SAFETY_GUIDE.md` adımlarını eksiksiz işaretleyin.
   - Ülke/bölge seçimini yapıp sürümü incelemeye (**Send for review**) gönderin.
