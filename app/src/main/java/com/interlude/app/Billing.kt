package com.interlude.app

import android.app.Activity
import android.content.Context
import android.util.Log
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * In-app tips through Google Play Billing, for the Play Store build (see SHOW_DONATE_LINK in Support.kt).
 * Tips are "consumable": Google lets the same person buy one again, rather than treating it as owned forever.
 *
 * IMPORTANT — set these up in Play Console before this works, and read the note at the bottom of this file:
 *   1. Play Console > Monetize > Products > In-app products. Create products with these exact IDs:
 *        tip_small, tip_medium, tip_large
 *      Give each a price and description (e.g. "Small tip", "Medium tip", "Large tip").
 *   2. Your app must be uploaded to at least an internal test track before products are purchasable.
 *   3. Testers must be added under License testing in Play Console to test without being charged for real.
 */
object Billing {
    val TIP_IDS = listOf("tip_small", "tip_medium", "tip_large")

    data class Tip(val productId: String, val title: String, val price: String)

    private var client: BillingClient? = null
    private val _tips = MutableStateFlow<List<Tip>>(emptyList())
    val tips: StateFlow<List<Tip>> = _tips.asStateFlow()
    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    private val purchasesListener = PurchasesUpdatedListener { result, purchases ->
        if (result.responseCode == BillingClient.BillingResponseCode.OK && purchases != null) {
            purchases.forEach { handlePurchase(it) }
        }
    }

    fun start(ctx: Context) {
        if (client != null) return
        val c = BillingClient.newBuilder(ctx.applicationContext)
            .setListener(purchasesListener)
            .enablePendingPurchases()
            .build()
        client = c
        c.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                _ready.value = result.responseCode == BillingClient.BillingResponseCode.OK
                if (_ready.value) {
                    loadProducts(ctx)
                    restorePending(ctx)
                }
            }
            override fun onBillingServiceDisconnected() {
                _ready.value = false
            }
        })
    }

    private fun loadProducts(ctx: Context) {
        val c = client ?: return
        val list = TIP_IDS.map {
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(it)
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
        }
        val params = QueryProductDetailsParams.newBuilder().setProductList(list).build()
        c.queryProductDetailsAsync(params) { result, details ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                _tips.value = details.mapNotNull { d ->
                    val price = d.oneTimePurchaseOfferDetails?.formattedPrice ?: return@mapNotNull null
                    Tip(d.productId, d.name, price)
                }.sortedBy { TIP_IDS.indexOf(it.productId) }
                productDetailsCache = details.associateBy { it.productId }
            }
        }
    }

    private var productDetailsCache: Map<String, ProductDetails> = emptyMap()

    fun launchPurchase(activity: Activity, productId: String) {
        val c = client ?: return
        val details = productDetailsCache[productId] ?: return
        val params = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(
                listOf(
                    BillingFlowParams.ProductDetailsParams.newBuilder()
                        .setProductDetails(details)
                        .build()
                )
            )
            .build()
        c.launchBillingFlow(activity, params)
    }

    /** Consumable tips left over from a crash or a closed app get finished here, so they never get stuck. */
    private fun restorePending(ctx: Context) {
        val c = client ?: return
        c.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build()) { _, purchases ->
            purchases.forEach { handlePurchase(it) }
        }
    }

    private fun handlePurchase(purchase: Purchase) {
        val c = client ?: return
        if (purchase.purchaseState != Purchase.PurchaseState.PURCHASED) return
        // Grant and save the perks first. If the app dies after Play consumes the tip, the user keeps what they paid for.
        Store.setSupporter(true)
        if (!purchase.isAcknowledged) {
            c.acknowledgePurchase(
                AcknowledgePurchaseParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build()
            ) { }
        }
        // Consume it so the same tip can be bought again later. A failed consume is retried by restorePending().
        c.consumeAsync(
            ConsumeParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build()
        ) { _, _ -> }
    }

    fun end() {
        client?.endConnection()
        client = null
        _ready.value = false
    }
}

/*
 * NOTE ON TESTING: this file uses Google's Play Billing library (com.android.billingclient:billing-ktx),
 * which is downloaded from Google's servers. I could not reach those servers to compile-check this file,
 * so please build it in Android Studio and send me any red errors. The shape of the calls follows
 * Play Billing Library 7's documented API as of my knowledge cutoff, but Google does change this library,
 * so double check against developer.android.com/google/play/billing/integrate if Android Studio flags anything.
 */
