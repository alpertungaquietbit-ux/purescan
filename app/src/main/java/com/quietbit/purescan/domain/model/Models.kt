package com.quietbit.purescan.domain.model

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
    OLED_BLACK
}

enum class AppIconChoice(val aliasClassName: String) {
    DEFAULT("com.quietbit.purescan.alias.DefaultIconAlias"),
    OLED("com.quietbit.purescan.alias.OledIconAlias"),
    CLASSIC("com.quietbit.purescan.alias.ClassicIconAlias")
}

enum class AppLanguage(val tag: String) {
    SYSTEM(""),
    TR("tr"),
    EN("en")
}

enum class PdfQuality(val maxDimensionPx: Int, val jpegQuality: Int) {
    STANDARD(maxDimensionPx = 1400, jpegQuality = 75),
    HIGH(maxDimensionPx = 2000, jpegQuality = 86),
    MAXIMUM(maxDimensionPx = 2600, jpegQuality = 94)
}

enum class CompressionLevel(
    val scaleFactor: Float,
    val jpegQuality: Int,
    val maxDimensionPx: Int
) {
    LOW(scaleFactor = 0.85f, jpegQuality = 82, maxDimensionPx = 1900),
    MEDIUM(scaleFactor = 0.68f, jpegQuality = 65, maxDimensionPx = 1450),
    HIGH(scaleFactor = 0.50f, jpegQuality = 48, maxDimensionPx = 1050)
}

enum class PageFilter {
    ORIGINAL,
    BLACK_AND_WHITE,
    GRAYSCALE
}

enum class DocumentSortOrder {
    DATE_DESC,
    NAME_ASC,
    SIZE_DESC
}

data class Folder(
    val id: Long,
    val name: String,
    val createdAt: Long,
    val documentCount: Int = 0
)

data class Tag(
    val id: Long,
    val name: String
)

data class ScannedDocument(
    val id: Long = 0L,
    val title: String,
    val filePath: String,
    val thumbnailPath: String? = null,
    val pageCount: Int,
    val sizeBytes: Long,
    val folderId: Long? = null,
    val isEncrypted: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
    val publicUri: String? = null,
    val publicPath: String? = null,
    val tags: List<Tag> = emptyList()
)

data class ExportedPublicPdf(
    val uriString: String,
    val displayPath: String
)

data class EditablePage(
    val id: String,
    val imagePath: String,
    val rotationDegrees: Int = 0,
    val filter: PageFilter = PageFilter.ORIGINAL,
    val contrast: Float = 1.0f
)

data class SavedSignature(
    val id: String,
    val filePath: String,
    val createdAt: Long
)

data class CompressionResult(
    val document: ScannedDocument,
    val originalSizeBytes: Long,
    val compressedSizeBytes: Long
) {
    val savedPercent: Int
        get() {
            if (originalSizeBytes <= 0L) return 0
            val diff = (originalSizeBytes - compressedSizeBytes).coerceAtLeast(0L)
            return ((diff * 100L) / originalSizeBytes).toInt()
        }
}

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val defaultQuality: PdfQuality = PdfQuality.HIGH,
    val namingTemplate: String = DEFAULT_NAMING_TEMPLATE,
    val nextSequenceNumber: Int = 1,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val appIcon: AppIconChoice = AppIconChoice.DEFAULT,
    val isProUnlocked: Boolean = false
) {
    companion object {
        const val DEFAULT_NAMING_TEMPLATE = "Scan_{YYYY-MM-DD}_{N}"
    }
}

sealed interface BillingEvent {
    data object ProPurchased : BillingEvent
    data object CoffeeTipSent : BillingEvent
    data object PurchasesRestored : BillingEvent
    data class Error(val message: String) : BillingEvent
}
