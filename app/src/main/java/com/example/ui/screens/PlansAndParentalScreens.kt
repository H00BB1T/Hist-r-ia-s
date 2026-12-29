package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.domain.model.AccountTransaction
import com.example.domain.model.ContentReport
import com.example.domain.model.CreditPack
import com.example.domain.model.PlanTier
import com.example.domain.model.RemotePlanConfig
import com.example.domain.model.ReportStatus
import com.example.domain.model.UserAccount
import com.example.domain.service.BillingUiSnapshot
import com.example.domain.service.QuotaAndPlanPolicy
import com.example.ui.viewmodel.HistoriasMainUiState
import java.util.Locale

@Composable
fun PlansAndCreditsScreen(
    account: UserAccount?,
    planConfig: RemotePlanConfig,
    transactions: List<AccountTransaction>,
    parentalUnlocked: Boolean,
    billingState: BillingUiSnapshot = BillingUiSnapshot(),
    onRequestUnlock: () -> Unit,
    onSubscribePlan: (PlanTier, Boolean) -> Unit,
    onManageSubscription: (PlanTier) -> Unit = {},
    onBuyCreditPack: (CreditPack) -> Unit,
    onRestorePurchases: () -> Unit = {},
    onEarnImagesWithAds: () -> Unit = {},
    onBack: () -> Unit
) {
    var annualBilling by remember { mutableStateOf(false) }
    var pendingPlanChange by remember { mutableStateOf<PlanTier?>(null) }
    var pendingCreditPack by remember { mutableStateOf<CreditPack?>(null) }

    if (!parentalUnlocked) {
        ParentalGatePrompt(
            title = "Área Exclusiva dos Responsáveis",
            subtitle = "Para proteger as crianças, planos, assinaturas e compras de créditos exigem o PIN parental.",
            onUnlockClick = onRequestUnlock,
            onBack = onBack
        )
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("plans_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Planos e Créditos", style = MaterialTheme.typography.displaySmall)
                    Text(
                        "Assinaturas e créditos via Google Play Billing",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Voltar", maxLines = 1, softWrap = false)
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (billingState.isCatalogLoaded) {
                                "Google Play Store conectada"
                            } else {
                                "Status da Google Play Store"
                            },
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            text = billingState.statusMessage
                                ?: "Valores finais e cobrança confirmados diretamente pelo checkout da Google Play.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = onRestorePurchases,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("restore_purchases_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Restaurar", maxLines = 1, softWrap = false)
                    }
                }
            }
        }

        // Billing cycle toggle
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Cobrança Anual (20% de desconto)", style = MaterialTheme.typography.titleSmall)
                        Text(
                            if (annualBilling) "Exibindo valores anuais" else "Exibindo valores mensais",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Switch(
                        checked = annualBilling,
                        onCheckedChange = { annualBilling = it }
                    )
                }
            }
        }

        // Plan comparison cards
        items(PlanTier.entries, key = { it.name }) { tier ->
            val quota = QuotaAndPlanPolicy.quotaForTier(tier, planConfig)
            val isCurrent = account?.tierEnum == tier
            val ptBr = Locale.forLanguageTag("pt-BR")
            val priceKey = if (annualBilling) "${tier.name}_ANNUAL" else "${tier.name}_MONTHLY"
            val storePrice = billingState.planPriceLabels[priceKey]
            val priceText = when {
                tier == PlanTier.FREE -> "R$ 0,00"
                !storePrice.isNullOrBlank() -> storePrice
                annualBilling -> String.format(ptBr, "R$ %.2f / ano", tier.annualPriceBrl)
                else -> String.format(ptBr, "R$ %.2f / mês", tier.monthlyPriceBrl)
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isCurrent) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tier.displayName, style = MaterialTheme.typography.headlineSmall)
                            Text(tier.badgeText, style = MaterialTheme.typography.labelMedium)
                        }
                        Text(priceText, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                    }

                    PlanBullet("${quota.weeklyStoryLimit} histórias por semana")
                    PlanBullet("${quota.weeklyImageLimit} ilustrações semanais (${quota.imageResolutionLabel})")
                    PlanBullet("${quota.weeklyNarrationLimit} narrações em voz por semana")
                    PlanBullet(
                        if (quota.weeklyExportLimit < 0) "Exportação PDF/PNG ilimitada (uso justo)"
                        else "Até ${quota.weeklyExportLimit} exportações semanais"
                    )
                    PlanBullet(
                        if (quota.requiresRewardedAdForSounds) {
                            "${quota.maxInteractiveSoundsPerStory} sons por história (com anúncio)"
                        } else {
                            "${quota.maxInteractiveSoundsPerStory} sons por história sem anúncios"
                        }
                    )
                    PlanBullet(
                        when {
                            quota.maxParentRecordings == 0 -> "Voz dos Pais (exclusivo pago)"
                            quota.maxParentRecordings < 0 -> "Voz dos Pais ilimitada (uso justo)"
                            else -> "Voz dos Pais: até ${quota.maxParentRecordings} gravações"
                        }
                    )
                    PlanBullet(
                        if (quota.maxBranchChoicesPerStory == 0) {
                            "Escolha o Caminho (exclusivo pago)"
                        } else {
                            "Escolha o Caminho: ${quota.maxBranchChoicesPerStory}/história"
                        }
                    )
                    PlanBullet("Baú de Personagens: até ${quota.maxSavedCharacters} heróis")
                    PlanBullet(
                        if (quota.weeklyFullStoryAnimationsLimit == 0) {
                            "Animação: ${quota.weeklyChapterAnimationsLimit} cap./sem. (com anúncio)"
                        } else {
                            "Animação: ${quota.weeklyChapterAnimationsLimit} cap. + ${quota.weeklyFullStoryAnimationsLimit} filmes/sem."
                        }
                    )
                    if (tier == PlanTier.FREE) {
                        PlanBullet("Anúncio familiar ao criar histórias")
                        PlanBullet("Extras além da cota via anúncios")
                    } else {
                        PlanBullet("Criação 100% sem anúncios")
                        PlanBullet("Extras opcionais via anúncio premiado")
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = { pendingPlanChange = tier },
                        enabled = !isCurrent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("select_plan_${tier.name}"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            text = when {
                                isCurrent -> "Plano Atual"
                                tier == PlanTier.FREE -> "Cancelar para Gratuito"
                                else -> "Assinar ${tier.displayName}"
                            },
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        // Credit Packs & Rewarded Ads
        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text("Créditos Extras de Ilustração", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Saldo extra atual: ${account?.extraImageCredits ?: 0L} ilustrações",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Desbloquear com Anúncios",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Text(
                            "Escolha quantas ilustrações extras deseja ganhar (1 anúncio = 1 ilustração, em qualquer plano).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.88f)
                        )
                    }
                    OutlinedButton(
                        onClick = onEarnImagesWithAds,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("open_rewarded_ads_pack_button")
                    ) {
                        Icon(Icons.Default.PlayCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Escolher", maxLines = 1, softWrap = false)
                    }
                }
            }
        }

        items(QuotaAndPlanPolicy.creditPacks, key = { it.id }) { pack ->
            val packPriceText = billingState.packPriceLabels[pack.id]
                ?: String.format(Locale.forLanguageTag("pt-BR"), "R$ %.2f", pack.priceBrl)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(pack.title, style = MaterialTheme.typography.titleMedium)
                        Text(pack.subtitle, style = MaterialTheme.typography.bodySmall)
                    }
                    Button(
                        onClick = { pendingCreditPack = pack },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("buy_pack_${pack.id}")
                    ) {
                        Icon(Icons.Default.CreditCard, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            packPriceText,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        // Payment & Ledger History
        item {
            Text("Histórico de Assinaturas e Créditos", style = MaterialTheme.typography.headlineSmall)
        }
        if (transactions.isEmpty()) {
            item {
                Text(
                    "Nenhuma movimentação registrada ainda.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(transactions, key = { it.id }) { tx ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tx.description, style = MaterialTheme.typography.bodyMedium)
                            Text(tx.type, style = MaterialTheme.typography.labelSmall)
                        }
                        Text(
                            String.format(Locale.forLanguageTag("pt-BR"), "R$ %.2f", tx.amountBrl),
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                }
            }
        }
    }

    val confirmTier = pendingPlanChange
    if (confirmTier != null) {
        val ptBr = Locale.forLanguageTag("pt-BR")
        val priceKey = if (annualBilling) "${confirmTier.name}_ANNUAL" else "${confirmTier.name}_MONTHLY"
        val displayPrice = billingState.planPriceLabels[priceKey] ?: String.format(
            ptBr,
            "R$ %.2f",
            if (annualBilling) confirmTier.annualPriceBrl else confirmTier.monthlyPriceBrl
        )
        val cycle = if (annualBilling) "anual" else "mensal"
        AlertDialog(
            onDismissRequest = { pendingPlanChange = null },
            title = {
                Text(
                    if (confirmTier == PlanTier.FREE) "Gerenciar Assinatura na Google Play"
                    else "Assinar ${confirmTier.displayName}"
                )
            },
            text = {
                Text(
                    if (confirmTier == PlanTier.FREE) {
                        "O cancelamento é feito com segurança diretamente nas Assinaturas da Google Play Store. Você manterá o acesso até o fim do ciclo atual."
                    } else {
                        "Ciclo $cycle ($displayPrice). A cobrança será processada com segurança pela Google Play e os benefícios liberados após confirmação."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (confirmTier == PlanTier.FREE) {
                            onManageSubscription(account?.tierEnum ?: PlanTier.FREE)
                        } else {
                            onSubscribePlan(confirmTier, annualBilling)
                        }
                        pendingPlanChange = null
                    },
                    modifier = Modifier.testTag("confirm_plan_change_button")
                ) {
                    Text(
                        if (confirmTier == PlanTier.FREE) "Abrir Google Play"
                        else "Continuar na Google Play"
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingPlanChange = null }) { Text("Cancelar") }
            }
        )
    }

    val confirmPack = pendingCreditPack
    if (confirmPack != null) {
        val ptBr = Locale.forLanguageTag("pt-BR")
        val packPriceText = billingState.packPriceLabels[confirmPack.id]
            ?: String.format(ptBr, "R$ %.2f", confirmPack.priceBrl)
        AlertDialog(
            onDismissRequest = { pendingCreditPack = null },
            title = { Text("Comprar ${confirmPack.title}") },
            text = {
                Text(
                    "Adicionar ${confirmPack.imageCredits} créditos extras de ilustração por $packPriceText via Google Play. " +
                        "Créditos extras não expiram na renovação semanal."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onBuyCreditPack(confirmPack)
                        pendingCreditPack = null
                    },
                    modifier = Modifier.testTag("confirm_credit_pack_button")
                ) {
                    Text("Comprar na Google Play")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingCreditPack = null }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun PlanBullet(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
        Text(text, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun ParentalAndAdminScreen(
    state: HistoriasMainUiState,
    bedtimeDarkMode: Boolean,
    readerFontScale: Float,
    adTestModeEnabled: Boolean = BuildConfig.DEBUG,
    isTestingAd: Boolean = false,
    onToggleBedtimeMode: (Boolean) -> Unit,
    onChangeReaderFontScale: (Float) -> Unit,
    onToggleAdTestMode: (Boolean) -> Unit = {},
    onTestInterstitialAd: () -> Unit = {},
    onTestRewardedAd: () -> Unit = {},
    onOpenAdInspector: () -> Unit = {},
    onVerifyOrSetPin: (String) -> Boolean,
    onChangePin: (String, String) -> Boolean = { _, _ -> false },
    onLockParentalArea: () -> Unit,
    onUpdateParentalControls: (Boolean, Boolean, Boolean) -> Unit,
    onOpenChildProfiles: () -> Unit,
    onOpenPlans: () -> Unit,
    onUpdateRemoteLimits: (RemotePlanConfig) -> Unit,
    onModeratePendingStory: (String, Boolean) -> Unit = { _, _ -> },
    onResolveReport: (ContentReport, Boolean) -> Unit,
    onDeleteAccount: () -> Unit,
    onSignOut: () -> Unit
) {
    val account = state.account
    var showPinDialog by remember { mutableStateOf(false) }
    var showChangePinDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableIntStateOf(0) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Perfil & Controle Parental", style = MaterialTheme.typography.displaySmall)
                    Text(
                        account?.displayName ?: "Responsável",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                AssistChip(
                    onClick = onOpenChildProfiles,
                    label = { Text(state.activeChild?.name ?: "Perfis", maxLines = 1, softWrap = false) }
                )
            }
        }

        // Reading Preferences (accessible to all)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Preferências de Leitura", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Modo Noturno (Contos de Dormir)",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(checked = bedtimeDarkMode, onCheckedChange = onToggleBedtimeMode)
                    }
                    Text("Tamanho da letra no leitor: ${(readerFontScale * 100).toInt()}%")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(0.90f to "P", 1.0f to "M", 1.20f to "G", 1.35f to "GG").forEach { (scale, lbl) ->
                            OutlinedButton(
                                onClick = { onChangeReaderFontScale(scale) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text(lbl, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
        }

        if (state.isAdmin) {
            item {
                TabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Controle Parental", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Painel Admin", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) }
                    )
                }
            }
        }

        if (selectedTab == 0) {
            if (!state.parentalUnlocked) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Lock, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Painel Parental Bloqueado", style = MaterialTheme.typography.titleMedium)
                            }
                            Text(
                                if (account?.parentalPinHash.isNullOrBlank())
                                    "Defina um PIN de 4 dígitos para proteger assinaturas, comunidade e exclusão de dados."
                                else
                                    "Digite seu PIN de responsável para gerenciar privacidade, planos e segurança.",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Button(
                                onClick = { showPinDialog = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("unlock_parental_button")
                            ) {
                                Text(
                                    text = if (account?.parentalPinHash.isNullOrBlank()) "Criar PIN Parental" else "Desbloquear Painel",
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            } else if (account != null) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Controles Parentais & LGPD", style = MaterialTheme.typography.titleMedium)
                                }
                                TextButton(onClick = onLockParentalArea) {
                                    Text("Bloquear", maxLines = 1, softWrap = false)
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Permitir publicar na comunidade", style = MaterialTheme.typography.bodyMedium)
                                    Text("Histórias passam por moderação antes de aparecer", style = MaterialTheme.typography.bodySmall)
                                }
                                Switch(
                                    checked = account.allowCommunityPublishing,
                                    onCheckedChange = {
                                        onUpdateParentalControls(it, account.allowChildPublicBrowsing, account.lgpdConsentAccepted)
                                    }
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Permitir explorar histórias públicas", style = MaterialTheme.typography.bodyMedium)
                                    Text("Exibe biblioteca moderada da comunidade", style = MaterialTheme.typography.bodySmall)
                                }
                                Switch(
                                    checked = account.allowChildPublicBrowsing,
                                    onCheckedChange = {
                                        onUpdateParentalControls(account.allowCommunityPublishing, it, account.lgpdConsentAccepted)
                                    }
                                )
                            }

                            HorizontalDivider()
                            Button(
                                onClick = onOpenPlans,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("parental_open_plans_button")
                            ) {
                                Icon(Icons.Default.Star, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Gerenciar Planos e Créditos", textAlign = TextAlign.Center)
                            }

                            OutlinedButton(
                                onClick = onOpenChildProfiles,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Text("Gerenciar Perfis Infantis", textAlign = TextAlign.Center)
                            }

                            OutlinedButton(
                                onClick = { showChangePinDialog = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("change_pin_button")
                            ) {
                                Text("Alterar PIN Parental", textAlign = TextAlign.Center)
                            }

                            OutlinedButton(
                                onClick = { showPrivacyDialog = true },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Text("Política de Privacidade e Termos (LGPD)", textAlign = TextAlign.Center)
                            }

                            OutlinedButton(
                                onClick = { showDeleteDialog = true },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.DeleteForever, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Excluir Conta e Todos os Dados", textAlign = TextAlign.Center)
                            }
                        }
                    }
                }
            }
        } else {
            // Admin Dashboard
            item {
                AdminDashboardSection(
                    state = state,
                    adTestModeEnabled = adTestModeEnabled,
                    isTestingAd = isTestingAd,
                    onToggleAdTestMode = onToggleAdTestMode,
                    onTestInterstitialAd = onTestInterstitialAd,
                    onTestRewardedAd = onTestRewardedAd,
                    onOpenAdInspector = onOpenAdInspector,
                    onUpdateRemoteLimits = onUpdateRemoteLimits,
                    onModeratePendingStory = onModeratePendingStory,
                    onResolveReport = onResolveReport
                )
            }
        }

        item {
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Sair da Conta Google", textAlign = TextAlign.Center)
            }
        }
    }

    if (showPinDialog) {
        ParentalPinDialog(
            isCreating = account?.parentalPinHash.isNullOrBlank(),
            onDismiss = { showPinDialog = false },
            onSubmit = { pin ->
                if (onVerifyOrSetPin(pin)) {
                    showPinDialog = false
                    true
                } else false
            }
        )
    }

    if (showChangePinDialog) {
        ChangeParentalPinDialog(
            onDismiss = { showChangePinDialog = false },
            onSubmit = { currentPin, newPin ->
                if (onChangePin(currentPin, newPin)) {
                    showChangePinDialog = false
                    true
                } else false
            }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Excluir Conta Permanentemente?") },
            text = {
                Text("Esta ação remove todos os perfis infantis, histórias privadas, personagens salvos, sons, figurinhas e histórico de créditos conforme a LGPD, sem possibilidade de reversão.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        onDeleteAccount()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Excluir Tudo")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Cancelar") }
            }
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text("Privacidade, Termos e Segurança Infantil") },
            text = {
                Text(
                    "1. Coleta mínima: apenas conta Google do responsável e apelido/faixa etária dos perfis infantis.\n" +
                        "2. Zero anúncios personalizados para crianças e zero mensagens privadas entre usuários.\n" +
                        "3. Microfone opcional (Voz dos Pais): gravações ficam salvas de forma privada apenas neste aparelho, nunca enviadas ou compartilhadas.\n" +
                        "4. Personagens fixos, sons interativos e figurinhas sincronizam de forma privada na conta do responsável.\n" +
                        "5. Filtros automáticos bloqueiam PII e temas inadequados antes da geração e publicação.\n" +
                        "6. Exclusão imediata garantida pelo Painel Parental (Art. 18 LGPD)."
                )
            },
            confirmButton = {
                Button(onClick = { showPrivacyDialog = false }) { Text("Fechar") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminDashboardSection(
    state: HistoriasMainUiState,
    adTestModeEnabled: Boolean,
    isTestingAd: Boolean,
    onToggleAdTestMode: (Boolean) -> Unit,
    onTestInterstitialAd: () -> Unit,
    onTestRewardedAd: () -> Unit,
    onOpenAdInspector: () -> Unit,
    onUpdateRemoteLimits: (RemotePlanConfig) -> Unit,
    onModeratePendingStory: (String, Boolean) -> Unit,
    onResolveReport: (ContentReport, Boolean) -> Unit
) {
    var freeStories by remember(state.planConfig) { mutableStateOf(state.planConfig.freeWeeklyStories.toString()) }
    var freeImages by remember(state.planConfig) { mutableStateOf(state.planConfig.freeWeeklyImages.toString()) }
    var freeNarrations by remember(state.planConfig) { mutableStateOf(state.planConfig.freeWeeklyNarrations.toString()) }
    var freeExports by remember(state.planConfig) { mutableStateOf(state.planConfig.freeWeeklyExports.toString()) }
    var premiumStories by remember(state.planConfig) { mutableStateOf(state.planConfig.premiumWeeklyStories.toString()) }
    var premiumImages by remember(state.planConfig) { mutableStateOf(state.planConfig.premiumWeeklyImages.toString()) }
    var premiumNarrations by remember(state.planConfig) { mutableStateOf(state.planConfig.premiumWeeklyNarrations.toString()) }
    var plusStories by remember(state.planConfig) { mutableStateOf(state.planConfig.premiumPlusWeeklyStories.toString()) }
    var plusImages by remember(state.planConfig) { mutableStateOf(state.planConfig.premiumPlusWeeklyImages.toString()) }
    var plusNarrations by remember(state.planConfig) { mutableStateOf(state.planConfig.premiumPlusWeeklyNarrations.toString()) }

    val effectiveTestMode = BuildConfig.DEBUG || adTestModeEnabled

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.AdminPanelSettings, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Painel Administrativo", style = MaterialTheme.typography.titleMedium)
                }
                Text("Histórias públicas ativas: ${state.publicStories.size}", style = MaterialTheme.typography.bodySmall)
                Text("Aguardando revisão: ${state.pendingModerationStories.size}", style = MaterialTheme.typography.bodySmall)
                Text("Denúncias em aberto: ${state.reports.count { it.status == ReportStatus.OPEN.name }}", style = MaterialTheme.typography.bodySmall)
                Text("Margem estimada: Premium 66% • Premium Plus 57%", style = MaterialTheme.typography.bodySmall)
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Anúncios de Teste (AdMob)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Text(
                            when {
                                BuildConfig.DEBUG ->
                                    "Build Debug detectado: sempre exibe anúncios oficiais de teste do Google."
                                effectiveTestMode ->
                                    "Ativo: exibe anúncios oficiais de teste do Google para validar no aparelho com segurança."
                                else ->
                                    "Produção ativa: usa seus IDs reais do AdMob (só exibe após publicação na Play Store)."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.88f)
                        )
                    }
                    Switch(
                        checked = effectiveTestMode,
                        enabled = !BuildConfig.DEBUG,
                        onCheckedChange = onToggleAdTestMode,
                        modifier = Modifier.testTag("ad_test_mode_switch")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onTestInterstitialAd,
                        enabled = !isTestingAd,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("test_interstitial_ad_button")
                    ) {
                        Text("Testar Intersticial", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Button(
                        onClick = onTestRewardedAd,
                        enabled = !isTestingAd,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("test_rewarded_ad_button")
                    ) {
                        Text("Testar Premiado", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                OutlinedButton(
                    onClick = onOpenAdInspector,
                    enabled = !isTestingAd,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("open_ad_inspector_button")
                ) {
                    Text(
                        if (isTestingAd) "Carregando anúncio..." else "Abrir Ad Inspector do Google",
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Configuração Remota de Limites", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = freeStories,
                        onValueChange = { freeStories = it },
                        label = { Text("Grátis Hist") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = freeImages,
                        onValueChange = { freeImages = it },
                        label = { Text("Grátis Imgs") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = freeNarrations,
                        onValueChange = { freeNarrations = it },
                        label = { Text("Grátis Áudio") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = freeExports,
                        onValueChange = { freeExports = it },
                        label = { Text("Grátis PDF") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = premiumStories,
                        onValueChange = { premiumStories = it },
                        label = { Text("Premium Histórias", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = premiumImages,
                        onValueChange = { premiumImages = it },
                        label = { Text("Premium Imagens", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = premiumNarrations,
                        onValueChange = { premiumNarrations = it },
                        label = { Text("Premium Áudio", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = plusStories,
                        onValueChange = { plusStories = it },
                        label = { Text("Plus Histórias", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = plusImages,
                        onValueChange = { plusImages = it },
                        label = { Text("Plus Imagens", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = plusNarrations,
                        onValueChange = { plusNarrations = it },
                        label = { Text("Plus Áudio", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                Button(
                    onClick = {
                        onUpdateRemoteLimits(
                            state.planConfig.copy(
                                freeWeeklyStories = freeStories.toLongOrNull() ?: state.planConfig.freeWeeklyStories,
                                freeWeeklyImages = freeImages.toLongOrNull() ?: state.planConfig.freeWeeklyImages,
                                freeWeeklyNarrations = freeNarrations.toLongOrNull() ?: state.planConfig.freeWeeklyNarrations,
                                freeWeeklyExports = freeExports.toLongOrNull() ?: state.planConfig.freeWeeklyExports,
                                premiumWeeklyStories = premiumStories.toLongOrNull() ?: state.planConfig.premiumWeeklyStories,
                                premiumWeeklyImages = premiumImages.toLongOrNull() ?: state.planConfig.premiumWeeklyImages,
                                premiumWeeklyNarrations = premiumNarrations.toLongOrNull() ?: state.planConfig.premiumWeeklyNarrations,
                                premiumPlusWeeklyStories = plusStories.toLongOrNull() ?: state.planConfig.premiumPlusWeeklyStories,
                                premiumPlusWeeklyImages = plusImages.toLongOrNull() ?: state.planConfig.premiumPlusWeeklyImages,
                                premiumPlusWeeklyNarrations = plusNarrations.toLongOrNull() ?: state.planConfig.premiumPlusWeeklyNarrations
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text("Publicar Novos Limites sem Atualizar App", textAlign = TextAlign.Center)
                }
            }
        }

        Text("Fila de Moderação (Histórias Pendentes)", style = MaterialTheme.typography.titleMedium)
        if (state.pendingModerationStories.isEmpty()) {
            Text("Nenhuma história pendente de revisão.", style = MaterialTheme.typography.bodySmall)
        } else {
            state.pendingModerationStories.forEach { pub ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(pub.title, style = MaterialTheme.typography.titleSmall)
                        Text("Por ${pub.authorLabel} • ${pub.ageGroupEnum.labelPt}", style = MaterialTheme.typography.bodySmall)
                        Text(pub.summary, style = MaterialTheme.typography.bodySmall)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Button(
                                onClick = { onModeratePendingStory(pub.id, true) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Aprovar")
                            }
                            OutlinedButton(
                                onClick = { onModeratePendingStory(pub.id, false) },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Remover")
                            }
                        }
                    }
                }
            }
        }

        Text("Moderação de Denúncias", style = MaterialTheme.typography.titleMedium)
        val openReports = state.reports.filter { it.status == ReportStatus.OPEN.name }
        if (openReports.isEmpty()) {
            Text("Nenhuma denúncia pendente.", style = MaterialTheme.typography.bodySmall)
        } else {
            openReports.forEach { rep ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(rep.storyTitle, style = MaterialTheme.typography.titleSmall)
                        Text("Motivo: ${rep.reason}", style = MaterialTheme.typography.bodySmall)
                        if (rep.details.isNotBlank()) {
                            Text(rep.details, style = MaterialTheme.typography.bodySmall)
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Button(
                                onClick = { onResolveReport(rep, true) },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Remover História")
                            }
                            OutlinedButton(
                                onClick = { onResolveReport(rep, false) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Arquivar")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ParentalGatePrompt(
    title: String,
    subtitle: String,
    onUnlockClick: () -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.height(14.dp))
        Text(title, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Spacer(modifier = Modifier.height(8.dp))
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        Spacer(modifier = Modifier.height(20.dp))
        Button(onClick = onUnlockClick, modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)) {
            Text("Desbloquear com PIN Parental", textAlign = TextAlign.Center)
        }
        Spacer(modifier = Modifier.height(8.dp))
        TextButton(onClick = onBack) { Text("Voltar") }
    }
}

@Composable
fun ParentalPinDialog(
    isCreating: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Boolean
) {
    var pin by remember { mutableStateOf("") }
    var invalid by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isCreating) "Criar PIN dos Responsáveis" else "Digite o PIN Parental") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (isCreating) "Escolha 4 ou mais dígitos para proteger compras e ajustes."
                    else "Insira o PIN configurado pelo responsável.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = pin,
                    onValueChange = {
                        pin = it.filter { ch -> ch.isDigit() }.take(8)
                        invalid = false
                    },
                    label = { Text("PIN numérico") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    isError = invalid,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("parental_pin_input")
                )
                if (invalid) {
                    Text(
                        "PIN incorreto ou muito curto (mínimo 4 dígitos).",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (!onSubmit(pin)) {
                        invalid = true
                    }
                },
                modifier = Modifier.testTag("confirm_pin_button")
            ) {
                Text(if (isCreating) "Salvar PIN" else "Confirmar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun ChangeParentalPinDialog(
    onDismiss: () -> Unit,
    onSubmit: (String, String) -> Boolean
) {
    var currentPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Alterar PIN Parental") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = currentPin,
                    onValueChange = {
                        currentPin = it.filter { ch -> ch.isDigit() }.take(8)
                        error = false
                    },
                    label = { Text("PIN atual") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = newPin,
                    onValueChange = {
                        newPin = it.filter { ch -> ch.isDigit() }.take(8)
                        error = false
                    },
                    label = { Text("Novo PIN (mínimo 4 dígitos)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    isError = error,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error) {
                    Text(
                        "PIN atual incorreto ou novo PIN menor que 4 dígitos.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (!onSubmit(currentPin, newPin)) {
                        error = true
                    }
                }
            ) {
                Text("Salvar Novo PIN")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
