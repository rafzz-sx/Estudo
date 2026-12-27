package br.com.batcaverna.app.data

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.credentials.CreatePasswordRequest
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetPasswordOption
import androidx.credentials.PasswordCredential
import androidx.credentials.exceptions.CreateCredentialCancellationException
import androidx.credentials.exceptions.CreateCredentialException
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException

/**
 * Integração oficial com o Gerenciador de Senhas do Google via Android Credential Manager API.
 *
 * - Ao fazer login ou criar conta, oferece o diálogo nativo do Android/Google para salvar
 *   e-mail e senha na Conta Google do usuário.
 * - Ao abrir a tela de login novamente, recupera automaticamente as credenciais salvas
 *   na Conta Google para preencher e-mail e senha com 1 toque.
 */
object GooglePasswordHelper {

    suspend fun savePassword(activity: Activity, email: String, password: String) {
        val cleanEmail = email.trim()
        if (cleanEmail.isBlank() || password.isBlank()) return
        try {
            val credentialManager = CredentialManager.create(activity)
            val request = CreatePasswordRequest(
                id = cleanEmail,
                password = password
            )
            credentialManager.createCredential(
                context = activity,
                request = request
            )
        } catch (_: CreateCredentialCancellationException) {
            // Usuário optou por "Agora não" no diálogo do Google — segue normalmente
        } catch (_: CreateCredentialException) {
            // Provedor indisponível no aparelho — segue normalmente sem travar o login
        } catch (_: Exception) {
            // Fallback seguro em aparelhos sem Google Play Services
        }
    }

    suspend fun getSavedPassword(activity: Activity): Pair<String, String>? {
        return try {
            val credentialManager = CredentialManager.create(activity)
            val request = GetCredentialRequest(
                credentialOptions = listOf(GetPasswordOption())
            )
            val result = credentialManager.getCredential(
                context = activity,
                request = request
            )
            val cred = result.credential
            if (cred is PasswordCredential) {
                cred.id to cred.password
            } else {
                null
            }
        } catch (_: NoCredentialException) {
            null
        } catch (_: GetCredentialCancellationException) {
            null
        } catch (_: GetCredentialException) {
            null
        } catch (_: Exception) {
            null
        }
    }
}

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
