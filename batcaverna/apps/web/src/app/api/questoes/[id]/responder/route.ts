import { NextRequest, NextResponse } from 'next/server';
import { createServerSupabaseClient } from '@/lib/supabase';
import { getAuthUserFromRequest } from '@/lib/auth';
import { registrarResposta } from '@/lib/gamificacao';
import { aplicarLimiteAsync, inteiroNaFaixa, uuidOuNulo } from '@/lib/seguranca';

/**
 * POST /api/questoes/[id]/responder
 * Body: { resposta_dada: "B", tempo_gasto_segundos?: number }
 */
export async function POST(
  req: NextRequest,
  { params }: { params: Promise<{ id: string }> }
) {
  try {
    const { id: idBruto } = await params;

    const user = await getAuthUserFromRequest(req);
    if (!user) {
      return NextResponse.json(
        { success: false, error: 'Não autorizado' },
        { status: 401 }
      );
    }

    const bloqueio = await aplicarLimiteAsync(req, 'responder-questao', 60, 60, user.id);
    if (bloqueio) return bloqueio;

    const questaoId = uuidOuNulo(idBruto);
    if (!questaoId) {
      return NextResponse.json(
        { success: false, error: 'Questão inválida' },
        { status: 400 }
      );
    }

    const body = await req.json().catch(() => ({}));
    const respostaDada: string | undefined = typeof body?.resposta_dada === 'string' ? body.resposta_dada : undefined;
    const tempoGasto: number = inteiroNaFaixa(body?.tempo_gasto_segundos, 0, 3600, 0);
    const chutou: boolean = body?.chutou === true;

    if (!respostaDada || !/^[A-Ea-e]$/.test(respostaDada.trim())) {
      return NextResponse.json(
        { success: false, error: 'Resposta inválida' },
        { status: 400 }
      );
    }

    const supabase = createServerSupabaseClient();
    const seteDiasAtrasISO = new Date(Date.now() - 7 * 86_400_000).toISOString();

    // ─── BUSCA PARALELA (1 único round-trip) ─────────────────────────────
    const [qResInicial, uRes, revRes, acertoRecenteRes] = await Promise.all([
      supabase
        .from('questoes')
        .select(
          `id, resposta_correta, anulada, explicacao, explicacao_alternativas,
           resolucao_passos, figura_descricao, figura_svg, figura_url, precisa_resolucao,
           dificuldade, materia_id, concurso_id, bizu_relacionado_id,
           vezes_respondida, vezes_acertada`
        )
        .eq('id', questaoId)
        .single(),
      supabase
        .from('users')
        .select(
          `xp_total, nivel_atual, combo_atual, maior_combo_pessoal, streak_dias,
           maior_streak, ultimo_dia_estudado, total_questoes_respondidas,
           total_acertos, tempo_estudo_total_segundos,
           escudos_streak, escudo_recarregado_em, escudos_usados_total`
        )
        .eq('id', user.id)
        .single(),
      supabase
        .from('revisoes_agendadas')
        .select('id, etapa, agendada_para, total_erros, total_revisoes, ativa')
        .eq('user_id', user.id)
        .eq('questao_id', questaoId)
        .maybeSingle(),
      supabase
        .from('user_questao_respostas')
        .select('id')
        .eq('user_id', user.id)
        .eq('questao_id', questaoId)
        .eq('correta', true)
        .gte('respondido_em', seteDiasAtrasISO)
        .limit(1),
    ]);

    // Fallback seguro se a coluna figura_url ainda não foi migrada no Supabase
    let qRes: any = qResInicial;
    if (
      qResInicial.error &&
      (qResInicial.error.code === '42703' || qResInicial.error.message?.includes('figura_url'))
    ) {
      qRes = await supabase
        .from('questoes')
        .select(
          `id, resposta_correta, anulada, explicacao, explicacao_alternativas,
           resolucao_passos, figura_descricao, figura_svg, precisa_resolucao,
           dificuldade, materia_id, concurso_id, bizu_relacionado_id,
           vezes_respondida, vezes_acertada`
        )
        .eq('id', questaoId)
        .single();
    }

    const questao = qRes.data;
    if (qRes.error || !questao) {
      return NextResponse.json(
        { success: false, error: 'Questão não encontrada' },
        { status: 404 }
      );
    }

    const resultado = await registrarResposta(
      supabase,
      user.id,
      questao,
      respostaDada,
      tempoGasto,
      {
        dadosUsuario: uRes.data,
        dadosRevisao: revRes.data,
        chutou,
        jaAcertouRecentemente: Boolean(acertoRecenteRes.data && acertoRecenteRes.data.length > 0),
      }
    );

    return NextResponse.json({
      success: true,
      data: {
        ...resultado,
        anulada: questao.anulada === true,
        bizu_relacionado_id: questao.bizu_relacionado_id,
      },
    });
  } catch (error) {
    console.error('POST /api/questoes/[id]/responder error:', error);
    return NextResponse.json(
      { success: false, error: 'Erro ao processar resposta' },
      { status: 500 }
    );
  }
}
