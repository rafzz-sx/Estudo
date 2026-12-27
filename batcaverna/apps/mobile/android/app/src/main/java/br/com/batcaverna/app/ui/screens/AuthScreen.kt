package br.com.batcaverna.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.AutofillNode
import androidx.compose.ui.autofill.AutofillType
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalAutofill
import androidx.compose.ui.platform.LocalAutofillTree
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.batcaverna.app.data.*
import br.com.batcaverna.app.ui.components.BatBrandWordmark
import br.com.batcaverna.app.ui.theme.*
import kotlinx.coroutines.launch

// Os 9 concursos oficiais existentes na BatCaverna
private val CONCURSOS_OFICIAIS = listOf(
    "ESPCEX" to "EsPCEx",
    "ESA" to "ESA",
    "EEAR" to "EEAR",
    "EAM" to "EAM",
    "CN" to "CN",
    "EPCAR" to "EPCAR",
    "EFOMM" to "EFOMM",
    "IME" to "IME",
    "ENEM" to "ENEM"
)

@OptIn(ExperimentalLayoutApi::class, ExperimentalComposeUiApi::class)
@Composable
fun AuthScreen(
    api: BatCavernaApi,
    sessionManager: SessionManager,
    onAuthSuccess: (UserProfile) -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val scope = rememberCoroutineScope()
    var aba by remember { mutableStateOf("login") } // "login" | "cadastro"

    // Login
    var loginEmail by remember { mutableStateOf("") }
    var loginSenha by remember { mutableStateOf("") }
    var mostrarSenhaLogin by remember { mutableStateOf(false) }

    // Cadastro
    var nome by remember { mutableStateOf("") }
    var apelido by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var senha by remember { mutableStateOf("") }
    var confirmarSenha by remember { mutableStateOf("") }
    var mostrarSenhaCad by remember { mutableStateOf(false) }
    var mostrarConfirmarCad by remember { mutableStateOf(false) }
    var concursosSel by remember { mutableStateOf(setOf("ESPCEX")) }
    var aceiteTermos by remember { mutableStateOf(false) }

    var carregando by remember { mutableStateOf(false) }
    var erroMsg by remember { mutableStateOf<String?>(null) }
    var infoMsg by remember { mutableStateOf<String?>(null) }

    // Busca automaticamente credenciais salvas na Conta Google ao abrir a tela de Login
    LaunchedEffect(Unit) {
        val act = activity ?: return@LaunchedEffect
        val saved = GooglePasswordHelper.getSavedPassword(act)
        if (saved != null) {
            loginEmail = saved.first
            loginSenha = saved.second
            infoMsg = "E-mail e senha preenchidos pela sua Conta Google."
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF131118), BatBg, BatBg)
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Cabeçalho Marca Oficial BatCaverna
            BatBrandWordmark(
                logoSize = 54.dp,
                fontSize = 32.sp,
                showSubtitle = true,
                verticalLayout = true,
                modifier = Modifier.padding(top = 6.dp, bottom = 26.dp)
            )

            // Seletor de Aba (Entrar / Criar Conta)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = BatCard,
                border = BorderStroke(1.dp, BatBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(4.dp)) {
                    listOf("login" to "Entrar", "cadastro" to "Criar Conta").forEach { (id, label) ->
                        val ativo = aba == id
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (ativo) BatGold else Color.Transparent)
                                .clickable {
                                    aba = id
                                    erroMsg = null
                                    infoMsg = null
                                }
                                .padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp,
                                color = if (ativo) BatBg else BatTextSecondary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Cartão do Formulário
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = BatCard,
                border = BorderStroke(1.dp, BatBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (erroMsg != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = BatRedSoft,
                            border = BorderStroke(1.dp, BatRed.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = erroMsg!!,
                                color = Color(0xFFFCA5A5),
                                fontSize = 13.sp,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    if (infoMsg != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = BatGreenSoft,
                            border = BorderStroke(1.dp, BatGreen.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = infoMsg!!,
                                color = BatGreen,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    if (aba == "login") {
                        OutlinedTextField(
                            value = loginEmail,
                            onValueChange = { loginEmail = it },
                            label = { Text("E-mail") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            modifier = Modifier
                                .fillMaxWidth()
                                .batAutofill(
                                    autofillTypes = listOf(AutofillType.EmailAddress, AutofillType.Username),
                                    onFill = { loginEmail = it }
                                ),
                            colors = batTextFieldColors()
                        )

                        // Campo de senha com botão de olho obrigatório (AGENTS.md) + suporte Google Autofill
                        OutlinedTextField(
                            value = loginSenha,
                            onValueChange = { loginSenha = it },
                            label = { Text("Senha") },
                            singleLine = true,
                            visualTransformation = if (mostrarSenhaLogin) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            trailingIcon = {
                                IconButton(onClick = { mostrarSenhaLogin = !mostrarSenhaLogin }) {
                                    Icon(
                                        imageVector = if (mostrarSenhaLogin) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = if (mostrarSenhaLogin) "Ocultar senha" else "Mostrar senha",
                                        tint = BatTextSecondary
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .batAutofill(
                                    autofillTypes = listOf(AutofillType.Password),
                                    onFill = { loginSenha = it }
                                ),
                            colors = batTextFieldColors()
                        )

                        Button(
                            onClick = {
                                val em = loginEmail.trim().lowercase()
                                if (em.isBlank() || loginSenha.isBlank()) {
                                    erroMsg = "Preencha seu e-mail e senha."
                                    return@Button
                                }
                                carregando = true
                                erroMsg = null
                                scope.launch {
                                    try {
                                        val res = api.login(LoginRequest(em, loginSenha))
                                        val body = res.body()
                                        if (res.isSuccessful && body?.success == true && body.data?.access_token != null && body.data.user != null) {
                                            sessionManager.saveSession(
                                                body.data.access_token,
                                                body.data.refresh_token,
                                                body.data.user
                                            )
                                            // Oferece salvar e-mail e senha na Conta Google do usuário
                                            activity?.let { act ->
                                                GooglePasswordHelper.savePassword(act, em, loginSenha)
                                            }
                                            onAuthSuccess(body.data.user)
                                        } else {
                                            erroMsg = body?.error ?: ApiClient.parseError(res.errorBody()?.string(), "E-mail ou senha incorretos.")
                                        }
                                    } catch (_: Exception) {
                                        erroMsg = "Falha de conexão com a BatCaverna. Verifique sua internet."
                                    } finally {
                                        carregando = false
                                    }
                                }
                            },
                            enabled = !carregando,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BatGold, contentColor = BatBg),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                        ) {
                            if (carregando) {
                                CircularProgressIndicator(color = BatBg, strokeWidth = 2.5.dp, modifier = Modifier.size(22.dp))
                            } else {
                                Text("ENTRAR NA CAVERNA ⚡", fontWeight = FontWeight.Black, fontSize = 15.sp)
                            }
                        }

                        // Botão para acionar o Gerenciador de Senhas do Google manualmente a qualquer momento
                        OutlinedButton(
                            onClick = {
                                val act = activity ?: return@OutlinedButton
                                scope.launch {
                                    erroMsg = null
                                    val saved = GooglePasswordHelper.getSavedPassword(act)
                                    if (saved != null) {
                                        loginEmail = saved.first
                                        loginSenha = saved.second
                                        infoMsg = "E-mail e senha preenchidos pela sua Conta Google."
                                    } else {
                                        infoMsg = "Nenhuma senha salva encontrada nesta Conta Google ainda."
                                    }
                                }
                            },
                            enabled = !carregando,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, BatBorder),
                            modifier = Modifier.fillMaxWidth().height(46.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Key,
                                contentDescription = null,
                                tint = BatGold,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Preencher com Conta Google",
                                color = BatText,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    } else {
                        // Formulário de Cadastro
                        OutlinedTextField(
                            value = nome,
                            onValueChange = { nome = it },
                            label = { Text("Nome completo") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .batAutofill(
                                    autofillTypes = listOf(AutofillType.PersonFullName),
                                    onFill = { nome = it }
                                ),
                            colors = batTextFieldColors()
                        )

                        OutlinedTextField(
                            value = apelido,
                            onValueChange = { apelido = it },
                            label = { Text("Apelido (Nome de guerra)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = batTextFieldColors()
                        )

                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it },
                            label = { Text("E-mail") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            modifier = Modifier
                                .fillMaxWidth()
                                .batAutofill(
                                    autofillTypes = listOf(AutofillType.EmailAddress, AutofillType.NewUsername),
                                    onFill = { email = it }
                                ),
                            colors = batTextFieldColors()
                        )

                        OutlinedTextField(
                            value = senha,
                            onValueChange = { senha = it },
                            label = { Text("Senha forte (mín. 8 caracteres)") },
                            singleLine = true,
                            visualTransformation = if (mostrarSenhaCad) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            trailingIcon = {
                                IconButton(onClick = { mostrarSenhaCad = !mostrarSenhaCad }) {
                                    Icon(
                                        imageVector = if (mostrarSenhaCad) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = if (mostrarSenhaCad) "Ocultar senha" else "Mostrar senha",
                                        tint = BatTextSecondary
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .batAutofill(
                                    autofillTypes = listOf(AutofillType.NewPassword),
                                    onFill = { senha = it }
                                ),
                            colors = batTextFieldColors()
                        )

                        OutlinedTextField(
                            value = confirmarSenha,
                            onValueChange = { confirmarSenha = it },
                            label = { Text("Confirmar senha") },
                            singleLine = true,
                            visualTransformation = if (mostrarConfirmarCad) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            trailingIcon = {
                                IconButton(onClick = { mostrarConfirmarCad = !mostrarConfirmarCad }) {
                                    Icon(
                                        imageVector = if (mostrarConfirmarCad) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = if (mostrarConfirmarCad) "Ocultar senha" else "Mostrar senha",
                                        tint = BatTextSecondary
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .batAutofill(
                                    autofillTypes = listOf(AutofillType.NewPassword),
                                    onFill = { confirmarSenha = it }
                                ),
                            colors = batTextFieldColors()
                        )

                        Text(
                            text = "SEU(S) CONCURSO(S) ALVO",
                            style = MaterialTheme.typography.labelSmall,
                            color = BatGold
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CONCURSOS_OFICIAIS.forEach { (id, label) ->
                                val marcado = concursosSel.contains(id)
                                FilterChip(
                                    selected = marcado,
                                    onClick = {
                                        concursosSel = if (marcado) concursosSel - id else concursosSel + id
                                    },
                                    label = { Text(label, fontWeight = FontWeight.Bold, fontSize = 12.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = BatGold,
                                        selectedLabelColor = BatBg,
                                        containerColor = BatBgSecondary,
                                        labelColor = BatTextSecondary
                                    )
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { aceiteTermos = !aceiteTermos }
                        ) {
                            Checkbox(
                                checked = aceiteTermos,
                                onCheckedChange = { aceiteTermos = it },
                                colors = CheckboxDefaults.colors(checkedColor = BatGold, checkmarkColor = BatBg)
                            )
                            Text(
                                text = "Aceito os Termos de Uso e Política de Privacidade da BatCaverna",
                                fontSize = 12.sp,
                                color = BatTextSecondary
                            )
                        }

                        Button(
                            onClick = {
                                if (nome.trim().split(" ").size < 2) {
                                    erroMsg = "Digite seu nome e sobrenome completos."
                                    return@Button
                                }
                                if (apelido.trim().length < 3) {
                                    erroMsg = "Apelido precisa ter ao menos 3 caracteres."
                                    return@Button
                                }
                                if (senha != confirmarSenha) {
                                    erroMsg = "As senhas não coincidem."
                                    return@Button
                                }
                                if (concursosSel.isEmpty()) {
                                    erroMsg = "Escolha pelo menos um concurso alvo."
                                    return@Button
                                }
                                if (!aceiteTermos) {
                                    erroMsg = "Você precisa aceitar os termos de uso."
                                    return@Button
                                }

                                val emailLimpo = email.trim().lowercase()
                                carregando = true
                                erroMsg = null
                                scope.launch {
                                    try {
                                        val res = api.register(
                                            RegisterRequest(
                                                nome = nome.trim(),
                                                apelido = apelido.trim(),
                                                email = emailLimpo,
                                                senha = senha,
                                                concursos_interesse = concursosSel.toList(),
                                                aceite_termos = true
                                            )
                                        )
                                        val body = res.body()
                                        if (res.isSuccessful && body?.success == true && body.data?.access_token != null && body.data.user != null) {
                                            sessionManager.saveSession(
                                                body.data.access_token,
                                                body.data.refresh_token,
                                                body.data.user
                                            )
                                            // Oferece salvar a conta recém-criada na Conta Google
                                            activity?.let { act ->
                                                GooglePasswordHelper.savePassword(act, emailLimpo, senha)
                                            }
                                            onAuthSuccess(body.data.user)
                                        } else {
                                            erroMsg = body?.error ?: ApiClient.parseError(res.errorBody()?.string(), "Não foi possível criar sua conta.")
                                        }
                                    } catch (_: Exception) {
                                        erroMsg = "Falha de conexão. Verifique sua internet."
                                    } finally {
                                        carregando = false
                                    }
                                }
                            },
                            enabled = !carregando,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BatGold, contentColor = BatBg),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                        ) {
                            if (carregando) {
                                CircularProgressIndicator(color = BatBg, strokeWidth = 2.5.dp, modifier = Modifier.size(22.dp))
                            } else {
                                Text("CRIAR CONTA E ENTRAR ⚔️", fontWeight = FontWeight.Black, fontSize = 15.sp)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = "Seus dados, XP e progresso sincronizam em tempo real com a plataforma BatCaverna.",
                fontSize = 12.sp,
                color = BatTextMuted,
                textAlign = TextAlign.Center
            )
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
private fun Modifier.batAutofill(
    autofillTypes: List<AutofillType>,
    onFill: (String) -> Unit
): Modifier = composed {
    val autofill = LocalAutofill.current
    val autofillTree = LocalAutofillTree.current
    val autofillNode = remember(autofillTypes) {
        AutofillNode(autofillTypes = autofillTypes, onFill = onFill)
    }

    DisposableEffect(autofillNode) {
        autofillTree += autofillNode
        onDispose { }
    }

    this
        .onGloballyPositioned { coordinates ->
            autofillNode.boundingBox = coordinates.boundsInWindow()
        }
        .onFocusChanged { focusState ->
            if (focusState.isFocused) {
                autofill?.requestAutofillForNode(autofillNode)
            } else {
                autofill?.cancelAutofillForNode(autofillNode)
            }
        }
}

@Composable
fun batTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = BatGold,
    unfocusedBorderColor = BatBorder,
    focusedLabelColor = BatGold,
    unfocusedLabelColor = BatTextMuted,
    focusedTextColor = BatText,
    unfocusedTextColor = BatText,
    cursorColor = BatGold,
    focusedContainerColor = BatBgSecondary,
    unfocusedContainerColor = BatBgSecondary
)
