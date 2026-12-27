package br.com.batcaverna.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.batcaverna.app.data.BatCavernaApi
import br.com.batcaverna.app.data.NotificacaoItem
import br.com.batcaverna.app.ui.theme.*
import kotlinx.coroutines.launch

/**
 * Central de Notificações Nativa do BatCaverna (ModalBottomSheet).
 * Integra-se diretamente a `/api/usuarios/me/notificacoes` com ação rápida "Entrar em Combate"
 * quando um amigo começa a estudar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificacoesSheet(
    api: BatCavernaApi,
    notificacoes: List<NotificacaoItem>,
    onNotificacoesChanged: (List<NotificacaoItem>, Int) -> Unit,
    onEntrarEmCombate: () -> Unit,
    onTestarNotificacaoNativa: () -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var atualizando by remember { mutableStateOf(false) }

    fun recarregar() {
        scope.launch {
            atualizando = true
            try {
                val res = api.getNotificacoes()
                val data = res.body()?.data
                if (res.isSuccessful && data != null) {
                    onNotificacoesChanged(data.notificacoes, data.nao_lidas)
                }
            } catch (_: Exception) {
            } finally {
                atualizando = false
            }
        }
    }

    LaunchedEffect(Unit) { recarregar() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = BatBgSecondary,
        contentColor = BatText,
        dragHandle = { BottomSheetDefaults.DragHandle(color = BatBorder) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.84f)
                .navigationBarsPadding()
        ) {
            // Cabeçalho
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("CENTRAL DE ALERTAS", style = MaterialTheme.typography.labelSmall, color = BatGold)
                    Text("Notificações", style = MaterialTheme.typography.titleLarge)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (notificacoes.any { !it.lida }) {
                        TextButton(onClick = {
                            scope.launch {
                                try {
                                    api.marcarTodasNotificacoesLidas()
                                    val atualizadas = notificacoes.map { it.copy(lida = true) }
                                    onNotificacoesChanged(atualizadas, 0)
                                } catch (_: Exception) {}
                            }
                        }) {
                            Text("Ler todas", color = BatGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    IconButton(onClick = { recarregar() }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Atualizar", tint = BatTextSecondary)
                    }
                }
            }

            // Barra rápida para testar alerta nativo no dispositivo
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = BatCard,
                border = BorderStroke(1.dp, BatBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 6.dp)
                    .clickable(onClick = onTestarNotificacaoNativa)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = BatGold, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Testar notificação na barra do Android",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = BatText
                        )
                    }
                    Text("Testar", fontSize = 12.sp, fontWeight = FontWeight.Black, color = BatGold)
                }
            }

            if (atualizando && notificacoes.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = BatGold)
                }
            } else if (notificacoes.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().weight(1f).padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.NotificationsNone, contentDescription = null, tint = BatTextMuted, modifier = Modifier.size(44.dp))
                        Text("Tudo tranquilo na BatCaverna", fontWeight = FontWeight.Bold, color = BatText)
                        Text(
                            "Quando amigos entrarem em combate nos estudos ou houver novidades, você será avisado aqui e na barra do celular.",
                            fontSize = 13.sp,
                            color = BatTextSecondary
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(notificacoes, key = { it.id }) { n ->
                        val corDestaque = when {
                            n.ehAmigoEstudando -> BatGold
                            !n.lida -> BatBlue
                            else -> BatBorder
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (!n.lida) BatCardElevated else BatCard,
                            border = BorderStroke(1.dp, if (!n.lida) corDestaque.copy(alpha = 0.55f) else BatBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (!n.lida) {
                                        scope.launch {
                                            try {
                                                api.marcarNotificacaoLida(n.id)
                                                val lista = notificacoes.map {
                                                    if (it.id == n.id) it.copy(lida = true) else it
                                                }
                                                onNotificacoesChanged(lista, lista.count { !it.lida })
                                            } catch (_: Exception) {}
                                        }
                                    }
                                }
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        if (!n.lida) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(BatGold)
                                            )
                                        }
                                        Text(
                                            text = n.titulo.ifBlank { "Aviso BatCaverna" },
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 14.sp,
                                            color = if (n.ehAmigoEstudando) BatGold else BatText
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            scope.launch {
                                                try {
                                                    api.apagarNotificacao(n.id)
                                                    val lista = notificacoes.filterNot { it.id == n.id }
                                                    onNotificacoesChanged(lista, lista.count { !it.lida })
                                                } catch (_: Exception) {}
                                            }
                                        },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Apagar", tint = BatTextMuted, modifier = Modifier.size(16.dp))
                                    }
                                }

                                Text(
                                    text = n.mensagem,
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp,
                                    color = BatTextSecondary
                                )

                                if (n.ehAmigoEstudando) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                try { api.marcarNotificacaoLida(n.id) } catch (_: Exception) {}
                                            }
                                            onDismiss()
                                            onEntrarEmCombate()
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = BatGold, contentColor = BatBg),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Entrar em Combate (+20% XP)", fontWeight = FontWeight.Black, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
