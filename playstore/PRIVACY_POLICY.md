# Privacy Policy / Gizlilik Politikası — PureScan

**Effective Date / Yürürlük Tarihi:** 25 December 2026  
**Application / Uygulama:** PureScan (`com.quietbit.purescan`)  
**Developer / Geliştirici:** QuietBit Studio

---

## English Version

### 1. Core Privacy Principle
**PureScan operates 100% offline on your device.** QuietBit Studio does **not** collect, transmit, store, sell, or share any personal data, scanned documents, images, extracted OCR text, signatures, or usage analytics.

### 2. Data Processing & Storage
- **Scanned Documents & PDFs:** All camera scans, imported images, PDF edits, signatures, passwords, and folders are stored exclusively on your device—inside private internal application storage (`filesDir` and local Room SQLite database) and mirrored to your phone's local `Documents/PureScan` folder via Android Scoped Storage (`MediaStore`) for easy USB/file-manager access.
- **On-Device Machine Learning (ML Kit):** Document edge detection (`play-services-mlkit-document-scanner`) and Optical Character Recognition (`com.google.mlkit:text-recognition`) run locally on your device. Document content is never sent to QuietBit Studio or external servers.
- **Cloud Backup Exclusion:** Automatic cloud backup of internal PDFs and databases is disabled (`android:allowBackup="false"` and explicit exclusion in `data_extraction_rules.xml`) so confidential scans are not silently uploaded to third-party cloud backups unless you explicitly share them.

### 3. Permissions & Network Access
- PureScan does **not** include advertising SDKs, analytics SDKs, crash reporting trackers, or Advertising ID permissions (`com.google.android.gms.permission.AD_ID` is explicitly stripped).
- Sharing a document occurs strictly when initiated by you via Android's system share sheet using a temporary, scoped `FileProvider` URI (`com.quietbit.purescan.fileprovider`).

### 4. In-App Purchases
Optional one-time purchases (`pro_lifetime_unlock` and voluntary `tip_coffee`) are processed directly by **Google Play Billing**. QuietBit Studio never receives or stores your credit card, bank, or billing credentials.

### 5. Data Deletion
Because all documents and settings reside solely on your device, deleting a document inside PureScan permanently deletes its local PDF and thumbnail files. Uninstalling PureScan removes all local databases, preferences, signatures, and documents immediately.

### 6. Contact
If you have any questions regarding this Privacy Policy, please contact **QuietBit Studio** at **alpertunga.quietbit@gmail.com**.

---

## Türkçe Sürüm

### 1. Temel Gizlilik İlkesi
**PureScan %100 çevrimdışı (cihaz içinde) çalışır.** QuietBit Studio hiçbir kişisel veriyi, taranan belgeyi, fotoğrafı, OCR ile çıkarılan metni, imzayı veya kullanım istatistiğini **toplamaz, sunuculara iletmez, saklamaz, satmaz ve üçüncü taraflarla paylaşmaz**.

### 2. Veri İşleme ve Yerel Depolama
- **Belgeler ve PDF Dosyaları:** Taranan tüm sayfalar, içe aktarılan görseller, PDF düzenlemeleri, imzalar ve klasörler yalnızca telefonunuzda — uygulamaya özel yerel depolama alanında (`filesDir` ve Room SQLite) ve dosya yöneticisi / USB bilgisayar bağlantısından kolayca erişebilmeniz için yerel `Documents/PureScan` klasöründe tutulur.
- **Cihaz İçi Yapay Zeka (ML Kit):** Belge kenar algılama ve OCR metin tanıma işlemleri tamamen cihaz üzerinde gerçekleşir; hiçbir görüntü veya metin dış sunuculara gönderilmez.
- **Otomatik Bulut Yedekleme Koruması:** Hassas belgelerinizin habersizce buluta yüklenmesini önlemek amacıyla otomatik bulut yedeklemesi kapatılmıştır (`android:allowBackup="false"`).

### 3. İzinler ve Ağ Erişimi
- Uygulamada hiçbir reklam SDK'sı, analitik izleyici veya reklam kimliği izni (`AD_ID`) yer almaz.
- Belge paylaşımı yalnızca sizin açıkça "Paylaş" butonuna basmanız halinde Android'in güvenli `FileProvider` altyapısıyla gerçekleşir.

### 4. Uygulama İçi Satın Alımlar
İsteğe bağlı tek seferlik Pro paketi (`pro_lifetime_unlock`) ve destek (`tip_coffee`) işlemleri doğrudan **Google Play Faturalandırma (Google Play Billing)** üzerinden yürütülür. QuietBit Studio kart veya ödeme bilgilerinize hiçbir şekilde erişmez.

### 5. Verilerin Silinmesi
Tüm veriler yalnızca cihazınızda tutulduğundan, uygulama içinden sildiğiniz belgeler fiziksel olarak cihazdan kaldırılır. Uygulamayı kaldırdığınızda tüm yerel veritabanı, ayarlar, imzalar ve belgeler tamamen silinir.

### 6. İletişim
Gizlilik politikasıyla ilgili sorularınız için **QuietBit Studio** ile **alpertunga.quietbit@gmail.com** e-posta adresi üzerinden iletişime geçebilirsiniz.
