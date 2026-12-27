package br.com.batcaverna.app.data

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface BatCavernaApi {

    // ─── Autenticação ────────────────────────────────────────
    @POST("api/auth/login")
    suspend fun login(@Body body: LoginRequest): Response<ApiResponse<AuthData>>

    @POST("api/auth/register")
    suspend fun register(@Body body: RegisterRequest): Response<ApiResponse<AuthData>>

    @POST("api/auth/logout")
    suspend fun logout(@Body body: LogoutRequest): Response<ApiResponse<Any>>

    // ─── Usuário & Dashboard ─────────────────────────────────
    @GET("api/usuarios/me")
    suspend fun getMe(
        @Query("completo") completo: Int? = null
    ): Response<ApiResponse<UserProfile>>

    @PATCH("api/usuarios/me")
    suspend fun patchMe(@Body body: PatchPerfilRequest): Response<ApiResponse<UserProfile>>

    @GET("api/usuarios/me/concursos-favoritos")
    suspend fun getConcursosFavoritos(): Response<ApiResponse<List<String>>>

    @PUT("api/usuarios/me/concursos-favoritos")
    suspend fun putConcursosFavoritos(
        @Body body: ConcursosFavoritosRequest
    ): Response<ApiResponse<Any>>

    @GET("api/usuarios/me/badges")
    suspend fun getMinhasBadges(): Response<ApiResponse<MinhasBadgesData>>

    @GET("api/usuarios/{id}/mini-perfil")
    suspend fun getMiniPerfil(
        @Path("id") id: String
    ): Response<ApiResponse<MiniPerfilData>>

    @POST("api/amizades/solicitar")
    suspend fun solicitarAmizade(
        @Body body: SolicitarAmizadeRequest
    ): Response<ApiResponse<Any>>

    @GET("api/estudo/painel")
    suspend fun getPainel(
        @Query("concurso") concurso: String? = null
    ): Response<ApiResponse<PainelData>>

    // ─── Sessões de Estudo Ao Vivo & Radar Amigos ────────────
    @GET("api/study-sessions/status")
    suspend fun getStudyStatus(): Response<ApiResponse<StudyStatusData>>

    @POST("api/study-sessions/start")
    suspend fun startStudySession(
        @Body body: StudyStartRequest = StudyStartRequest()
    ): Response<ApiResponse<StudyStartData>>

    @POST("api/study-sessions/heartbeat")
    suspend fun heartbeatStudySession(
        @Body body: StudyHeartbeatRequest
    ): Response<ApiResponse<StudyHeartbeatData>>

    @POST("api/study-sessions/stop")
    suspend fun stopStudySession(): Response<ApiResponse<Any>>

    @GET("api/estudo/amigos-estudando")
    suspend fun getAmigosEstudando(): Response<ApiResponse<AmigosEstudandoData>>

    // ─── Notificações Nativas ────────────────────────────────
    @GET("api/usuarios/me/notificacoes")
    suspend fun getNotificacoes(
        @Query("apenas_nao_lidas") apenasNaoLidas: String? = null
    ): Response<ApiResponse<NotificacoesData>>

    @PUT("api/usuarios/me/notificacoes")
    suspend fun marcarTodasNotificacoesLidas(): Response<ApiResponse<Any>>

    @PUT("api/usuarios/me/notificacoes/{id}/marcar-lida")
    suspend fun marcarNotificacaoLida(
        @Path("id") id: String
    ): Response<ApiResponse<Any>>

    @DELETE("api/usuarios/me/notificacoes/{id}")
    suspend fun apagarNotificacao(
        @Path("id") id: String
    ): Response<ApiResponse<Any>>

    @DELETE("api/usuarios/me/notificacoes")
    suspend fun limparNotificacoesLidas(
        @Query("tudo") tudo: String? = null
    ): Response<ApiResponse<Any>>

    // ─── Concursos & Questões ────────────────────────────────
    @GET("api/concursos")
    suspend fun getConcursos(): Response<ApiResponse<List<ConcursoItem>>>

    @GET("api/questoes/filtros")
    suspend fun getFiltros(
        @Query("concurso") concurso: String? = null,
        @Query("materia") materia: String? = null
    ): Response<ApiResponse<FiltrosData>>

    @GET("api/questoes")
    suspend fun getQuestoes(
        @Query("page") page: Int = 1,
        @Query("per_page") perPage: Int = 10,
        @Query("concurso") concurso: String? = null,
        @Query("materia") materia: String? = null,
        @Query("ano") ano: String? = null,
        @Query("dificuldade") dificuldade: String? = null,
        @Query("busca") busca: String? = null,
        @Query("nao_respondidas") naoRespondidas: String? = null
    ): Response<ApiResponse<QuestoesPageData>>

    @POST("api/questoes/{id}/responder")
    suspend fun responderQuestao(
        @Path("id") id: String,
        @Body body: ResponderRequest
    ): Response<ApiResponse<ResponderResult>>

    @POST("api/questoes/{id}/contestar")
    suspend fun contestarQuestao(
        @Path("id") id: String,
        @Body body: ContestarQuestaoRequest
    ): Response<ApiResponse<Any>>

    // ─── Simulados & Histórico ───────────────────────────────
    @POST("api/simulados/start")
    suspend fun startSimulado(
        @Body body: SimuladoStartRequest
    ): Response<ApiResponse<SimuladoStartData>>

    @PATCH("api/simulados/{id}/progresso")
    suspend fun salvarProgressoSimulado(
        @Path("id") id: String,
        @Body body: SimuladoProgressoRequest
    ): Response<ApiResponse<Any>>

    @POST("api/simulados/{id}/finalizar")
    suspend fun finalizarSimulado(
        @Path("id") id: String,
        @Body body: SimuladoFinalizarRequest
    ): Response<ApiResponse<SimuladoFinalizarData>>

    @GET("api/simulados/historico")
    suspend fun getSimuladosHistorico(
        @Query("concurso") concurso: String? = null
    ): Response<ApiResponse<SimuladoHistoricoData>>

    // ─── Revisões Espaçadas (SRS) ────────────────────────────
    @GET("api/revisoes")
    suspend fun getRevisoes(
        @Query("limite") limite: Int = 25,
        @Query("futuras") futuras: String? = null
    ): Response<ApiResponse<RevisoesData>>

    @DELETE("api/revisoes")
    suspend fun removerDaRevisao(
        @Query("questao_id") questaoId: String
    ): Response<ApiResponse<Any>>

    // ─── Caderno de Erros ────────────────────────────────────
    @GET("api/caderno-erros")
    suspend fun getCadernoErros(
        @Query("concurso") concurso: String? = null,
        @Query("resolvidas") resolvidas: String? = null,
        @Query("agrupar") agrupar: String = "assunto"
    ): Response<ApiResponse<CadernoErrosData>>

    @PATCH("api/caderno-erros")
    suspend fun patchCadernoErros(
        @Body body: PatchCadernoRequest
    ): Response<ApiResponse<Any>>

    // ─── Bizus & Macetes ─────────────────────────────────────
    @GET("api/bizus")
    suspend fun getBizus(
        @Query("concurso") concurso: String? = null,
        @Query("impacto") impacto: String? = null,
        @Query("favoritos") favoritos: String? = null,
        @Query("busca") busca: String? = null,
        @Query("page") page: Int = 1,
        @Query("per_page") perPage: Int = 30
    ): Response<ApiResponse<BizusPageData>>

    @POST("api/bizus/{id}/favoritar")
    suspend fun favoritarBizu(
        @Path("id") id: String
    ): Response<ApiResponse<FavoritarBizuData>>

    // ─── Ranking ─────────────────────────────────────────────
    @GET("api/ranking")
    suspend fun getRanking(
        @Query("tipo") tipo: String = "questoes",
        @Query("periodo") periodo: String = "geral",
        @Query("concurso") concurso: String? = null,
        @Query("limit") limit: Int = 50
    ): Response<ApiResponse<RankingData>>
}
