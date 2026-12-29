package com.quietbit.purescan.data.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.android.billingclient.api.acknowledgePurchase
import com.android.billingclient.api.consumePurchase
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import com.quietbit.purescan.BuildConfig
import com.quietbit.purescan.domain.model.BillingEvent
import com.quietbit.purescan.domain.repository.BillingRepository
import com.quietbit.purescan.domain.repository.BillingRepository.Companion.PRODUCT_PRO_LIFETIME
import com.quietbit.purescan.domain.repository.BillingRepository.Companion.PRODUCT_TIP_COFFEE
import com.quietbit.purescan.domain.repository.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlayBillingRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository
) : BillingRepository, PurchasesUpdatedListener {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val isProUnlocked: StateFlow<Boolean> = settingsRepository.settingsFlow
        .map { it.isProUnlocked }
        .stateIn(scope, SharingStarted.Eagerly, false)

    private val _proFormattedPrice = MutableStateFlow(if (BuildConfig.MOCK_BILLING_ENABLED) "₺149,99" else "")
    override val proFormattedPrice: StateFlow<String> = _proFormattedPrice.asStateFlow()

    private val _coffeeFormattedPrice = MutableStateFlow(if (BuildConfig.MOCK_BILLING_ENABLED) "₺49,99" else "")
    override val coffeeFormattedPrice: StateFlow<String> = _coffeeFormattedPrice.asStateFlow()

    private val _events = MutableSharedFlow<BillingEvent>(extraBufferCapacity = 8)
    override val events: SharedFlow<BillingEvent> = _events.asSharedFlow()

    private val productDetailsMap = mutableMapOf<String, ProductDetails>()

    private val billingClient: BillingClient = BillingClient.newBuilder(context)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build()
        )
        .build()

    init {
        connectIfNeeded()
    }

    private fun connectIfNeeded(onConnected: (() -> Unit)? = null) {
        if (billingClient.isReady) {
            onConnected?.invoke()
            return
        }
        runCatching {
            billingClient.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(result: BillingResult) {
                    if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                        scope.launch {
                            refreshProductDetails()
                            checkOwnedPurchases(silent = true)
                            onConnected?.invoke()
                        }
                    }
                }

                override fun onBillingServiceDisconnected() = Unit
            })
        }
    }

    private suspend fun refreshProductDetails() {
        if (!billingClient.isReady) return
        val productList = listOf(PRODUCT_PRO_LIFETIME, PRODUCT_TIP_COFFEE).map { productId ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(productId)
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
        }
        val params = QueryProductDetailsParams.newBuilder().setProductList(productList).build()
        val detailsResult = billingClient.queryProductDetails(params)
        if (detailsResult.billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
            detailsResult.productDetailsList?.forEach { details ->
                productDetailsMap[details.productId] = details
                val price = details.oneTimePurchaseOfferDetails?.formattedPrice.orEmpty()
                if (details.productId == PRODUCT_PRO_LIFETIME && price.isNotBlank()) {
                    _proFormattedPrice.value = price
                } else if (details.productId == PRODUCT_TIP_COFFEE && price.isNotBlank()) {
                    _coffeeFormattedPrice.value = price
                }
            }
        }
    }

    override suspend fun purchasePro(activity: Activity) {
        val details = productDetailsMap[PRODUCT_PRO_LIFETIME]
        if (billingClient.isReady && details != null) {
            launchBillingFlow(activity, details)
        } else if (BuildConfig.MOCK_BILLING_ENABLED) {
            settingsRepository.setProUnlocked(true)
            _events.emit(BillingEvent.ProPurchased)
        } else {
            connectIfNeeded()
            _events.emit(BillingEvent.Error("Google Play Billing unavailable"))
        }
    }

    override suspend fun tipCoffee(activity: Activity) {
        val details = productDetailsMap[PRODUCT_TIP_COFFEE]
        if (billingClient.isReady && details != null) {
            launchBillingFlow(activity, details)
        } else if (BuildConfig.MOCK_BILLING_ENABLED) {
            _events.emit(BillingEvent.CoffeeTipSent)
        } else {
            connectIfNeeded()
            _events.emit(BillingEvent.Error("Google Play Billing unavailable"))
        }
    }

    private fun launchBillingFlow(activity: Activity, details: ProductDetails) {
        val productDetailsParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
            .build()
        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productDetailsParams))
            .build()
        billingClient.launchBillingFlow(activity, flowParams)
    }

    override suspend fun restorePurchases() {
        if (billingClient.isReady) {
            checkOwnedPurchases(silent = false)
        } else if (BuildConfig.MOCK_BILLING_ENABLED) {
            _events.emit(BillingEvent.PurchasesRestored)
        } else {
            connectIfNeeded {
                scope.launch { checkOwnedPurchases(silent = false) }
            }
        }
    }

    private suspend fun checkOwnedPurchases(silent: Boolean) {
        if (!billingClient.isReady) return
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP)
            .build()
        val result = billingClient.queryPurchasesAsync(params)
        if (result.billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
            var restoredPro = false
            for (purchase in result.purchasesList) {
                if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED) {
                    handleVerifiedPurchase(purchase, emitEvent = false)
                    if (purchase.products.contains(PRODUCT_PRO_LIFETIME)) {
                        restoredPro = true
                    }
                }
            }
            if (restoredPro && !silent) {
                _events.emit(BillingEvent.PurchasesRestored)
            }
        }
    }

    override fun onPurchasesUpdated(
        billingResult: BillingResult,
        purchases: MutableList<Purchase>?
    ) {
        if (billingResult.responseCode == BillingClient.BillingResponseCode.OK && purchases != null) {
            scope.launch {
                for (purchase in purchases) {
                    if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED) {
                        handleVerifiedPurchase(purchase, emitEvent = true)
                    }
                }
            }
        } else if (billingResult.responseCode != BillingClient.BillingResponseCode.USER_CANCELED) {
            scope.launch {
                _events.emit(BillingEvent.Error(billingResult.debugMessage))
            }
        }
    }

    private suspend fun handleVerifiedPurchase(purchase: Purchase, emitEvent: Boolean) {
        if (purchase.products.contains(PRODUCT_PRO_LIFETIME)) {
            if (!purchase.isAcknowledged) {
                val ackParams = AcknowledgePurchaseParams.newBuilder()
                    .setPurchaseToken(purchase.purchaseToken)
                    .build()
                billingClient.acknowledgePurchase(ackParams)
            }
            settingsRepository.setProUnlocked(true)
            if (emitEvent) {
                _events.emit(BillingEvent.ProPurchased)
            }
        }

        if (purchase.products.contains(PRODUCT_TIP_COFFEE)) {
            val consumeParams = ConsumeParams.newBuilder()
                .setPurchaseToken(purchase.purchaseToken)
                .build()
            billingClient.consumePurchase(consumeParams)
            if (emitEvent) {
                _events.emit(BillingEvent.CoffeeTipSent)
            }
        }
    }
}
