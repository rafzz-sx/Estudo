import { NextRequest, NextResponse } from 'next/server';
import { createServerSupabaseClient } from '@/lib/supabase';
import { lerTudo } from '@/lib/contagens';
import { getAuthUserFromRequest } from '@/lib/auth';
import { uuidOuNulo } from '@/lib/seguranca';

/**
 * Gestão de contas pelo painel admin.
 *
 * O GET listava, mas a tela era só leitura: não havia como promover um
 * moderador nem suspender quem estivesse abusando do chat. A única saída
 * era editar a linha na mão no Supabase. O PATCH abaixo resolve isso.
 */

async function exigirAdmin(req: NextRequest) {
  const user = await getAuthUserFromRequest(req);
  return user?.role === 'admin' ? user : null;
}

// ─── GET: lista de contas ────────────────────────────────────
export async function GET(req: NextRequest) {
  try {
    if (!(await exigirAdmin(req))) {
      return NextResponse.json(
        { success: false, error: 'Acesso restrito a administradores' },
        { status: 403 }
      );
    }

    const supabase = createServerSupabaseClient();

    // `banner_url` saiu do select: é uma imagem em base64 de até 16 MB
    // guardada na própria linha, e a listagem não a exibe. Com algumas
    // dezenas de banners grandes a resposta passava de 100 MB. E a leitura
    // passou a paginar — o PostgREST corta em 1.000 linhas.
    let users: any[];
    try {
      users = await lerTudo<any>(() =>
        supabase
          .from('users')
          .select(
            `id, nome, apelido, email, email_verified, role, xp_total, nivel_atual,
             streak_dias, avatar_url, criado_em, ultimo_login_em,
             ativo, suspenso_ate, motivo_suspensao,
             total_questoes_respondidas, total_acertos, tempo_estudo_total_segundos,
             user_concurso_favoritos (
               concursos (
                 sigla, nome
               )
             )`
          )
          .order('criado_em', { ascending: false })
      );
    } catch (uErr) {
      console.error('Erro ao buscar usuários no admin:', uErr);
      return NextResponse.json(
        { success: false, error: 'Erro ao buscar usuários' },
        { status: 500 }
      );
    }

    // Histórico de trocas de apelido.
    //
    // Isto aqui consultava `admin_audit_logs` (com "s") e as colunas
    // `alvo_id` / `detalhes_json`. A tabela chama `admin_audit_log` e as
    // colunas são `entidade_id` / `detalhes` — a consulta falhava calada e
    // o histórico voltava sempre vazio, sem nunca dar erro na tela.
    const { data: auditoria } = await supabase
      .from('admin_audit_log')
      .select('entidade_id, detalhes, criado_em')
      .eq('acao', 'troca_apelido')
      .order('criado_em', { ascending: true });

    const historico: Record<string, { apelido: string; data: string }[]> = {};

    for (const log of auditoria ?? []) {
      const alvo = log.entidade_id;
      const anterior = (log.detalhes as Record<string, unknown> | null)
        ?.apelido_antigo;
      if (!alvo || !anterior) continue;
      (historico[alvo] ??= []).push({
        apelido: String(anterior),
        data: log.criado_em,
      });
    }

    const agora = Date.now();

    // Detector de Grinder / Autoclicker baseado no tempo REAL registrado por questão
    // (evita falsos positivos de usuários que apenas não ligam o cronômetro da sessão).
    const idsAltoVolume = (users ?? [])
      .filter((u) => (u.total_questoes_respondidas || 0) >= 25)
      .map((u) => u.id);

    const ritmoPorUsuario = new Map<string, { somaSeg: number; qtd: number; ultraRapidas: number }>();
    if (idsAltoVolume.length > 0) {
      for (let i = 0; i < idsAltoVolume.length; i += 100) {
        const lote = idsAltoVolume.slice(i, i + 100);
        const { data: amostras } = await supabase
          .from('user_questao_respostas')
          .select('user_id, tempo_gasto_segundos')
          .in('user_id', lote)
          .order('respondido_em', { ascending: false })
          .limit(3000);

        for (const a of amostras ?? []) {
          const seg = Number(a.tempo_gasto_segundos);
          if (!Number.isFinite(seg) || seg < 0) continue;
          const acc = ritmoPorUsuario.get(a.user_id) ?? { somaSeg: 0, qtd: 0, ultraRapidas: 0 };
          acc.somaSeg += seg;
          acc.qtd += 1;
          if (seg <= 3) acc.ultraRapidas += 1;
          ritmoPorUsuario.set(a.user_id, acc);
        }
      }
    }

    const lista = (users ?? []).map((u) => {
      const suspenso =
        !!u.suspenso_ate && new Date(u.suspenso_ate).getTime() > agora;
      const concursoFav = u.user_concurso_favoritos?.[0]?.concursos;
      const respondidas = u.total_questoes_respondidas || 0;
      const acertos = u.total_acertos || 0;
      const tempoSegundos = Number(u.tempo_estudo_total_segundos) || 0;

      const ritmo = ritmoPorUsuario.get(u.id);
      const mediaSegundos =
        ritmo && ritmo.qtd >= 10
          ? Number((ritmo.somaSeg / ritmo.qtd).toFixed(1))
          : null;
      // Suspeito somente se houver >= 25 amostras reais de questão e média < 3.5s/questão com >= 60% ultra-rápidas
      const suspeitoGrinder = Boolean(
        ritmo &&
          ritmo.qtd >= 25 &&
          mediaSegundos !== null &&
          mediaSegundos < 3.5 &&
          ritmo.ultraRapidas / ritmo.qtd >= 0.6
      );
      const taxa = respondidas > 0 ? Math.round((acertos / respondidas) * 100) : null;

      return {
        ...u,
        concurso_alvo: concursoFav?.sigla || null,
        concurso_nome: concursoFav?.nome || null,
        taxa_acerto: taxa,
        total_questoes_respondidas: respondidas,
        total_acertos: acertos,
        tempo_estudo_total_segundos: tempoSegundos,
        media_segundos_questao: mediaSegundos,
        suspeito_grinder: suspeitoGrinder,
        apelidos_antigos: (historico[u.id] ?? []).map((h) => h.apelido),
        historico_detalhado: historico[u.id] ?? [],
        // Estado já resolvido, para a tela não repetir a regra.
        situacao: u.ativo === false ? 'desativada' : suspenso ? 'suspensa' : 'ativa',
      };
    });

    return NextResponse.json({
      success: true,
      data: lista,
      total: lista.length,
    });
  } catch (error) {
    console.error('GET /api/admin/usuarios error:', error);
    return NextResponse.json(
      { success: false, error: 'Erro interno do servidor' },
      { status: 500 }
    );
  }
}

