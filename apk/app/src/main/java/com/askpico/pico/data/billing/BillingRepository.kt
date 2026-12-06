package com.askpico.pico.data.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.askpico.pico.data.Plan
import com.askpico.pico.data.net.ApiRoutes
import com.askpico.pico.data.remote.VerifyPurchaseRequest
import com.askpico.pico.data.remote.VerifyPurchaseResponse
import com.askpico.pico.data.remote.apiJson
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Play Billing (spec 3.7, 9.4):
 * - products: go_weekly (PKR 299/week), pro_monthly (PKR 1,499/month). Team stays disabled.
 * - a plan shows active ONLY after the backend verifies the purchase token,
 * - restore purchases re-queries and re-verifies,
 * - no NayaPay/QR/website/coupon anywhere on Android,
 * - early-buyer PKR 999 (M22) is an open owner decision: NOT built. TODO(owner-decision).
 *
 * Backend endpoint is new (spec O3a) and assumed; see ApiRoutes.VERIFY_PURCHASE. TODO(backend).
 */
class BillingRepository(
    private val context: Context,
    private val baseUrl: String,
    private val http: OkHttpClient,
    private val scope: CoroutineScope,
) {
    companion object {
        const val PRODUCT_GO = "go_weekly"
        const val PRODUCT_PRO = "pro_monthly"
    }

    data class State(
        val loading: Boolean = false,
        val products: Map<String, ProductDetails> = emptyMap(),
        /** Verified plan: only what the backend confirmed, never the raw Play purchase. */
        val verifiedPlan: Plan = Plan.GUEST,
        val error: Boolean = false,
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private val json = "application/json; charset=utf-8".toMediaType()

    private val listener = PurchasesUpdatedListener { result, purchases ->
        if (result.responseCode == BillingClient.BillingResponseCode.OK && purchases != null) {
            purchases.forEach { handlePurchase(it) }
        } else if (result.responseCode != BillingClient.BillingResponseCode.USER_CANCELED) {
            _state.value = _state.value.copy(error = true, loading = false)
        } else {
            _state.value = _state.value.copy(loading = false)
        }
    }

    private val client: BillingClient = BillingClient.newBuilder(context.applicationContext)
        .setListener(listener)
        .enablePendingPurchases()
        .build()

    fun connect(onReady: () -> Unit = {}) {
        if (client.isReady) {
            onReady()
            return
        }
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    queryProducts()
                    onReady()
                }
            }
            override fun onBillingServiceDisconnected() = Unit // retried on next action
        })
    }

    private fun queryProducts() {
        val params = QueryProductDetailsParams.newBuilder().setProductList(
            listOf(PRODUCT_GO, PRODUCT_PRO).map { id ->
                QueryProductDetailsParams.Product.newBuilder()
                    .setProductId(id)
                    .setProductType(BillingClient.ProductType.SUBS)
                    .build()
            },
        ).build()
        client.queryProductDetailsAsync(params) { result, details ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                _state.value = _state.value.copy(products = details.associateBy { it.productId })
            }
        }
    }

    fun launchPurchase(activity: Activity, productId: String) {
        _state.value = _state.value.copy(loading = true)
        connect {
            val details = _state.value.products[productId] ?: run {
                _state.value = _state.value.copy(loading = false, error = true)
                return@connect
            }
            val offerToken = details.subscriptionOfferDetails?.firstOrNull()?.offerToken ?: run {
                _state.value = _state.value.copy(loading = false, error = true)
                return@connect
            }
            val params = BillingFlowParams.newBuilder().setProductDetailsParamsList(
                listOf(
                    BillingFlowParams.ProductDetailsParams.newBuilder()
                        .setProductDetails(details)
                        .setOfferToken(offerToken)
                        .build(),
                ),
            ).build()
            client.launchBillingFlow(activity, params)
        }
    }

    /** Restore: re-query active purchases and re-verify each with the backend. */
    fun restorePurchases() {
        _state.value = _state.value.copy(loading = true)
        connect {
            client.queryPurchasesAsync(
                QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build(),
            ) { result, purchases ->
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    if (purchases.isEmpty()) {
                        _state.value = _state.value.copy(loading = false)
                    }
                    purchases.forEach { handlePurchase(it) }
                } else {
                    _state.value = _state.value.copy(loading = false, error = true)
                }
            }
        }
    }

    private fun handlePurchase(purchase: Purchase) {
        if (purchase.purchaseState != Purchase.PurchaseState.PURCHASED) {
            _state.value = _state.value.copy(loading = false)
            return
        }
        val productId = purchase.products.firstOrNull() ?: return
        if (!purchase.isAcknowledged) {
            client.acknowledgePurchase(
                AcknowledgePurchaseParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build(),
            ) { }
        }
        scope.launch {
            val plan = verifyWithBackend(purchase.purchaseToken, productId)
            _state.value = _state.value.copy(
                loading = false,
                verifiedPlan = plan ?: _state.value.verifiedPlan,
                error = plan == null,
            )
        }
    }

    /** Plan activates ONLY after the backend confirms. Assumed route, spec O3a. TODO(backend). */
    suspend fun verifyWithBackend(purchaseToken: String, productId: String): Plan? = withContext(Dispatchers.IO) {
        val payload = apiJson.encodeToString(VerifyPurchaseRequest.serializer(), VerifyPurchaseRequest(purchaseToken, productId))
        val request = Request.Builder().url(baseUrl + ApiRoutes.VERIFY_PURCHASE).post(payload.toRequestBody(json)).build()
        runCatching {
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@runCatching null
                val parsed = runCatching {
                    apiJson.decodeFromString(VerifyPurchaseResponse.serializer(), response.body?.string().orEmpty())
                }.getOrNull() ?: return@runCatching null
                if (!parsed.ok) return@runCatching null
                when (parsed.plan?.lowercase() ?: productId) {
                    "pro", PRODUCT_PRO -> Plan.PRO
                    "go", PRODUCT_GO -> Plan.GO
                    else -> null
                }
            }
        }.getOrNull()
    }

    fun destroy() {
        runCatching { client.endConnection() }
    }
}
