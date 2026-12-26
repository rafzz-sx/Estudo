-- ============================================================================
-- BatCaverna — Migração 038: Auditoria Total (Segurança RLS, Storage,
-- Performance de Índices e Suporte a Fotos/Gráficos Reais em Questões)
-- 100% Idempotente e Segura.
-- ============================================================================

BEGIN;

-- ─── 1. SEGURANÇA CRÍTICA: FECHAR RLS ABERTA EM conversa_participantes ──────
DO $$
BEGIN
  IF EXISTS (
    SELECT 1 FROM information_schema.tables
    WHERE table_schema = 'public' AND table_name = 'conversa_participantes'
  ) THEN
    ALTER TABLE conversa_participantes ENABLE ROW LEVEL SECURITY;
    DROP POLICY IF EXISTS conversa_participantes_service ON conversa_participantes;
    REVOKE ALL ON conversa_participantes FROM anon, authenticated;
  END IF;
END $$;

-- ─── 2. SEGURANÇA: ISOLAR MÚSICAS PRIVADAS DOS ALUNOS (PÓS-MIGRATION 037) ───
DO $$
BEGIN
  IF EXISTS (
    SELECT 1 FROM information_schema.columns
    WHERE table_schema = 'public' AND table_name = 'musicas' AND column_name = 'user_id'
  ) THEN
    ALTER TABLE musicas ENABLE ROW LEVEL SECURITY;
    DROP POLICY IF EXISTS "catalogo_publico_select_musicas" ON musicas;
    CREATE POLICY "catalogo_publico_select_musicas"
      ON musicas FOR SELECT TO anon, authenticated
      USING (user_id IS NULL);
  END IF;
END $$;

-- ─── 3. SEGURANÇA: REVOGAR MUTAÇÕES DIRETAS NAS TABELAS OMITIDAS NA 030 ─────
DO $$
DECLARE t TEXT;
BEGIN
  FOREACH t IN ARRAY ARRAY[
    'conversa_participantes',
    'solicitacoes_reset_senha',
    'contatos_publicos',
    'taf_registros',
    'questao_contestacoes',
    'password_reset_tokens',
    'admin_recovery_codes',
    'questoes',
    'bizus',
    'redacao_temas',
    'concursos',
    'materias',
    'assuntos',
    'concurso_materias',
    'concurso_assuntos',
    'musicas',
    'teoria_conteudo',
    'videoaulas'
  ] LOOP
    IF EXISTS (
      SELECT 1 FROM information_schema.tables
      WHERE table_schema = 'public' AND table_name = t
    ) THEN
      EXECUTE format('ALTER TABLE %I ENABLE ROW LEVEL SECURITY', t);
      EXECUTE format('REVOKE INSERT, UPDATE, DELETE, TRUNCATE ON %I FROM anon, authenticated', t);
    END IF;
  END LOOP;
END $$;

-- ─── 4. SEGURANÇA & BUG STORAGE: ÁUDIOS NO BUCKET media + BLOQUEIO DE LIST ──
-- 4.1 Inclui MIME types de áudio que faltavam na migration 025 (corrigindo o fallback Base64 no chat)
UPDATE storage.buckets
SET allowed_mime_types = ARRAY[
  'image/png', 'image/jpeg', 'image/jpg', 'image/webp', 'image/gif', 'image/avif',
  'video/mp4', 'video/webm', 'video/quicktime', 'video/x-m4v',
  'audio/webm', 'audio/mp4', 'audio/ogg', 'audio/opus', 'audio/mpeg',
  'audio/wav', 'audio/aac', 'audio/x-m4a'
]
WHERE id = 'media';

-- 4.2 Remove permissão pública de LIST em storage.objects (impede enumeração de user_ids/áudios).
-- Como o bucket tem public = true, arquivos continuam acessíveis pela URL direta sem permitir listar pastas.
DROP POLICY IF EXISTS "Leitura publica de media" ON storage.objects;

-- ─── 5. SEGURANÇA SOCIAL: REGISTRAR QUEM APLICOU O BLOQUEIO EM amizades ─────
ALTER TABLE amizades
  ADD COLUMN IF NOT EXISTS bloqueado_por UUID REFERENCES users(id) ON DELETE SET NULL;

-- ─── 6. BANCO DE QUESTÕES: SUPORTE NATIVO A FOTOS E GRÁFICOS REAIS ──────────
ALTER TABLE questoes
  ADD COLUMN IF NOT EXISTS figura_url TEXT;

