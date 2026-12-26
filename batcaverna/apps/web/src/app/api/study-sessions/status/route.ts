import { NextRequest, NextResponse } from 'next/server';
import { createServerSupabaseClient } from '@/lib/supabase';
import { lerTudo } from '@/lib/contagens';
import { getAuthUserFromRequest } from '@/lib/auth';
import {
  LIMITE_MAXIMO_SESSAO_SEGUNDOS,
  buscarSessaoAtiva,
} from '@/lib/sessao-estudo';

async function getUserFromRequest(req: NextRequest): Promise<string | null> {
  // Aceita cookie (navegador) e header Bearer (app/mobile).
  const user = await getAuthUserFromRequest(req);
  return user?.id ?? null;
}

// GET /api/study-sessions/status — Obter status da sessão ativa e tempo total acumulado
export async function GET(req: NextRequest) {
  try {
    const userId = await getUserFromRequest(req);
    if (!userId) return NextResponse.json({ success: false, error: 'Não autorizado' }, { status: 401 });

    const supabase = createServerSupabaseClient();

    // Executa em paralelo: sessão ativa + histórico único de sessões do usuário
    // (elimina a leitura duplicada de study_sessions para "hoje" vs "total").
    const agoraBRT = new Date(Date.now() - 3 * 3600_000);
    const inicioDoDiaISO = new Date(
      Date.UTC(agoraBRT.getUTCFullYear(), agoraBRT.getUTCMonth(), agoraBRT.getUTCDate(), 3, 0, 0, 0)
    ).toISOString();

    const [activeSession, allSessions] = await Promise.all([
      buscarSessaoAtiva(supabase, userId),
      lerTudo<{ duracao_segundos: number | null; iniciada_em: string | null }>(() =>
        supabase
          .from('study_sessions')
          .select('duracao_segundos, iniciada_em')
          .eq('user_id', userId)
      ),
    ]);

    let tempoEstudoHoje = 0;
    let tempoEstudoTotal = 0;
    for (const s of allSessions) {
      const dur = s.duracao_segundos || 0;
      tempoEstudoTotal += dur;
      if (s.iniciada_em && s.iniciada_em >= inicioDoDiaISO) {
        tempoEstudoHoje += dur;
      }
    }

    return NextResponse.json({
      success: true,
      data: {
        sessao_ativa: activeSession ? {
          id: activeSession.id,
          duracao_segundos: activeSession.duracao_segundos || 0,
          multiplicador: activeSession.multiplicador_continuidade_atual || 1.0,
          xp_ganho_na_sessao: activeSession.xp_ganho_na_sessao || 0,
          tempo_restante_8h_segundos: Math.max(0, LIMITE_MAXIMO_SESSAO_SEGUNDOS - (activeSession.duracao_segundos || 0)),
          iniciada_em: activeSession.iniciada_em,
        } : null,
        tempo_estudo_hoje_segundos: tempoEstudoHoje,
        tempo_estudo_total_segundos: tempoEstudoTotal,
        limite_maximo_sessao_segundos: LIMITE_MAXIMO_SESSAO_SEGUNDOS,
      },
    });
  } catch (error) {
    console.error('GET /api/study-sessions/status error:', error);
    return NextResponse.json({ success: false, error: 'Erro ao consultar status' }, { status: 500 });
  }
}
