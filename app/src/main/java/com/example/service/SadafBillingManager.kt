package com.example.service

import android.app.Activity
import android.content.Context
import android.util.Log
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class PlayBillingConnectionState {
    IDLE,
    CONNECTING,
    READY,
    UNAVAILABLE
}

data class SadafSupportTier(
    val productId: String,
    val titleArabic: String,
    val subtitleArabic: String,
    val suggestedPriceLabel: String,
    val badgeArabic: String
)

data class SadafBillingUiState(
    val connectionState: PlayBillingConnectionState = PlayBillingConnectionState.IDLE,
    val livePrices: Map<String, String> = emptyMap(),
    val loadedProductIds: Set<String> = emptySet(),
    val isProcessingPurchase: Boolean = false,
    val thankYouMessage: String? = null,
    val statusMessage: String? = null
)

/**
 * Official Google Play Billing Library v7 manager for voluntary one-time support
 * contributions in «سَدْف». Uses consumable INAPP products so supporters can contribute
 * voluntarily anytime while keeping 100% of app features free and unlocked.
 */
class SadafBillingManager(context: Context) {

    private val appContext = context.applicationContext
    private val _uiState = MutableStateFlow(SadafBillingUiState())
    val uiState: StateFlow<SadafBillingUiState> = _uiState.asStateFlow()

    private val productDetailsById = mutableMapOf<String, ProductDetails>()

