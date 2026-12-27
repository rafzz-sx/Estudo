package br.com.batcaverna.app.data

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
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
    suspend fun getMe(): Response<ApiResponse<UserProfile>>

    @PATCH("api/usuarios/me")
    suspend fun patchMe(@Body body: PatchPerfilRequest): Response<ApiResponse<UserProfile>>

    @GET("api/estudo/painel")
    suspend fun getPainel(
        @Query("concurso") concurso: String? = null
    ): Response<ApiResponse<PainelData>>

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

    // ─── Simulados ───────────────────────────────────────────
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

    // ─── Revisões Espaçadas (SRS) ────────────────────────────
    @GET("api/revisoes")
    suspend fun getRevisoes(
        @Query("limite") limite: Int = 20
    ): Response<ApiResponse<RevisoesData>>

    // ─── Ranking ─────────────────────────────────────────────
    @GET("api/ranking")
    suspend fun getRanking(
        @Query("tipo") tipo: String = "questoes",
        @Query("periodo") periodo: String = "geral",
        @Query("concurso") concurso: String? = null,
        @Query("limit") limit: Int = 50
    ): Response<ApiResponse<RankingData>>
}
