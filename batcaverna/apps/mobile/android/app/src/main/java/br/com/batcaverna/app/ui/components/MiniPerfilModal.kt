package br.com.batcaverna.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import br.com.batcaverna.app.data.*
import br.com.batcaverna.app.ui.theme.*
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

private val CONCURSO_EMOJIS = mapOf(
    "EEAR" to "✈️",
    "ESA" to "⭐",
    "EAM" to "⚓",
    "CN" to "🚢",
    "EPCAR" to "🛩️",
    "ESPCEX" to "🎖️",
    "EFOMM" to "🌊",
    "IME" to "🔬",
    "ENEM" to "📚"
)

/**
 * Mini-Perfil Nativo fiel ao MiniPerfilModal.tsx da versão Web.
 * Exibe banner real, avatar (base64 ou HTTPS), patente, bio, concursos alvo, insígnias,
 * matéria favorita, estatísticas e ações de Adicionar Amigo / Conversar no Chat.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MiniPerfilModal(
    api: BatCavernaApi,
    targetUserId: String,
    currentUserId: String,
    onConversar: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var dados by remember(targetUserId) { mutableStateOf<MiniPerfilData?>(null) }
    var carregando by remember(targetUserId) { mutableStateOf(true) }
    var erro by remember(targetUserId) { mutableStateOf<String?>(null) }
    var enviandoAmizade by remember { mutableStateOf(false) }
    var avisoAmizade by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(targetUserId) {
        carregando = true
        erro = null
        try {
            val res = api.getMiniPerfil(targetUserId)
            val body = res.body()
            if (res.isSuccessful && body?.success == true && body.data != null) {
                dados = body.data
            } else {
                erro = body?.error ?: ApiClient.parseError(res.errorBody()?.string(), "Perfil indisponível.")
            }
        } catch (_: Exception) {
            erro = "Falha ao carregar perfil."
        } finally {
            carregando = false
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 640.dp),
            shape = RoundedCornerShape(24.dp),
            color = BatCard,
            border = BorderStroke(1.dp, BatBorder),
            shadowElevation = 24.dp
        ) {
            when {
                carregando -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = BatGold)
                    }
                }
                erro != null || dados == null -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = erro ?: "Perfil indisponível.",
                            color = BatTextSecondary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        OutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, BatBorder)
                        ) {
                            Text("Fechar", color = BatText)
                        }
                    }
                }
                else -> {
                    val perfil = dados!!
                    val bannerModel = rememberBatImageModel(perfil.banner_url)
                    val avatarModel = rememberBatImageModel(perfil.avatar_url)
                    val ehProprioPerfil = perfil.id == currentUserId

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                    ) {
                        // Banner + Botão Fechar
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(126.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color(0xFF1F1A10), Color(0xFF12121D))
                                    )
                                )
                        ) {
                            if (bannerModel != null) {
                                AsyncImage(
                                    model = bannerModel,
                                    contentDescription = "Banner",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color(0x22000000), Color(0xBB16161E))
                                        )
                                    )
                            )
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(10.dp)
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xAA0B0B0F))
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Fechar", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }

                        // Avatar sobreposto + Botão de Amizade / Conversar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp)
                                .offset(y = (-34).dp),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(76.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(BatBgSecondary)
                                    .border(3.dp, BatCard, RoundedCornerShape(20.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (avatarModel != null) {
                                    AsyncImage(
                                        model = avatarModel,
                                        contentDescription = perfil.apelido,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(18.dp))
                                    )
                                } else {
                                    Text(
                                        text = (perfil.apelido.firstOrNull() ?: 'B').uppercase(),
                                        fontWeight = FontWeight.Black,
                                        fontSize = 28.sp,
                                        color = BatGold
                                    )
                                }
                            }

                            if (!ehProprioPerfil) {
                                when (perfil.amizade_status) {
                                    "aceita" -> {
                                        Button(
                                            onClick = {
                                                onDismiss()
                                                onConversar(perfil.id)
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = BatGold, contentColor = BatBg),
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                                        ) {
                                            Icon(Icons.Rounded.ChatBubble, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Conversar", fontWeight = FontWeight.Black, fontSize = 12.sp)
                                        }
                                    }
                                    "pendente" -> {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = BatBgSecondary,
                                            border = BorderStroke(1.dp, BatBorder)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Icon(Icons.Rounded.HourglassTop, contentDescription = null, tint = BatAmber, modifier = Modifier.size(14.dp))
                                                Text("Solicitação Enviada", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = BatTextSecondary)
                                            }
                                        }
                                    }
                                    else -> {
                                        OutlinedButton(
                                            onClick = {
                                                enviandoAmizade = true
                                                avisoAmizade = null
                                                scope.launch {
                                                    try {
                                                        val r = api.solicitarAmizade(SolicitarAmizadeRequest(perfil.id))
                                                        if (r.isSuccessful && r.body()?.success == true) {
                                                            dados = perfil.copy(amizade_status = "pendente")
                                                            avisoAmizade = "Solicitação de amizade enviada!"
                                                        } else {
                                                            avisoAmizade = r.body()?.error ?: ApiClient.parseError(r.errorBody()?.string(), "Não foi possível enviar.")
                                                        }
                                                    } catch (_: Exception) {
                                                        avisoAmizade = "Falha de conexão."
                                                    } finally {
                                                        enviandoAmizade = false
                                                    }
                                                }
                                            },
                                            enabled = !enviandoAmizade,
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(1.dp, BatGold),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                        ) {
                                            Icon(Icons.Rounded.PersonAdd, contentDescription = null, tint = BatGold, modifier = Modifier.size(15.dp))
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text(
                                                if (enviandoAmizade) "..." else "Adicionar Amigo",
                                                color = BatGold,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Corpo do Mini-Perfil
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 18.dp, end = 18.dp, bottom = 20.dp)
                                .offset(y = (-20).dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Identidade
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = perfil.apelido.ifBlank { perfil.nome },
                                        style = MaterialTheme.typography.titleLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Surface(shape = RoundedCornerShape(8.dp), color = BatGoldSoft) {
                                        Text(
                                            text = "Nv. ${perfil.nivel_atual}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Black,
                                            color = BatGold,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "${perfil.titulo_nivel} · ${perfil.nome}",
                                    fontSize = 12.sp,
                                    color = BatTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (avisoAmizade != null) {
                                Text(avisoAmizade!!, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = BatGold)
                            }

                            if (!perfil.bio.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = BatBgSecondary,
                                    border = BorderStroke(1.dp, BatBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "\"${perfil.bio}\"",
                                        fontSize = 13.sp,
                                        fontStyle = FontStyle.Italic,
                                        color = BatTextSecondary,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }

                            if (perfil.concursos_favoritos.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("ALVO MILITAR / ENEM", style = MaterialTheme.typography.labelSmall, color = BatTextMuted)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        perfil.concursos_favoritos.forEach { sigla ->
                                            val em = CONCURSO_EMOJIS[sigla.uppercase()] ?: "🎯"
                                            Surface(
                                                shape = RoundedCornerShape(9.dp),
                                                color = BatGoldSoft,
                                                border = BorderStroke(1.dp, BatGold.copy(alpha = 0.35f))
                                            ) {
                                                Text(
                                                    text = "$em $sigla",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = BatGold,
                                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (perfil.badges.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("INSÍGNIAS", style = MaterialTheme.typography.labelSmall, color = BatTextMuted)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        perfil.badges.take(6).forEach { b ->
                                            val cor = runCatching {
                                                Color(android.graphics.Color.parseColor(b.cor_hex ?: "#F5C518"))
                                            }.getOrDefault(BatGold)
                                            Surface(
                                                shape = RoundedCornerShape(9.dp),
                                                color = cor.copy(alpha = 0.14f),
                                                border = BorderStroke(1.dp, cor.copy(alpha = 0.4f))
                                            ) {
                                                Text(
                                                    text = "${b.icone ?: "🏅"} ${b.nome}",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = cor,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            val mat = perfil.materia_mais_estudada
                            if (mat != null && !mat.nome.isNullOrBlank()) {
                                Text(
                                    text = "Mais estuda: ${mat.emoji ?: "📚"} ${mat.nome} (${mat.questoes} questões)",
                                    fontSize = 12.sp,
                                    color = BatTextSecondary
                                )
                            }

                            if (!perfil.categoria_escrita.isNullOrBlank()) {
                                Text(
                                    text = "🏷️ ${perfil.categoria_escrita}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = BatBlue
                                )
                            }

                            // 3 Estatísticas no rodapé
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StatBadge("Streak", "🔥 ${perfil.streak_dias}d", BatAmber, Modifier.weight(1f))
                                StatBadge("XP Total", "${perfil.xp_total}", BatGold, Modifier.weight(1f))
                                StatBadge("Estudando", formatarTempoEstudo(perfil.tempo_total_estudo), BatBlue, Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}