    private val purchasesUpdatedListener = PurchasesUpdatedListener { billingResult, purchases ->
        when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                if (!purchases.isNullOrEmpty()) {
                    purchases.forEach { handlePurchase(it) }
                } else {
                    _uiState.update { it.copy(isProcessingPurchase = false) }
                }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                _uiState.update {
                    it.copy(
                        isProcessingPurchase = false,
                        statusMessage = "تم إلغاء عملية المساهمة — بارك الله فيك وشكراً لاهتمامك."
                    )
                }
            }
            else -> {
                Log.w(TAG, "Purchase update failed: ${billingResult.responseCode} ${billingResult.debugMessage}")
                _uiState.update {
                    it.copy(
                        isProcessingPurchase = false,
                        statusMessage = "تعذر إتمام العملية عبر Google Play حالياً (${billingResult.responseCode})."
                    )
                }
            }
        }
    }

    private val billingClient: BillingClient = BillingClient.newBuilder(appContext)
        .setListener(purchasesUpdatedListener)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build()
        )
        .build()

    fun connectAndQueryProducts() {
        if (billingClient.isReady) {
            querySupportProducts()
            queryPendingPurchases()
            return
        }
        _uiState.update {
            it.copy(
                connectionState = PlayBillingConnectionState.CONNECTING,
                statusMessage = null
            )
        }
        runCatching {
            billingClient.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(billingResult: BillingResult) {
                    if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                        _uiState.update {
                            it.copy(connectionState = PlayBillingConnectionState.READY)
                        }
                        querySupportProducts()
                        queryPendingPurchases()
                    } else {
                        Log.w(TAG, "Billing setup unavailable: ${billingResult.responseCode} ${billingResult.debugMessage}")
                        _uiState.update {
                            it.copy(
                                connectionState = PlayBillingConnectionState.UNAVAILABLE,
                                statusMessage = "فوترة Google Play ستتفعل تلقائياً عند تثبيت التطبيق من متجر Google Play وتفعيل منتجات الدعم في لوحة المطور."
                            )
                        }
                    }
                }

                override fun onBillingServiceDisconnected() {
                    _uiState.update { it.copy(connectionState = PlayBillingConnectionState.IDLE) }
                }
            })
        }.onFailure { err ->
            Log.w(TAG, "Unable to initialize BillingClient", err)
            _uiState.update {
                it.copy(
                    connectionState = PlayBillingConnectionState.UNAVAILABLE,
                    statusMessage = "خدمات Google Play غير متوفرة على هذا الجهاز حالياً."
                )
            }
        }
    }

    private fun querySupportProducts() {
        val productList = SUPPORT_TIERS.map { tier ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(tier.productId)
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
        }
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(productList)
            .build()

        billingClient.queryProductDetailsAsync(params) { billingResult, detailsList ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                val priceMap = mutableMapOf<String, String>()
                val ids = mutableSetOf<String>()
                detailsList.forEach { details ->
                    productDetailsById[details.productId] = details
                    ids.add(details.productId)
                    val formattedPrice = details.oneTimePurchaseOfferDetails?.formattedPrice
                    if (!formattedPrice.isNullOrBlank()) {
                        priceMap[details.productId] = formattedPrice
                    }
                }
                _uiState.update {
                    it.copy(
                        livePrices = priceMap,
                        loadedProductIds = ids,
                        statusMessage = if (ids.isEmpty()) {
                            "بوابة Google Play متصلة بنجاح؛ بانتظار إنشاء معرّفات باقات الدعم في Google Play Console لتظهر الأسعار المباشرة."
                        } else null
                    )
                }
            } else {
                Log.w(TAG, "queryProductDetailsAsync error: ${billingResult.responseCode}")
            }
        }
    }

    private fun queryPendingPurchases() {
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP)
            .build()
        billingClient.queryPurchasesAsync(params) { billingResult, purchases ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                purchases.forEach { handlePurchase(it) }
            }
        }
    }

    fun launchSupportPurchase(activity: Activity, productId: String): Boolean {
        val details = productDetailsById[productId]
        if (!billingClient.isReady || details == null) {
            _uiState.update {
                it.copy(
                    statusMessage = "هذه الباقة ($productId) ستصبح جاهزة للدفع الفوري عبر Google Play بمجرد تفعيلها في Play Console."
                )
            }
            return false
        }
        val productDetailsParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
            .build()
        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productDetailsParams))
            .build()
        _uiState.update { it.copy(isProcessingPurchase = true, statusMessage = null) }
        val result = billingClient.launchBillingFlow(activity, flowParams)
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            _uiState.update {
                it.copy(
                    isProcessingPurchase = false,
                    statusMessage = "تعذر فتح نافذة الدفع من Google Play (${result.responseCode})."
                )
            }
            return false
        }
        return true
    }

    private fun handlePurchase(purchase: Purchase) {
        if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED) {
            val consumeParams = ConsumeParams.newBuilder()
                .setPurchaseToken(purchase.purchaseToken)
                .build()
            billingClient.consumeAsync(consumeParams) { consumeResult, _ ->
                if (consumeResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    _uiState.update {
                        it.copy(
                            isProcessingPurchase = false,
                            thankYouMessage = "جزاك الله خيراً وتقبّل الله منك! تم استلام مساهمتك الكريمة عبر Google Play بنجاح، وجعلها الله في ميزان حسناتك صدقة جارية. 🤍"
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            isProcessingPurchase = false,
                            statusMessage = "تم استلام الدفع بنجاح وجارٍ تأكيده مع Google Play."
                        )
                    }
                }
            }
        } else if (purchase.purchaseState == Purchase.PurchaseState.PENDING) {
            _uiState.update {
                it.copy(
                    isProcessingPurchase = false,
                    statusMessage = "مساهمتك قيد الانتظار لدى Google Play وسيتم تأكيدها فور اكتمال الدفع."
                )
            }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(thankYouMessage = null, statusMessage = null) }
    }

    fun release() {
        runCatching {
            if (billingClient.isReady) {
                billingClient.endConnection()
            }
        }
    }

    companion object {
        private const val TAG = "SadafBillingManager"

        val SUPPORT_TIERS: List<SadafSupportTier> = listOf(
            SadafSupportTier(
                productId = "sadaf_support_tier_1",
                titleArabic = "مساهمة نور",
                subtitleArabic = "دعم رمزي يعين على استمرار الخوادم دون إعلانات",
                suggestedPriceLabel = "$1.99",
                badgeArabic = "رمزية"
            ),
            SadafSupportTier(
                productId = "sadaf_support_tier_2",
                titleArabic = "مساهمة بركة",
                subtitleArabic = "المساهمة في استضافة تلاوات 80 قارئاً والمصحف",
                suggestedPriceLabel = "$4.99",
                badgeArabic = "الأكثر اختياراً"
            ),
            SadafSupportTier(
                productId = "sadaf_support_tier_3",
                titleArabic = "مساهمة أثر",
                subtitleArabic = "دعم تطوير ميزات الحفظ والمكتبة الشرعية المستمر",
                suggestedPriceLabel = "$9.99",
                badgeArabic = "أثر مستدام"
            ),
            SadafSupportTier(
                productId = "sadaf_support_tier_4",
                titleArabic = "راعي صدقة سَدْف",
                subtitleArabic = "مساهمة كريمة لإبقاء سَدْف مجانياً وخالياً من الإعلانات للجميع",
                suggestedPriceLabel = "$24.99",
                badgeArabic = "رعاية كريمة"
            )
        )
    }
}
