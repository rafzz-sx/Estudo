package br.com.batcaverna.app.data

import com.google.gson.annotations.SerializedName

data class ApiResponse<T>(
    val success: Boolean = false,
    val data: T? = null,
    val error: String? = null,
    val message: String? = null
)

// ─── Auth ────────────────────────────────────────────────────

data class LoginRequest(
    val email: String,
    val senha: String
)

data class RegisterRequest(
    val nome: String,
    val apelido: String,
    val email: String,
    val senha: String,
    val concursos_interesse: List<String>,
    val aceite_termos: Boolean = true
)

data class RefreshRequest(
    val refresh_token: String
)

data class LogoutRequest(
    val refresh_token: String?
)

data class AuthData(
    val access_token: String? = null,
    val refresh_token: String? = null,
    val user: UserProfile? = null
)

data class RefreshData(
    val access_token: String? = null,
    val refresh_token: String? = null
)

// ─── Usuário & Perfil ────────────────────────────────────────

data class NivelInfo(
    val nivel: Int = 1,
    val titulo: String = "Recruta",
    val xpAtual: Int = 0,
    val xpProximoNivel: Int = 100,
    val progresso: Double = 0.0
)

data class MateriaTop(
    val nome: String? = null,
    val emoji: String? = null,
    val questoes: Int = 0
)

data class UserProfile(
    val id: String = "",
    val nome: String = "",
    val apelido: String = "",
    val email: String = "",
    val role: String = "user",
    val avatar_url: String? = null,
    val bio: String? = null,
    val xp_total: Int = 0,
    val nivel_atual: Int = 1,
    val streak_dias: Int = 0,
    val maior_streak: Int = 0,
    val maior_combo_pessoal: Int = 0,
    val combo_atual: Int = 0,
    val total_questoes_respondidas: Int = 0,
    val questoes_respondidas: Int? = null,
    val total_acertos: Int = 0,
    val taxa_acerto: Double = 0.0,
    val tempo_estudo_total_segundos: Long = 0L,
    val tempo_total_estudo: Long? = null,
    val nivel_info: NivelInfo? = null,
    val materia_mais_estudada: MateriaTop? = null
) {
    val totalQuestoesEfetivo: Int get() = questoes_respondidas ?: total_questoes_respondidas
    val tempoTotalEfetivo: Long get() = tempo_total_estudo ?: tempo_estudo_total_segundos
    val taxaAcertoEfetiva: Double
        get() = if (taxa_acerto > 0.0) taxa_acerto
        else if (totalQuestoesEfetivo > 0) (total_acertos * 100.0) / totalQuestoesEfetivo
        else 0.0
}

data class PatchPerfilRequest(
    val nome: String? = null,
    val apelido: String? = null,
    val bio: String? = null
)

// ─── Concursos ───────────────────────────────────────────────

data class ConcursoItem(
    val id: String = "",
    val sigla: String = "",
    val nome: String = "",
    val descricao: String? = null,
    val forca: String? = null,
    val emoji: String? = null,
    val cor_tema: String? = null,
    val frase_curta_card: String? = null,
    val total_questoes: Int = 0
)

// ─── Dashboard / Painel de Estudo ────────────────────────────

data class AcaoRecomendada(
    val chave: String = "",
    val titulo: String = "",
    val descricao: String = "",
    val href: String = "",
    val emoji: String = "⚡",
    val urgencia: String = "media"
)

data class RadarItem(
    val assunto_id: String = "",
    val assunto: String = "",
    val materia: String? = null,
    val respondidas: Int = 0,
    val acertos: Int = 0,
    val taxa: Int? = null,
    val questoes_no_concurso: Int = 0,
    val situacao: String = ""
)

data class RadarResumo(
    val fracos: List<RadarItem> = emptyList(),
    val pontos_cegos: List<RadarItem> = emptyList(),
    val total_assuntos: Int = 0,
    val dominados: Int = 0,
    val respondidas: Int = 0,
    val acertos: Int = 0,
    val taxa: Int? = null
)

data class ProjecaoNota(
    val disponivel: Boolean = false,
    val nota_projetada: Double? = null,
    val nota_corte: Double? = null,
    val escala: String? = null,
    val mensagem: String? = null
)

data class PainelData(
    val concurso: ConcursoItem? = null,
    val total_questoes_concurso: Int = 0,
    val simulados_concluidos: Int = 0,
    val dias_para_prova: Int? = null,
    val reta_final: Boolean = false,
    val revisoes_hoje: Int = 0,
    val erros_abertos: Int = 0,
    val acoes: List<AcaoRecomendada> = emptyList(),
    val radar: RadarResumo? = null,
    val projecao: ProjecaoNota? = null
)

// ─── Questões & Filtros ──────────────────────────────────────

data class MateriaFiltro(
    val id: String = "",
    val nome: String = "",
    val icone_emoji: String? = null,
    val total_questoes: Int = 0
)

data class FiltrosData(
    val concursos: List<ConcursoItem> = emptyList(),
    val materias: List<MateriaFiltro> = emptyList(),
    val anos: List<Int> = emptyList(),
    val total: Int = 0
)

data class AlternativaItem(
    val letra: String = "",
    val texto: String = ""
)