// ─── PATCH: moderação de conta ───────────────────────────────
/**
 * Body: { user_id, acao, dias?, motivo? }
 *
 * acao:
 *   'promover'   -> vira admin
 *   'rebaixar'   -> volta a user
 *   'suspender'  -> bloqueia por `dias` (padrão 7)
 *   'liberar'    -> tira suspensão e reativa
 *   'desativar'  -> bloqueia sem prazo
 */
const ACOES = new Set([
  'promover',
  'rebaixar',
  'suspender',
  'liberar',
  'desativar',
  'ajuste_tatico',
  'ajuste_dados',
]);

export async function PATCH(req: NextRequest) {
  try {
    const admin = await exigirAdmin(req);
    if (!admin) {
      return NextResponse.json(
        { success: false, error: 'Acesso restrito a administradores' },
        { status: 403 }
      );
    }

    const body = await req.json().catch(() => ({}));
    const userId = uuidOuNulo(body?.user_id);
    const acao: string = String(body?.acao ?? '');
    const motivo: string | null = body?.motivo
      ? String(body.motivo).slice(0, 300)
      : null;
    const dias = Math.min(365, Math.max(1, Number(body?.dias) || 7));

    if (!userId || !ACOES.has(acao)) {
      return NextResponse.json(
        { success: false, error: 'Informe um usuário válido e uma ação válida.' },
        { status: 400 }
      );
    }

    // Um admin não se rebaixa nem se suspende sozinho: seria a forma mais
    // fácil de ficar sem nenhum administrador na plataforma.
    if (userId === admin.id && acao !== 'liberar') {
      return NextResponse.json(
        {
          success: false,
          error: 'Você não pode aplicar esta ação na sua própria conta.',
        },
        { status: 400 }
      );
    }

    const supabase = createServerSupabaseClient();

    const { data: alvo } = await supabase
      .from('users')
      .select('id, apelido, role')
      .eq('id', userId)
      .maybeSingle();

    if (!alvo) {
      return NextResponse.json(
        { success: false, error: 'Usuário não encontrado.' },
        { status: 404 }
      );
    }

    // Rebaixar o último admin deixaria o painel inacessível para sempre.
    if (acao === 'rebaixar' && alvo.role === 'admin') {
      const { count } = await supabase
        .from('users')
        .select('id', { count: 'exact', head: true })
        .eq('role', 'admin');

      if ((count ?? 0) <= 1) {
        return NextResponse.json(
          {
            success: false,
            error: 'Este é o único administrador. Promova outro antes.',
          },
          { status: 400 }
        );
      }
    }

    const agora = new Date().toISOString();
    let mudanca: Record<string, unknown> = { moderado_em: agora };
    let mensagem = '';

    switch (acao) {
      case 'promover':
        mudanca = { ...mudanca, role: 'admin' };
        mensagem = `${alvo.apelido} agora é administrador.`;
        break;

      case 'rebaixar':
        mudanca = { ...mudanca, role: 'user' };
        mensagem = `${alvo.apelido} voltou a ser usuário comum.`;
        break;

      case 'suspender': {
        const ate = new Date(Date.now() + dias * 86_400_000).toISOString();
        mudanca = {
          ...mudanca,
          suspenso_ate: ate,
          motivo_suspensao: motivo,
          suspenso_por: admin.id,
        };
        mensagem = `${alvo.apelido} suspenso por ${dias} dia(s).`;
        break;
      }

      case 'desativar':
        mudanca = {
          ...mudanca,
          ativo: false,
          motivo_suspensao: motivo,
          suspenso_por: admin.id,
        };
        mensagem = `A conta de ${alvo.apelido} foi desativada.`;
        break;

      case 'liberar':
        mudanca = {
          ...mudanca,
          ativo: true,
          suspenso_ate: null,
          motivo_suspensao: null,
          suspenso_por: null,
        };
        mensagem = `${alvo.apelido} está liberado.`;
        break;

      case 'ajuste_tatico': {
        if (typeof body?.streak_dias === 'number' && body.streak_dias >= 0) {
          mudanca.streak_dias = Math.floor(body.streak_dias);
        }
        if (typeof body?.xp_total === 'number' && body.xp_total >= 0) {
          mudanca.xp_total = Math.floor(body.xp_total);
        }
        if (body?.resetar_avatar === true) {
          mudanca.avatar_url = null;
        }
        mensagem = `Dados de ${alvo.apelido} ajustados com sucesso.`;
        break;
      }
    }

    const { data, error } = await supabase
      .from('users')
      .update(mudanca)
      .eq('id', userId)
      .select('id, apelido, role, ativo, suspenso_ate, motivo_suspensao, streak_dias, xp_total, avatar_url')
      .single();

    if (error) throw error;

    // Suspender, desativar ou rebaixar deve derrubar a sessão em curso imediatamente:
    // sem isso o token de 10 horas continuaria valendo até expirar sozinho.
    if (['suspender', 'desativar', 'rebaixar'].includes(acao)) {
      const expiradaAgora = new Date(Date.now() - 1000).toISOString();
      await Promise.all([
        supabase.from('refresh_tokens').delete().eq('user_id', userId),
        supabase
          .from('users')
          .update({ sessao_expira_em: expiradaAgora })
          .eq('id', userId),
      ]);
    }

    // O usuário precisa saber o que aconteceu com a conta dele.
    await supabase.from('notificacoes').insert({
      user_id: userId,
      tipo: 'sistema',
      titulo:
        acao === 'promover'
          ? 'Você virou administrador'
          : acao === 'liberar'
          ? 'Sua conta foi liberada'
          : acao === 'rebaixar'
          ? 'Suas permissões mudaram'
          : acao === 'ajuste_tatico'
          ? 'Sincronização de Perfil'
          : 'Sua conta foi restringida',
      mensagem: motivo ?? mensagem,
    });

    await supabase.from('admin_audit_log').insert({
      admin_id: admin.id,
      acao: `conta_${acao}`,
      entidade_afetada: 'users',
      entidade_id: userId,
      detalhes: { apelido: alvo.apelido, motivo, dias: acao === 'suspender' ? dias : null },
    });

    return NextResponse.json({ success: true, data, mensagem });
  } catch (error) {
    console.error('PATCH /api/admin/usuarios error:', error);
    return NextResponse.json(
      { success: false, error: 'Erro ao aplicar a ação na conta.' },
      { status: 500 }
    );
  }
}
