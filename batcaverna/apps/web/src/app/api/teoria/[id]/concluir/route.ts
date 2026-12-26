import { NextRequest, NextResponse } from 'next/server';
import { createServerSupabaseClient } from '@/lib/supabase';
import { getAuthUserFromRequest } from '@/lib/auth';
import { calcularNivel } from '@batcaverna/utils';
import { avaliarStreak } from '@/lib/gamificacao';
import { aplicarLimiteAsync, uuidOuNulo } from '@/lib/seguranca';

/**
 * POST /api/teoria/[id]/concluir
 * Marca um conteúdo teórico como estudado e concede XP — de forma atômica,
 * apenas na primeira conclusão de um conteúdo real existente.
 */
const XP_POR_LEITURA = 25;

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

    const bloqueio = await aplicarLimiteAsync(req, 'teoria-concluir', 20, 60, user.id);
    if (bloqueio) return bloqueio;

    const id = uuidOuNulo(idBruto);
    if (!id) {
      return NextResponse.json(
        { success: false, error: 'Conteúdo teórico inválido' },
        { status: 400 }
      );
    }

    const supabase = createServerSupabaseClient();

    // 1. Confirma que o conteúdo teórico existe de fato no banco
    const { data: teoriaExiste } = await supabase
      .from('teoria_conteudo')
      .select('id')
      .eq('id', id)
      .maybeSingle();

    if (!teoriaExiste) {
      return NextResponse.json(
        { success: false, error: 'Conteúdo teórico não encontrado' },
        { status: 404 }
      );
    }

    // 2. Inserção atômica: evita TOCTOU e farm infinito em requisições paralelas.
    // Se já existir (erro 23505 unique_violation), verifica se concluido era false e só
    // credita XP se a atualização condicional mudar de false -> true.
    const agoraIso = new Date().toISOString();
    const { error: insertErr } = await supabase
      .from('user_teoria_progresso')
      .insert({
        user_id: user.id,
        teoria_id: id,
        concluido: true,
        visto_em: agoraIso,
      });

    if (insertErr) {
      if (insertErr.code === '23505') {
        const { data: atualizado } = await supabase
          .from('user_teoria_progresso')
          .update({ concluido: true, visto_em: agoraIso })
          .eq('user_id', user.id)
          .eq('teoria_id', id)
          .eq('concluido', false)
          .select('teoria_id');

        if (!atualizado || atualizado.length === 0) {
          return NextResponse.json({
            success: true,
            data: { xp_ganho: 0, ja_concluido: true },
          });
        }
      } else {
        throw insertErr;
      }
    }

    const { data: dados } = await supabase
      .from('users')
      .select('xp_total, streak_dias, maior_streak, ultimo_dia_estudado, escudos_streak, escudo_recarregado_em, escudos_usados_total')
      .eq('id', user.id)
      .single();

    const xpAntes = dados?.xp_total ?? 0;
    const xpDepois = xpAntes + XP_POR_LEITURA;
    const nivelAntes = calcularNivel(xpAntes);
    const nivel = calcularNivel(xpDepois);

    // Data em BRT (UTC-3)
    const hoje = new Date(Date.now() - 3 * 3600_000).toISOString().slice(0, 10);
    const resStreak = avaliarStreak({
      ultimoDiaEstudado: dados?.ultimo_dia_estudado ?? null,
      hoje,
      streakAtual: dados?.streak_dias ?? 0,
      escudos: dados?.escudos_streak,
      recarregadoEm: dados?.escudo_recarregado_em,
    });
    const streak = resStreak.streak;

    await supabase
      .from('users')
      .update({
        xp_total: xpDepois,
        nivel_atual: nivel.nivel,
        streak_dias: streak,
        maior_streak: Math.max(dados?.maior_streak ?? 0, streak),
        escudos_streak: resStreak.escudos,
        escudo_recarregado_em: resStreak.recarregado_em,
        escudos_usados_total:
          (dados?.escudos_usados_total ?? 0) + (resStreak.usou_escudo ? 1 : 0),
        ultimo_dia_estudado: hoje,
      })
      .eq('id', user.id);

    return NextResponse.json({
      success: true,
      data: {
        xp_ganho: XP_POR_LEITURA,
        xp_total: xpDepois,
        nivel,
        subiu_nivel: nivel.nivel > nivelAntes.nivel,
        streak_dias: streak,
      },
    });
  } catch (error) {
    console.error('POST /api/teoria/[id]/concluir error:', error);
    return NextResponse.json(
      { success: false, error: 'Erro ao registrar leitura' },
      { status: 500 }
    );
  }
}