COMMENT ON COLUMN questoes.figura_url IS
  'URL HTTPS otimizada (WebP/PNG no Storage) da imagem, foto ou gráfico oficial da questão.';

-- ─── 7. PERFORMANCE: ÍNDICES COMPOSTOS E PARCIAIS DE ALTA VELOCIDADE ────────

-- Listagem principal de questões ativas/não-anuladas (/api/questoes)
CREATE INDEX IF NOT EXISTS idx_questoes_listagem
  ON questoes (concurso_id, materia_id, assunto_id, ano DESC, criado_em DESC)
  WHERE ativa = TRUE AND (anulada IS NULL OR anulada = FALSE);

-- Fila administrativa de resoluções pendentes (/api/admin/questoes/pendentes)
CREATE INDEX IF NOT EXISTS idx_questoes_pendentes_admin
  ON questoes (vezes_respondida DESC, vezes_acertada ASC)
  WHERE ativa = TRUE AND (resolucao_status = 'pendente' OR explicacao IS NULL);

-- Histórico de respostas por usuário + questão (anti-farm, caderno de erros e diagnóstico)
CREATE INDEX IF NOT EXISTS idx_uqr_user_questao_data
  ON user_questao_respostas (user_id, questao_id, respondido_em DESC);

-- Ranking semanal e mensal de questões (covering index em respondido_em)
CREATE INDEX IF NOT EXISTS idx_uqr_respondido_user_correta
  ON user_questao_respostas (respondido_em DESC, user_id, correta);

-- Chat: elimina Sequential Scan no OR (user_id_a = $1 OR user_id_b = $1)
CREATE INDEX IF NOT EXISTS idx_conversas_user_a_msg
  ON conversas (user_id_a, ultima_mensagem_em DESC);

CREATE INDEX IF NOT EXISTS idx_conversas_user_b_msg
  ON conversas (user_id_b, ultima_mensagem_em DESC);

-- Chat: últimas 50 mensagens DESC, marcação de não lidas e moderação por autor
CREATE INDEX IF NOT EXISTS idx_mc_conversa_desc
  ON mensagem_chat (conversa_id, enviado_em DESC);

CREATE INDEX IF NOT EXISTS idx_mc_nao_lidas
  ON mensagem_chat (conversa_id, autor_id)
  WHERE lida = FALSE;

CREATE INDEX IF NOT EXISTS idx_mc_autor_sinalizada
  ON mensagem_chat (autor_id)
  WHERE sinalizada_para_revisao = TRUE;

-- Notificações: listagem ordenada por usuário e contagem rápida de não lidas
CREATE INDEX IF NOT EXISTS idx_notif_user_criada_desc
  ON notificacoes (user_id, criada_em DESC);

CREATE INDEX IF NOT EXISTS idx_notif_user_nao_lidas
  ON notificacoes (user_id, expira_em)
  WHERE lida = FALSE;

-- Simulados em andamento (GET /api/simulados/em-andamento)
CREATE INDEX IF NOT EXISTS idx_simulados_em_andamento
  ON simulados (user_id, iniciado_em DESC)
  WHERE finalizado_em IS NULL;

-- Sessões de estudo ativas (chamado a cada 30s no heartbeat e radar de esquadrão)
CREATE INDEX IF NOT EXISTS idx_ss_ativa_user
  ON study_sessions (user_id, iniciada_em DESC)
  WHERE finalizada_em IS NULL;

CREATE INDEX IF NOT EXISTS idx_ss_ativas_atividade
  ON study_sessions (ultima_atividade_em DESC, user_id)
  WHERE finalizada_em IS NULL;

-- Ranking por concurso, privacidade, top matéria, exclusão de questões e auditoria
CREATE INDEX IF NOT EXISTS idx_ucf_concurso
  ON user_concurso_favoritos (concurso_id);

CREATE INDEX IF NOT EXISTS idx_ups_ocultos
  ON user_privacy_settings (user_id)
  WHERE ocultar_do_ranking = TRUE;

CREATE INDEX IF NOT EXISTS idx_ums_user_top
  ON user_materia_stats (user_id, questoes_respondidas DESC);

CREATE INDEX IF NOT EXISTS idx_qi_questao_id
  ON questao_importadas (questao_id);

CREATE INDEX IF NOT EXISTS idx_aal_acao_criado
  ON admin_audit_log (acao, criado_em DESC);

COMMIT;