data class QuestaoConcursoRef(
    val id: String? = null,
    val sigla: String? = null,
    val nome: String? = null,
    val emoji: String? = null,
    val cor_tema: String? = null
)

data class QuestaoMateriaRef(
    val id: String? = null,
    val nome: String? = null,
    val icone_emoji: String? = null
)

data class QuestaoAssuntoRef(
    val id: String? = null,
    val nome: String? = null
)

data class QuestaoItem(
    val id: String = "",
    val texto_base: String? = null,
    val enunciado: String = "",
    val alternativas: List<AlternativaItem> = emptyList(),
    val ano: Int? = null,
    val banca: String? = null,
    val dificuldade: String? = "medio",
    val figura_descricao: String? = null,
    val figura_svg: String? = null,
    val figura_url: String? = null,
    val anulada: Boolean = false,
    val tem_comentario: Boolean = false,
    val vezes_respondida: Int = 0,
    val vezes_acertada: Int = 0,
    val concursos: QuestaoConcursoRef? = null,
    val materias: QuestaoMateriaRef? = null,
    val assuntos: QuestaoAssuntoRef? = null
)

data class QuestoesPageData(
    val items: List<QuestaoItem> = emptyList(),
    val total: Int = 0,
    val page: Int = 1,
    val per_page: Int = 10,
    val total_pages: Int = 1
)

data class ResponderRequest(
    val resposta_dada: String,
    val tempo_gasto_segundos: Int,
    val chutou: Boolean = false
)

data class ResolucaoPasso(
    val titulo: String? = null,
    val conteudo: String? = null,
    val formula: String? = null
)

data class RevisaoInfo(
    val agendada_para: String? = null,
    val etapa: Int? = null,
    val aprendida: Boolean = false,
    val entrou_na_fila: Boolean = false
)

data class ResponderResult(
    val correta: Boolean = false,
    val resposta_correta: String = "",
    val explicacao: String? = null,
    val resolucao_passos: List<ResolucaoPasso>? = null,
    val xp_ganho: Int = 0,
    val xp_total: Int = 0,
    val novo_combo: Int = 0,
    val streak_dias: Int = 0,
    val subiu_nivel: Boolean = false,
    val nivel: NivelInfo? = null,
    val frase_motivacional: String? = null,
    val anulada: Boolean = false,
    val chutou: Boolean = false,
    val revisao: RevisaoInfo? = null
)

// ─── Simulados ───────────────────────────────────────────────

data class SimuladoStartRequest(
    val concurso: String,
    val tipo: String,
    val total_questoes: Int? = null,
    val duracao_minutos: Int? = null
)

data class SimuladoStartData(
    val simulado_id: String = "",
    val tipo: String = "",
    val total_questoes: Int = 0,
    val duracao_minutos: Int = 10,
    val iniciado_em: String? = null,
    val questoes: List<QuestaoItem> = emptyList()
)

data class SimuladoProgressoRequest(
    val respostas: Map<String, String>
)

data class SimuladoFinalizarRequest(
    val respostas: Map<String, String>,
    val tempo_gasto_segundos: Int
)

data class SimuladoMateriaStat(
    val nome: String = "",
    val emoji: String? = null,
    val total: Int = 0,
    val acertos: Int = 0,
    val taxa: Int = 0
)

data class ResultadoTRI(
    val nota_final: Double? = null,
    val coerencia: Double? = null
)

data class SimuladoDetalhe(
    val questao_id: String = "",
    val enunciado: String = "",
    val materia_nome: String? = null,
    val resposta_dada: String? = null,
    val resposta_correta: String = "",
    val correta: Boolean = false,
    val anulada: Boolean = false,
    val explicacao: String? = null
)

data class SimuladoFinalizarData(
    val simulado_id: String = "",
    val total_questoes: Int = 0,
    val respondidas: Int = 0,
    val em_branco: Int = 0,
    val acertos: Int = 0,
    val erros: Int = 0,
    val pontuacao: Double = 0.0,
    val tempo_gasto_segundos: Int = 0,
    val xp_ganho: Int = 0,
    val xp_total: Int = 0,
    val subiu_nivel: Boolean = false,
    val desempenho_materias: List<SimuladoMateriaStat> = emptyList(),
    val resultado_tri: ResultadoTRI? = null,
    val detalhes: List<SimuladoDetalhe> = emptyList()
)

// ─── Revisões Espaçadas (SRS) ────────────────────────────────

data class RevisoesData(
    val itens: List<QuestaoItem> = emptyList(),
    val vencidas: Int = 0,
    val agendadas_futuras: Int = 0,
    val aprendidas: Int = 0
)

// ─── Ranking ─────────────────────────────────────────────────

data class RankingEntry(
    val posicao: Int = 0,
    val user_id: String = "",
    val apelido: String = "",
    val avatar_url: String? = null,
    val nivel_atual: Int = 1,
    val titulo_nivel: String = "",
    val valor: Long = 0L,
    val percentual_acerto: Double = 0.0
)

data class RankingData(
    val tipo: String = "questoes",
    val periodo: String = "geral",
    val ranking: List<RankingEntry> = emptyList()
)
