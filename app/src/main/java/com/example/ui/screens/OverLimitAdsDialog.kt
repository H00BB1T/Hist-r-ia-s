package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.PlanTier
import com.example.ui.viewmodel.OverLimitAdTarget

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OverLimitImageAdsDialog(
    target: OverLimitAdTarget,
    planTier: PlanTier,
    isShowingAd: Boolean,
    progressCurrent: Int,
    progressTotal: Int,
    onDismiss: () -> Unit,
    onConfirmQuantity: (Int) -> Unit
) {
    var selectedQty by remember(target) { mutableIntStateOf(1) }

    val title = when (target) {
        is OverLimitAdTarget.Cover, is OverLimitAdTarget.Chapter ->
            "Limite de Ilustrações Atingido"
        OverLimitAdTarget.CreditsOnly ->
            "Ganhar Ilustrações com Anúncios"
    }

    val weeklyLimit = when (target) {
        is OverLimitAdTarget.Cover -> target.weeklyLimit
        is OverLimitAdTarget.Chapter -> target.weeklyLimit
        OverLimitAdTarget.CreditsOnly -> null
    }

    val subtitle = if (weeklyLimit != null) {
        "Você já utilizou as $weeklyLimit ilustrações semanais do plano ${planTier.displayName}. " +
            "Escolha quantas ilustrações extras deseja liberar agora assistindo anúncios (1 anúncio = 1 ilustração extra):"
    } else {
        "Escolha quantas ilustrações extras deseja adicionar ao seu saldo assistindo anúncios familiares " +
            "(1 anúncio premiado = 1 ilustração extra em qualquer plano):"
    }

    AlertDialog(
        onDismissRequest = { if (!isShowingAd) onDismiss() },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall)

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(1, 2, 3, 5).forEach { preset ->
                        FilterChip(
                            selected = selectedQty == preset,
                            enabled = !isShowingAd,
                            onClick = { selectedQty = preset },
                            label = { Text("$preset ${if (preset == 1) "anúncio" else "anúncios"}") },
                            modifier = Modifier.testTag("ad_qty_chip_$preset")
                        )
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            onClick = { if (selectedQty > 1) selectedQty-- },
                            enabled = !isShowingAd && selectedQty > 1,
                            modifier = Modifier.testTag("ad_qty_minus")
                        ) {
                            Icon(Icons.Default.Remove, contentDescription = "Diminuir quantidade")
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$selectedQty ${if (selectedQty == 1) "ilustração" else "ilustrações"}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.testTag("ad_qty_summary")
                            )
                            Text(
                                text = "$selectedQty ${if (selectedQty == 1) "anúncio premiado" else "anúncios premiados"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                            )
                        }

                        IconButton(
                            onClick = { if (selectedQty < 10) selectedQty++ },
                            enabled = !isShowingAd && selectedQty < 10,
                            modifier = Modifier.testTag("ad_qty_plus")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Aumentar quantidade")
                        }
                    }
                }

                if (isShowingAd && progressTotal > 0) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Exibindo anúncio $progressCurrent de $progressTotal...",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        LinearProgressIndicator(
                            progress = { (progressCurrent.toFloat() / progressTotal.toFloat()).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmQuantity(selectedQty) },
                enabled = !isShowingAd,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_over_limit_ads_button")
            ) {
                Icon(Icons.Default.PlayCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    if (isShowingAd) "Aguarde..."
                    else "Assistir $selectedQty ${if (selectedQty == 1) "Anúncio" else "Anúncios"}"
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isShowingAd
            ) {
                Text("Agora não")
            }
        }
    )
}
