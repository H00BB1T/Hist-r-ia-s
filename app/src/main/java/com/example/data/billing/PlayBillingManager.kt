package com.example.data.billing

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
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
import com.example.domain.model.CreditPack
import com.example.domain.model.PlanTier
import com.example.domain.service.BillingPurchaseEvent
import com.example.domain.service.BillingUiSnapshot
import com.example.domain.service.PlayBillingService
import com.example.domain.service.QuotaAndPlanPolicy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

class PlayBillingManager(
    context: Context
) : PlayBillingService, PurchasesUpdatedListener {

    companion object {
        private const val TAG = "PlayBillingManager"

        fun subscriptionProductIds(): List<String> =
            PlanTier.entries.mapNotNull { it.playProductId }

        fun inAppProductIds(): List<String> =
            QuotaAndPlanPolicy.creditPacks.map { it.playProductId }

        fun obfuscateUserId(userId: String): String {
            if (userId.isBlank()) return ""
            val digest = MessageDigest.getInstance("SHA-256").digest(userId.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }.take(64)
        }
    }

    private val appContext = context.applicationContext

    private val _state = MutableStateFlow(BillingUiSnapshot())
    override val state: StateFlow<BillingUiSnapshot> = _state.asStateFlow()

    private val _events = MutableSharedFlow<BillingPurchaseEvent>(extraBufferCapacity = 24)
    override val events: Flow<BillingPurchaseEvent> = _events.asSharedFlow()

    private val subDetailsCache = ConcurrentHashMap<String, ProductDetails>()
    private val inAppDetailsCache = ConcurrentHashMap<String, ProductDetails>()
    private val requestedAnnualByProductId = ConcurrentHashMap<String, Boolean>()
    private val processingTokens = ConcurrentHashMap.newKeySet<String>()

    @Volatile
    private var currentUserId: String = ""

    @Volatile
    private var activeSubProductId: String? = null

    @Volatile
    private var activeSubPurchaseToken: String? = null

    @Volatile
    private var isConnecting = false

    private val billingClient: BillingClient = BillingClient.newBuilder(appContext)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .enablePrepaidPlans()
                .build()
        )
        .enableAutoServiceReconnection()
        .build()

    override fun startConnection(userId: String) {
        currentUserId = userId
        if (billingClient.isReady) {
            refreshCatalogAndPurchases()
            return
        }
        if (isConnecting) return
        isConnecting = true

        runCatching {
            billingClient.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(billingResult: BillingResult) {
                    isConnecting = false
                    if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                        _state.update {
                            it.copy(
                                isBillingAvailable = true,
                                statusMessage = "Conectado à Google Play Billing."
                            )
                        }
                        refreshCatalogAndPurchases()
                    } else {
                        Log.w(TAG, "Billing setup failed: ${billingResult.responseCode} ${billingResult.debugMessage}")
                        _state.update {
                            it.copy(
                                isBillingAvailable = false,
                                statusMessage = "Google Play Billing indisponível neste dispositivo (${billingResult.responseCode})."
                            )
                        }
                    }
                }

                override fun onBillingServiceDisconnected() {
                    isConnecting = false
                    _state.update {
                        it.copy(
                            isBillingAvailable = false,
                            statusMessage = "Conexão com a Google Play interrompida. Tentando reconectar..."
                        )
                    }
                }
            })
        }.onFailure { e ->
            isConnecting = false
            Log.w(TAG, "Unable to start Play Billing connection: ${e.message}")
            _state.update {
                it.copy(
                    isBillingAvailable = false,
                    statusMessage = "Google Play Billing não disponível no ambiente atual."
                )
            }
        }
    }

    override fun refreshCatalogAndPurchases() {
        if (!billingClient.isReady) {
            if (currentUserId.isNotBlank()) startConnection(currentUserId)
            return
        }
        querySubscriptionProducts()
        queryInAppProducts()
        queryActivePurchases()
    }

    private fun querySubscriptionProducts() {
        val productList = subscriptionProductIds().map { productId ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(productId)
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
        }
        if (productList.isEmpty()) return

        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(productList)
            .build()

        billingClient.queryProductDetailsAsync(params) { billingResult, productDetailsResult ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                val detailsList = productDetailsResult.productDetailsList
                val priceMap = _state.value.planPriceLabels.toMutableMap()
                detailsList.forEach { details ->
                    subDetailsCache[details.productId] = details
                    val tier = PlanTier.fromPlayProductId(details.productId) ?: return@forEach
                    val offers = details.subscriptionOfferDetails.orEmpty()
                    offers.forEach { offer ->
                        val formatted = offer.pricingPhases.pricingPhaseList.lastOrNull()?.formattedPrice
                        if (!formatted.isNullOrBlank()) {
                            if (isAnnualOffer(offer)) {
                                priceMap["${tier.name}_ANNUAL"] = "$formatted / ano"
                            } else {
                                priceMap["${tier.name}_MONTHLY"] = "$formatted / mês"
                            }
                        }
                    }
                }
                _state.update {
                    it.copy(
                        isBillingAvailable = true,
                        isCatalogLoaded = subDetailsCache.isNotEmpty() || inAppDetailsCache.isNotEmpty(),
                        planPriceLabels = priceMap,
                        statusMessage = if (detailsList.isEmpty()) {
                            "Produtos ainda não publicados no Google Play Console."
                        } else {
                            "Preços sincronizados com a Google Play."
                        }
                    )
                }
            } else {
                Log.w(TAG, "querySubscriptionProducts error: ${billingResult.responseCode} ${billingResult.debugMessage}")
            }
        }
    }

    private fun queryInAppProducts() {
        val productList = inAppProductIds().map { productId ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(productId)
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
        }
        if (productList.isEmpty()) return

        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(productList)
            .build()

        billingClient.queryProductDetailsAsync(params) { billingResult, productDetailsResult ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                val detailsList = productDetailsResult.productDetailsList
                val priceMap = _state.value.packPriceLabels.toMutableMap()
                detailsList.forEach { details ->
                    inAppDetailsCache[details.productId] = details
                    val pack = QuotaAndPlanPolicy.creditPacks.firstOrNull { it.playProductId == details.productId }
                        ?: return@forEach
                    val formatted = details.oneTimePurchaseOfferDetails?.formattedPrice
                        ?: details.oneTimePurchaseOfferDetailsList?.firstOrNull()?.formattedPrice
                    if (!formatted.isNullOrBlank()) {
                        priceMap[pack.id] = formatted
                    }
                }
                _state.update {
                    it.copy(
                        isBillingAvailable = true,
                        isCatalogLoaded = subDetailsCache.isNotEmpty() || inAppDetailsCache.isNotEmpty(),
                        packPriceLabels = priceMap
                    )
                }
            } else {
                Log.w(TAG, "queryInAppProducts error: ${billingResult.responseCode} ${billingResult.debugMessage}")
            }
        }
    }

    private fun queryActivePurchases() {
        billingClient.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build()
        ) { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                if (purchases.isEmpty()) {
                    activeSubProductId = null
                    activeSubPurchaseToken = null
                    _state.update { it.copy(activeSubscriptionProductId = null) }
                    _events.tryEmit(BillingPurchaseEvent.NoActiveSubscription)
                } else {
                    purchases.forEach { handlePurchase(it) }
                }
            }
        }

        billingClient.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build()
        ) { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                purchases.forEach { handlePurchase(it) }
            }
        }
    }

    override fun launchSubscriptionPurchase(
        activity: Activity?,
        tier: PlanTier,
        annualBilling: Boolean,
        userId: String
    ) {
        currentUserId = userId
        if (tier == PlanTier.FREE) {
            openSubscriptionManagement(activity, tier)
            return
        }
        val productId = tier.playProductId ?: return
        if (activity == null) {
            _events.tryEmit(BillingPurchaseEvent.Error("Não foi possível abrir a janela da Google Play."))
            return
        }
        if (!billingClient.isReady) {
            startConnection(userId)
            _events.tryEmit(
                BillingPurchaseEvent.Error(
                    "Conectando à Google Play Store. Tente novamente em instantes."
                )
            )
            return
        }

        val details = subDetailsCache[productId]
        if (details == null) {
            refreshCatalogAndPurchases()
            _events.tryEmit(
                BillingPurchaseEvent.Error(
                    "Assinatura '$productId' não encontrada na Google Play. " +
                        "Cadastre os IDs no Google Play Console e teste via Faixa de Teste Interno."
                )
            )
            return
        }

        val offers = details.subscriptionOfferDetails.orEmpty()
        val chosenOffer = offers.firstOrNull { isAnnualOffer(it) == annualBilling } ?: offers.firstOrNull()
        if (chosenOffer == null) {
            _events.tryEmit(
                BillingPurchaseEvent.Error("Nenhuma oferta de assinatura ativa encontrada para $productId.")
            )
            return
        }

        requestedAnnualByProductId[productId] = annualBilling

        val productParamsBuilder = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
            .setOfferToken(chosenOffer.offerToken)

        val flowBuilder = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParamsBuilder.build()))

        val obfuscatedId = obfuscateUserId(userId)
        if (obfuscatedId.isNotBlank()) {
            flowBuilder.setObfuscatedAccountId(obfuscatedId)
        }

        val oldToken = activeSubPurchaseToken
        val oldProductId = activeSubProductId
        if (!oldToken.isNullOrBlank() && !oldProductId.isNullOrBlank() && oldProductId != productId) {
            flowBuilder.setSubscriptionUpdateParams(
                BillingFlowParams.SubscriptionUpdateParams.newBuilder()
                    .setOldPurchaseToken(oldToken)
                    .setSubscriptionReplacementMode(
                        BillingFlowParams.SubscriptionUpdateParams.ReplacementMode.WITH_TIME_PRORATION
                    )
                    .build()
            )
        }

        val launchResult = billingClient.launchBillingFlow(activity, flowBuilder.build())
        if (launchResult.responseCode != BillingClient.BillingResponseCode.OK) {
            _events.tryEmit(
                BillingPurchaseEvent.Error(
                    mapBillingError(launchResult.responseCode, launchResult.debugMessage)
                )
            )
        }
    }

    override fun launchCreditPackPurchase(
        activity: Activity?,
        pack: CreditPack,
        userId: String
    ) {
        currentUserId = userId
        if (activity == null) {
            _events.tryEmit(BillingPurchaseEvent.Error("Não foi possível abrir a janela da Google Play."))
            return
        }
        if (!billingClient.isReady) {
            startConnection(userId)
            _events.tryEmit(
                BillingPurchaseEvent.Error("Conectando à Google Play Store. Tente novamente em instantes.")
            )
            return
        }

        val details = inAppDetailsCache[pack.playProductId]
        if (details == null) {
            refreshCatalogAndPurchases()
            _events.tryEmit(
                BillingPurchaseEvent.Error(
                    "Produto '${pack.playProductId}' não encontrado na Google Play. " +
                        "Cadastre-o no Google Play Console e publique na Faixa de Teste Interno."
                )
            )
            return
        }

        val productParamsBuilder = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)

        val multiOfferToken = details.oneTimePurchaseOfferDetailsList
            ?.firstOrNull()
            ?.offerToken
            ?.takeIf { it.isNotBlank() }
        if (details.oneTimePurchaseOfferDetails == null && multiOfferToken != null) {
            productParamsBuilder.setOfferToken(multiOfferToken)
        }

        val flowBuilder = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParamsBuilder.build()))

        val obfuscatedId = obfuscateUserId(userId)
        if (obfuscatedId.isNotBlank()) {
            flowBuilder.setObfuscatedAccountId(obfuscatedId)
        }

        val launchResult = billingClient.launchBillingFlow(activity, flowBuilder.build())
        if (launchResult.responseCode != BillingClient.BillingResponseCode.OK) {
            _events.tryEmit(
                BillingPurchaseEvent.Error(
                    mapBillingError(launchResult.responseCode, launchResult.debugMessage)
                )
            )
        }
    }

    override fun openSubscriptionManagement(activity: Activity?, tier: PlanTier) {
        val sku = tier.playProductId ?: activeSubProductId
        val pkg = appContext.packageName
        val url = if (!sku.isNullOrBlank()) {
            "https://play.google.com/store/account/subscriptions?sku=$sku&package=$pkg"
        } else {
            "https://play.google.com/store/account/subscriptions?package=$pkg"
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            if (activity == null) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            (activity ?: appContext).startActivity(intent)
        }.onFailure {
            _events.tryEmit(
                BillingPurchaseEvent.Error(
                    "Abra a Google Play Store > Pagamentos e assinaturas > Assinaturas para gerenciar seu plano."
                )
            )
        }
    }

    override fun onPurchasesUpdated(billingResult: BillingResult, purchases: MutableList<Purchase>?) {
        when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                purchases?.forEach { handlePurchase(it) }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                _events.tryEmit(BillingPurchaseEvent.Pending("Compra cancelada pelo usuário."))
            }
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                queryActivePurchases()
            }
            else -> {
                _events.tryEmit(
                    BillingPurchaseEvent.Error(
                        mapBillingError(billingResult.responseCode, billingResult.debugMessage)
                    )
                )
            }
        }
    }

    private fun handlePurchase(purchase: Purchase) {
        when (purchase.purchaseState) {
            Purchase.PurchaseState.PENDING -> {
                _events.tryEmit(
                    BillingPurchaseEvent.Pending(
                        "Pagamento pendente de confirmação na Google Play (ex.: Pix ou boleto). Os benefícios serão liberados assim que concluir."
                    )
                )
                return
            }
            Purchase.PurchaseState.PURCHASED -> Unit
            else -> return
        }

        val token = purchase.purchaseToken
        if (!processingTokens.add(token)) return

        val matchedSubTier = purchase.products.firstNotNullOfOrNull { PlanTier.fromPlayProductId(it) }
        if (matchedSubTier != null) {
            val productId = matchedSubTier.playProductId.orEmpty()
            activeSubProductId = productId
            activeSubPurchaseToken = token
            _state.update { it.copy(activeSubscriptionProductId = productId) }
            val annual = requestedAnnualByProductId[productId] ?: false

            if (purchase.isAcknowledged) {
                processingTokens.remove(token)
                _events.tryEmit(
                    BillingPurchaseEvent.SubscriptionActivated(
                        tier = matchedSubTier,
                        annualBilling = annual,
                        purchaseToken = token
                    )
                )
            } else {
                val ackParams = AcknowledgePurchaseParams.newBuilder()
                    .setPurchaseToken(token)
                    .build()
                billingClient.acknowledgePurchase(ackParams) { ackResult ->
                    processingTokens.remove(token)
                    if (ackResult.responseCode == BillingClient.BillingResponseCode.OK) {
                        _events.tryEmit(
                            BillingPurchaseEvent.SubscriptionActivated(
                                tier = matchedSubTier,
                                annualBilling = annual,
                                purchaseToken = token
                            )
                        )
                    } else {
                        _events.tryEmit(
                            BillingPurchaseEvent.Error(
                                "Erro ao confirmar assinatura na Google Play (${ackResult.responseCode})."
                            )
                        )
                    }
                }
            }
            return
        }

        val matchedPack = purchase.products.firstNotNullOfOrNull { prodId ->
            QuotaAndPlanPolicy.creditPacks.firstOrNull { it.playProductId == prodId }
        }
        if (matchedPack != null) {
            val consumeParams = ConsumeParams.newBuilder()
                .setPurchaseToken(token)
                .build()
            billingClient.consumeAsync(consumeParams) { consumeResult, _ ->
                processingTokens.remove(token)
                if (consumeResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    val qty = purchase.quantity.coerceAtLeast(1)
                    _events.tryEmit(
                        BillingPurchaseEvent.CreditPackPurchased(
                            packId = matchedPack.id,
                            credits = matchedPack.imageCredits * qty,
                            priceBrl = matchedPack.priceBrl * qty,
                            title = if (qty > 1) "${matchedPack.title} (x$qty)" else matchedPack.title,
                            purchaseToken = token
                        )
                    )
                } else {
                    _events.tryEmit(
                        BillingPurchaseEvent.Error(
                            "Falha ao consumir pacote de créditos (${consumeResult.responseCode})."
                        )
                    )
                }
            }
        } else {
            processingTokens.remove(token)
        }
    }

    private fun isAnnualOffer(offer: ProductDetails.SubscriptionOfferDetails): Boolean {
        val baseId = offer.basePlanId
        if (baseId.contains("anual", ignoreCase = true) || baseId.contains("annual", ignoreCase = true)) {
            return true
        }
        return offer.pricingPhases.pricingPhaseList.any {
            it.billingPeriod.contains("P1Y", ignoreCase = true)
        }
    }

    private fun mapBillingError(code: Int, debugMessage: String): String = when (code) {
        BillingClient.BillingResponseCode.BILLING_UNAVAILABLE ->
            "Google Play Billing indisponível neste dispositivo ou conta."
        BillingClient.BillingResponseCode.ITEM_UNAVAILABLE ->
            "Produto indisponível no Google Play Console. Publique o app no Teste Interno para testar compras."
        BillingClient.BillingResponseCode.DEVELOPER_ERROR ->
            "Configuração de faturamento pendente no Google Play Console ($debugMessage)."
        BillingClient.BillingResponseCode.SERVICE_DISCONNECTED,
        BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE,
        BillingClient.BillingResponseCode.NETWORK_ERROR ->
            "Sem conexão com a Google Play Store. Verifique sua internet."
        else -> "Erro no Google Play Billing ($code): ${debugMessage.ifBlank { "tente novamente" }}"
    }

    override fun release() {
        runCatching { billingClient.endConnection() }
    }
}
