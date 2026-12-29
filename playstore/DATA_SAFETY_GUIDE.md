# Google Play Console — Veri Güvenliği (Data Safety) Form Rehberi

Bu rehber, **PureScan (`com.quietbit.purescan`)** uygulamasını Google Play Console'a yüklerken **Uygulama İçeriği → Veri Güvenliği (App content → Data safety)** ve ilgili uyumluluk formlarında işaretlenecek kesin yanıtları içerir.

---

## 1. Veri Güvenliği (Data Safety) Ana Sorular

| Google Play Console Sorusu | İşaretlenecek Yanıt | Teknik Gerekçe |
| :--- | :--- | :--- |
| **Uygulamanız gerekli kullanıcı veri türlerinden herhangi birini topluyor veya paylaşıyor mu?** *(Does your app collect or share any of the required user data types?)* | **Hayır (No)** | Tüm belge tarama, PDF işleme, imza, Room veritabanı ve ML Kit OCR işlemleri %100 cihaz içinde (on-device) gerçekleşir. QuietBit Studio sunucusu yoktur ve hiçbir veri cihaz dışına aktarılmaz. |
| **Veri Türleri (Konum, Kişisel Bilgiler, Finansal Bilgiler, Fotoğraflar/Videolar, Dosyalar ve Belgeler, Cihaz Kimlikleri vb.)** | *Otomatik Atlanır* | İlk soruya **Hayır** yanıtı verildiğinde Play Console alt veri tablosunu kapatır ve mağaza sayfasında **"Veri toplanmıyor / No data collected"** ve **"Üçüncü taraflarla paylaşılan veri yok / No data shared with third parties"** rozetlerini gösterir. |

> **Önemli Not (Google Play Billing Hakkında):** Google Play'in resmi Veri Güvenliği dokümantasyonuna göre, yalnızca Google Play Billing kütüphanesinin kendi ödeme işlemini gerçekleştirmek için Google Play tarafından işlenen ödeme verileri, geliştirici tarafından sunucuya çekilmediği sürece geliştiricinin "veri toplaması" kapsamına girmez. PureScan hiçbir satın alma token'ını dış sunucuya göndermez.

---

## 2. Reklam Kimliği (Advertising ID) Beyanı

- **Soru:** *Uygulamanız Reklam Kimliği (Advertising ID) kullanıyor mu?*
- **Yanıt:** **Hayır (No)**
- **Teknik Doğrulama:** `AndroidManifest.xml` içerisinde `<uses-permission android:name="com.google.android.gms.permission.AD_ID" tools:node="remove" />` kuralı tanımlıdır; derlenen `.aab` paketinde `AD_ID` izni kesinlikle bulunmaz.

---

## 3. Uygulamada Reklam Var mı? (Ads Declaration)

- **Soru:** *Uygulamanız reklam içeriyor mu? (Does your app contain ads?)*
- **Yanıt:** **Hayır, uygulamam reklam içermiyor (No, my app does not contain ads)**

---

## 4. Hedef Kitle ve İçerik Derecelendirmesi (Target Audience & IARC)

- **Hedef Yaş Grubu:** `18 ve üzeri` (veya genel üretkenlik kitlesi `13+`; *13 yaş altı çocukları özel olarak hedeflemez* → "Designed for Families" programı **Hayır**).
- **IARC İçerik Derecelendirmesi:**
  - Uygulama Kategorisi: *Yardımcı Program, Üretkenlik, İletişim veya Diğer (Utility, Productivity)*
  - Şiddet / Cinsellik / Kumar / Kullanıcılar Arası İçerik Paylaşımı: **Hayır**
  - Konum Paylaşımı: **Hayır**
  - Dijital Ürün Satın Alma (In-App Purchases): **Evet** (`pro_lifetime_unlock`, `tip_coffee`)

---

## 5. Devlet / Finans / Sağlık Uygulaması Beyanları

- **Finansal Özellikler (Financial Features):** *Uygulamam herhangi bir finansal özellik sunmuyor (My app doesn't provide any financial features)*
- **Sağlık Uygulamaları (Health Apps):** *Uygulamam herhangi bir sağlık özelliği sunmuyor*
- **Devlet Uygulaması:** *Hayır*
