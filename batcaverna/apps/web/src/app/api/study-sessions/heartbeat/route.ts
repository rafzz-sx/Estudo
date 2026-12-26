import { NextRequest, NextResponse, after } from 'next/server';
import { createServerSupabaseClient } from '@/lib/supabase';
import { getAuthUserFromRequest } from '@/lib/auth';
import { calcularNivel } from '@batcaverna/utils';
import { avaliarStreak } from '@/lib/gamificacao';
import { buscarSessaoAtiva, duracaoAceita } from '@/lib/sessao-estudo';
import { notificarAmigosEstudandoComFiltro } from '@/lib/notificacao-amigo';
import { aplicarLimiteAsync } from '@/lib/seguranca';

async function getUserFromRequest(req: NextRequest): Promise<string | null> {
  // Aceita cookie (navegador) e header Bearer (app/mobile).
  const user = await getAuthUserFromRequest(req);
  return user?.id ?? null;
}

// POST /api/study-sessions/heartbeat — Heartbeat sincronizado com precisão exata de segundos
export async function POST(req: NextRequest) {
  try {
    const userId = await getUserFromRequest(req);
    if (!userId) return NextResponse.json({ success: false, error: 'Não autorizado' }, { status: 401 });

    // Rate limit por usuário: no máximo 6 heartbeats por minuto (intervalo normal é 30s)
    const bloqueio = await aplicarLimiteAsync(req, 'study-heartbeat', 6, 60, userId);
    if (bloqueio) return bloqueio;

    const body = await req.json().catch(() => ({}));
    const supabase = createServerSupabaseClient();

    const agora = new Date();

    // Encerra a sessão vencida (8 h ou virada de dia) antes de devolvê-la.
    const session = await buscarSessaoAtiva(supabase, userId, agora);

    if (!session) {
      return NextResponse.json({ success: false, error: 'Nenhuma sessão ativa' }, { status: 404 });
    }

    const duracaoAtualBanco = session.duracao_segundos || 0;

    // O cronômetro da tela é mais preciso que a conta do servidor — só conta
    // com a aba visível — mas não é confiável: era aceito sem teto nenhum, e
    // uma requisição forjada virava milhões de XP. `duracaoAceita` corta no
    // tempo que o relógio realmente andou desde a última gravação.
    const novaDuracao = duracaoAceita(session, body.duracao_segundos, agora);

    // Delta de segundos estudados desde a última atualização no banco
    const diffSegundos = Math.max(0, novaDuracao - duracaoAtualBanco);

    // Calcular blocos de 15min contínuos (900s)
    const blocos15Min = Math.floor(novaDuracao / 900);
    const novosBlocos = Math.max(0, blocos15Min - (session.blocos_continuos_completados || 0));

    // ─── Sincronia de Esquadrão (+10% XP) ──────────────────────
    // Se algum amigo aceito estiver estudando simultaneamente (sessão ativa nos últimos 3 min),
    // ambos ganham +10% (+0.10) de bônus no multiplicador de XP!
    let sincroniaEsquadrao = false;
    let amigosEmSincronia: { id: string; apelido: string }[] = [];

    try {
      const { data: amizades } = await supabase
        .from('amizades')
        .select('user_id_solicitante, user_id_destinatario')
        .or(`user_id_solicitante.eq.${userId},user_id_destinatario.eq.${userId}`)
        .eq('status', 'aceita');

      if (amizades && amizades.length > 0) {
        const amigoIds = amizades.map((a) =>
          a.user_id_solicitante === userId ? a.user_id_destinatario : a.user_id_solicitante
        );

        const tresMinAtrasISO = new Date(agora.getTime() - 3 * 60 * 1000).toISOString();

        const { data: sessoesAmigos } = await supabase
          .from('study_sessions')
          .select('user_id, users:users!user_id (id, apelido)')
          .in('user_id', amigoIds)
          .is('finalizada_em', null)
          .gte('ultima_atividade_em', tresMinAtrasISO);

        if (sessoesAmigos && sessoesAmigos.length > 0) {
          sincroniaEsquadrao = true;
          amigosEmSincronia = sessoesAmigos.map((s: any) => ({
            id: s.user_id,
            apelido: s.users?.apelido || 'Soldado',
          }));
        }
      }
    } catch (errSync) {
      console.warn('Aviso ao checar sincronia de esquadrão:', errSync);
    }

    // ─── Booster de Estudo com Amigo (1.2x com Temporizador) ────
    // Limite tático de 3600 segundos (60 minutos) de booster ativo para evitar farm infinito
    const TEMPO_MAXIMO_BOOSTER = 3600;
    const boosterSegundosUsadosCliente = Number(body.booster_segundos_usados ?? 0);
    const boosterSegundosUsados = Math.min(TEMPO_MAXIMO_BOOSTER, Math.max(0, boosterSegundosUsadosCliente));
    const boosterSegundosRestantes = Math.max(0, TEMPO_MAXIMO_BOOSTER - boosterSegundosUsados);
    const boosterExpirado = boosterSegundosRestantes <= 0;

    // Multiplicador de continuidade: +10% a cada 15min (máx 1.5x)
    // + Booster de Sincronia com Amigo: +20% (+0.20 / total 1.2x base) enquanto o temporizador estiver ativo
    const multiplicadorBase = Math.min(1 + blocos15Min * 0.1, 1.5);
    const boosterAtivo = sincroniaEsquadrao && !boosterExpirado;
    const bonusSincronia = boosterAtivo ? 0.20 : 0;
    const multiplicador = Math.min(Math.round((multiplicadorBase + bonusSincronia) * 100) / 100, 1.7);

    // XP calculado sobre minutos INTEIROS completados nesta sessão (evita 0 XP em <=29s e 2x XP em 30s)
    const minutosAntes = Math.floor(duracaoAtualBanco / 60);
    const minutosDepois = Math.floor(novaDuracao / 60);
    const minutosNovos = Math.max(0, minutosDepois - minutosAntes);
    const xpGanhoNesteIntervalo = Math.max(0, Math.round(minutosNovos * multiplicador));
    const novoXpSessao = (session.xp_ganho_na_sessao || 0) + xpGanhoNesteIntervalo;

    const updatePayload: Record<string, any> = {
      ultima_atividade_em: agora.toISOString(),
      duracao_segundos: novaDuracao,
      blocos_continuos_completados: blocos15Min,
      multiplicador_continuidade_atual: multiplicador,
      xp_ganho_na_sessao: novoXpSessao,
    };

    if (body.dispositivo && (body.dispositivo === 'app' || body.dispositivo === 'web')) {
      if (session.dispositivo_origem !== body.dispositivo) {
        updatePayload.dispositivo_origem = body.dispositivo;
      }
    }

    // Atualizar sessão no Supabase
    await supabase
      .from('study_sessions')
      .update(updatePayload)
      .eq('id', session.id);

    // Filtro Anti-Falso Disparo: Notificar amigos apenas após 2 minutos (120s) de estudo real
    // Usa `after()` para não ser descartado pelo runtime serverless sem atrasar a resposta
    if (novaDuracao >= 120) {
      after(async () => {
        try {
          await notificarAmigosEstudandoComFiltro(supabase, userId, session.id, novaDuracao);
        } catch (errNotif) {
          console.warn('Aviso ao notificar amigos estudando:', errNotif);
        }
      });
    }

    // Atualizar tempo_estudo_total_segundos, XP total, NÍVEL e streak do usuário.
    let nivelDepois = calcularNivel(0);
    let subiuNivel = false;
    let xpTotalDepois = 0;

    if (xpGanhoNesteIntervalo > 0 || diffSegundos > 0) {
      try {
        const { data: userData } = await supabase
          .from('users')
          .select(
            'xp_total, tempo_estudo_total_segundos, streak_dias, maior_streak, ultimo_dia_estudado, escudos_streak, escudo_recarregado_em, escudos_usados_total'
          )
          .eq('id', userId)
          .single();

        const xpAtual = userData?.xp_total || 0;
        xpTotalDepois = xpAtual + xpGanhoNesteIntervalo;

        const nivelAntes = calcularNivel(xpAtual);
        nivelDepois = calcularNivel(xpTotalDepois);
        subiuNivel = nivelDepois.nivel > nivelAntes.nivel;

        // Data no fuso BRT (UTC-3) para consistência com o dia do estudante brasileiro
        const hoje = new Date(agora.getTime() - 3 * 3600_000).toISOString().slice(0, 10);
        const resStreak = avaliarStreak({
          ultimoDiaEstudado: userData?.ultimo_dia_estudado ?? null,
          hoje,
          streakAtual: userData?.streak_dias ?? 0,
          escudos: userData?.escudos_streak,
          recarregadoEm: userData?.escudo_recarregado_em,
        });
        const streak = resStreak.streak;

        await supabase
          .from('users')
          .update({
            xp_total: xpTotalDepois,
            nivel_atual: nivelDepois.nivel,
            tempo_estudo_total_segundos:
              (userData?.tempo_estudo_total_segundos ?? 0) + diffSegundos,
            streak_dias: streak,
            maior_streak: Math.max(userData?.maior_streak ?? 0, streak),
            escudos_streak: resStreak.escudos,
            escudo_recarregado_em: resStreak.recarregado_em,
            escudos_usados_total:
              (userData?.escudos_usados_total ?? 0) +
              (resStreak.usou_escudo ? 1 : 0),
            ultimo_dia_estudado: hoje,
          })
          .eq('id', userId);
      } catch (err) {
        console.warn('Aviso ao atualizar XP/tempo do usuário:', err);
      }
    }

    return NextResponse.json({
      success: true,
      data: {
        session_id: session.id,
        duracao_segundos: novaDuracao,
        xp_ganho_intervalo: xpGanhoNesteIntervalo,
        xp_ganho_total_sessao: novoXpSessao,
        multiplicador,
        sincronia_esquadrao: sincroniaEsquadrao,
        amigos_sincronia: amigosEmSincronia,
        booster_ativo: boosterAtivo,
        booster_multiplicador: 1.2,
        booster_segundos_restantes: boosterSegundosRestantes,
        booster_expirado: boosterExpirado,
        blocos_completados: blocos15Min,
        novos_blocos: novosBlocos,
        // O store precisa disso para atualizar a patente na topbar e
        // disparar a animação de level up sem esperar um refresh.
        xp_total: xpTotalDepois || null,
        nivel: xpGanhoNesteIntervalo > 0 ? nivelDepois : null,
        subiu_nivel: subiuNivel,
      },
    });
  } catch (error) {
    console.error('POST /api/study-sessions/heartbeat error:', error);
    return NextResponse.json({ success: false, error: 'Erro no heartbeat' }, { status: 500 });
  }
}
