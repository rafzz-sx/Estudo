import { NextRequest, NextResponse } from 'next/server';
import { createServerSupabaseClient } from '@/lib/supabase';
import { getAuthUserFromRequest } from '@/lib/auth';
import { uuidOuNulo } from '@/lib/seguranca';

/**
 * GET /api/caderno-erros
 *
 * As questões que a pessoa errou, agrupadas por assunto — a tela onde a
 * aprovação é realmente construída.
 *
 * Uma questão só sai do caderno quando a pessoa acerta ela depois (ou marca
 * manualmente como resolvida). Errar e nunca mais voltar é o padrão que
 * este espaço existe para quebrar.
 *
 * Filtros: concurso, materia, resolvidas=1|0, agrupar=assunto|materia
 */
export async function GET(req: NextRequest) {
  try {
    const user = await getAuthUserFromRequest(req);
    if (!user) {
      return NextResponse.json(
        { success: false, error: 'Não autorizado' },
        { status: 401 }
      );
    }

    const { searchParams } = new URL(req.url);
    const supabase = createServerSupabaseClient();

    // ─── Última resposta de cada questão ─────────────────────
    // Precisamos saber se o ÚLTIMO chute continua errado; uma questão
    // errada em janeiro e acertada em março já foi aprendida.
    const respostas: {
      questao_id: string;
      resposta_dada: string;
      correta: boolean;
      respondido_em: string;
    }[] = [];

    const PAGINA = 1000;
    for (let inicio = 0; inicio < 20000; inicio += PAGINA) {
      const { data } = await supabase
        .from('user_questao_respostas')
        .select('questao_id, resposta_dada, correta, respondido_em')
        .eq('user_id', user.id)
        .order('respondido_em', { ascending: false })
        .range(inicio, inicio + PAGINA - 1);

      if (!data?.length) break;
      respostas.push(...data);
      if (data.length < PAGINA) break;
    }

    const ultima = new Map<string, { correta: boolean; em: string; erros: number; resposta_dada: string | null }>();
    for (const r of respostas) {
      const atual = ultima.get(r.questao_id);
      if (!atual) {
        // A lista veio em ordem decrescente: o primeiro é o mais recente.
        ultima.set(r.questao_id, {
          correta: r.correta,
          em: r.respondido_em,
          erros: r.correta ? 0 : 1,
          resposta_dada: r.resposta_dada || null,
        });
      } else if (!r.correta) {
        atual.erros += 1;
      }
    }

    // ─── Anotações, Chutes Conscientes e Revisão Espaçada ───
    const [{ data: notas }, { data: revisoes }] = await Promise.all([
      supabase
        .from('user_questao_notas')
        .select('questao_id, anotacao, resolvida')
        .eq('user_id', user.id),
      supabase
        .from('revisoes_agendadas')
        .select('questao_id, ativa, etapa, agendada_para, total_revisoes, aprendida_em')
        .eq('user_id', user.id),
    ]);

    const notaPorId = new Map((notas ?? []).map((n) => [n.questao_id, n]));
    const revisaoPorId = new Map((revisoes ?? []).map((r) => [r.questao_id, r]));

    const setErradas = new Set(
      [...ultima.entries()]
        .filter(([, v]) => !v.correta)
        .map(([id]) => id)
    );

    // Inclui também acertos por "Chute Consciente" marcados para revisão ativa
    for (const n of notas ?? []) {
      if (!n.resolvida && n.anotacao?.includes('[CHUTE CONSCIENTE]')) {
        setErradas.add(n.questao_id);
      }
    }

    const idsErradas = Array.from(setErradas);

    if (!idsErradas.length) {
      return NextResponse.json({
        success: true,
        data: { grupos: [], total: 0, resolvidas: 0, taxa_recuperacao: 0 },
      });
    }

    const mostrarResolvidas = searchParams.get('resolvidas') === '1';
    const visiveis = idsErradas.filter((id) => {
      const resolvida = notaPorId.get(id)?.resolvida ?? false;
      return mostrarResolvidas ? resolvida : !resolvida;
    });

    if (!visiveis.length) {
      return NextResponse.json({
        success: true,
        data: {
          grupos: [],
          total: 0,
          resolvidas: idsErradas.length - visiveis.length,
          taxa_recuperacao: 0,
        },
      });
    }

    // ─── Questões ────────────────────────────────────────────
    const questoes: any[] = [];
    let suportaFiguraUrl = true;
    for (let i = 0; i < visiveis.length; i += 200) {
      const fatia = visiveis.slice(i, i + 200);
      if (suportaFiguraUrl) {
        const res = await supabase
          .from('questoes')
          .select(
            `id, texto_base, enunciado, alternativas, resposta_correta, explicacao,
             explicacao_alternativas, resolucao_passos, figura_descricao,
             figura_svg, figura_url, ano, dificuldade, precisa_resolucao,
             concursos (sigla, emoji, cor_tema),
             materias (id, nome, icone_emoji),
             assuntos (id, nome)`
          )
          .in('id', fatia);
        if (res.error && res.error.code === '42703') {
          suportaFiguraUrl = false;
        } else {
          if (res.data) questoes.push(...res.data);
          continue;
        }
      }
      const { data } = await supabase
        .from('questoes')
        .select(
          `id, texto_base, enunciado, alternativas, resposta_correta, explicacao,
           explicacao_alternativas, resolucao_passos, figura_descricao,
           figura_svg, ano, dificuldade, precisa_resolucao,
           concursos (sigla, emoji, cor_tema),
           materias (id, nome, icone_emoji),
           assuntos (id, nome)`
        )
        .in('id', fatia);
      if (data) questoes.push(...data);
    }

    // ─── Filtros ─────────────────────────────────────────────
    const filtroConcurso = searchParams.get('concurso');
    const filtroMateria = searchParams.get('materia');

    const filtradas = questoes.filter((q) => {
      if (
        filtroConcurso &&
        filtroConcurso !== 'todos' &&
        q.concursos?.sigla?.toLowerCase() !== filtroConcurso.toLowerCase()
      ) {
        return false;
      }
      if (
        filtroMateria &&
        filtroMateria !== 'todas' &&
        q.materias?.nome?.toLowerCase() !== filtroMateria.toLowerCase()
      ) {
        return false;
      }
      return true;
    });

    // ─── Agrupamento ─────────────────────────────────────────
    const agruparPor = searchParams.get('agrupar') === 'materia' ? 'materia' : 'assunto';

    const grupos = new Map<
      string,
      { chave: string; materia: string; emoji: string; questoes: any[] }
    >();

    for (const q of filtradas) {
      const chave =
        agruparPor === 'materia'
          ? q.materias?.nome ?? 'Sem matéria'
          : q.assuntos?.nome ?? 'Sem assunto';

      const grupo = grupos.get(chave) ?? {
        chave,
        materia: q.materias?.nome ?? '—',
        emoji: q.materias?.icone_emoji ?? '📚',
        questoes: [] as any[],
      };

      const nota = notaPorId.get(q.id);
      const rev = revisaoPorId.get(q.id);
      const chutouConsciente = Boolean(
        nota?.anotacao?.includes('[CHUTE CONSCIENTE]')
      );

      grupo.questoes.push({
        ...q,
        erros: ultima.get(q.id)?.erros ?? 1,
        errada_em: ultima.get(q.id)?.em ?? null,
        resposta_dada: ultima.get(q.id)?.resposta_dada ?? null,
        anotacao: nota?.anotacao ?? null,
        resolvida: nota?.resolvida ?? false,
        chutou_consciente: chutouConsciente,
        revisao: rev
          ? {
              ativa: rev.ativa,
              etapa: rev.etapa,
              agendada_para: rev.agendada_para,
              total_revisoes: rev.total_revisoes ?? 0,
              aprendida_em: rev.aprendida_em,
            }
          : null,
      });

      grupos.set(chave, grupo);
    }

    const lista = [...grupos.values()].sort(
      (a, b) => b.questoes.length - a.questoes.length
    );

    // ─── Estatísticas e Raio-X Diagnóstico ─────────────────────
    // Calcula distribuição por matéria considerando todas as questões erradas
    const materiaCounts = new Map<
      string,
      { nome: string; emoji: string; total_questoes: number; total_erros: number }
    >();

    const assuntoCounts = new Map<
      string,
      {
        assunto: string;
        materia: string;
        emoji: string;
        total_questoes: number;
        total_erros: number;
        reincidentes: number;
      }
    >();

    let faceis = 0,
      medias = 0,
      dificeis = 0,
      reincidentes = 0;

    for (const q of questoes) {
      const matNome = q.materias?.nome ?? 'Sem matéria';
      const matEmoji = q.materias?.icone_emoji ?? '📚';
      const infoMat = materiaCounts.get(matNome) ?? {
        nome: matNome,
        emoji: matEmoji,
        total_questoes: 0,
        total_erros: 0,
      };
      const numErros = ultima.get(q.id)?.erros ?? 1;
      infoMat.total_questoes += 1;
      infoMat.total_erros += numErros;
      materiaCounts.set(matNome, infoMat);

      // Assuntos
      const assNome = q.assuntos?.nome ?? 'Geral';
      const infoAss = assuntoCounts.get(assNome) ?? {
        assunto: assNome,
        materia: matNome,
        emoji: matEmoji,
        total_questoes: 0,
        total_erros: 0,
        reincidentes: 0,
      };
      infoAss.total_questoes += 1;
      infoAss.total_erros += numErros;
      if (numErros >= 2) infoAss.reincidentes += 1;
      assuntoCounts.set(assNome, infoAss);

      // Dificuldade
      const dif = (q.dificuldade || '').toLowerCase();
      if (dif.includes('facil') || dif.includes('fácil')) faceis++;
      else if (dif.includes('dificil') || dif.includes('difícil')) dificeis++;
      else medias++;

      if (numErros >= 2) reincidentes++;
    }

    const estatisticasMaterias = [...materiaCounts.values()]
      .sort((a, b) => b.total_questoes - a.total_questoes)
      .map((m) => ({
        ...m,
        percentual: questoes.length
          ? Number(((m.total_questoes / questoes.length) * 100).toFixed(1))
          : 0,
      }));

    const topAssuntosCriticos = [...assuntoCounts.values()]
      .sort(
        (a, b) =>
          b.total_erros * 2 +
          b.reincidentes * 3 +
          b.total_questoes -
          (a.total_erros * 2 + a.reincidentes * 3 + a.total_questoes)
      )
      .slice(0, 8);

    // Taxa de recuperação: das que errou algum dia, quantas já acertou depois.
    // Desconsidera acertos de "Chute Consciente" (erros === 0) para nunca gerar valor negativo.
    const totalJaErradas = [...ultima.values()].filter((v) => v.erros > 0).length;
    const aindaErradas = [...ultima.values()].filter((v) => !v.correta).length;
    const recuperadas = Math.max(0, totalJaErradas - aindaErradas);

    return NextResponse.json({
      success: true,
      data: {
        grupos: lista,
        total: filtradas.length,
        resolvidas: idsErradas.length - visiveis.length,
        recuperadas,
        taxa_recuperacao: totalJaErradas
          ? Number(((recuperadas / totalJaErradas) * 100).toFixed(1))
          : 0,
        estatisticas_materias: estatisticasMaterias,
        top_assuntos_criticos: topAssuntosCriticos,
        diagnostico: {
          reincidentes,
          faceis,
          medias,
          dificeis,
          total_acumulado_erros: [...materiaCounts.values()].reduce(
            (acc, m) => acc + m.total_erros,
            0
          ),
        },
      },
    });
  } catch (error) {
    console.error('GET /api/caderno-erros error:', error);
    return NextResponse.json(
      { success: false, error: 'Erro ao carregar o caderno de erros' },
      { status: 500 }
    );
  }
}

/**
 * PATCH /api/caderno-erros
 * Body: { questao_id, anotacao?, resolvida? }
 */
export async function PATCH(req: NextRequest) {
  try {
    const user = await getAuthUserFromRequest(req);
    if (!user) {
      return NextResponse.json(
        { success: false, error: 'Não autorizado' },
        { status: 401 }
      );
    }

    const body = await req.json().catch(() => ({}));
    const questaoId = uuidOuNulo(body?.questao_id);
    if (!questaoId) {
      return NextResponse.json(
        { success: false, error: 'Informe uma questão válida.' },
        { status: 400 }
      );
    }

    const supabase = createServerSupabaseClient();

    const patch: Record<string, unknown> = {
      user_id: user.id,
      questao_id: questaoId,
      atualizado_em: new Date().toISOString(),
    };

    if (body.anotacao !== undefined) {
      patch.anotacao = String(body.anotacao).slice(0, 4000) || null;
    }
    if (body.resolvida !== undefined) {
      patch.resolvida = !!body.resolvida;
      patch.resolvida_em = body.resolvida ? new Date().toISOString() : null;
    }

    await supabase
      .from('user_questao_notas')
      .upsert(patch, { onConflict: 'user_id,questao_id' });

    return NextResponse.json({ success: true });
  } catch (error) {
    console.error('PATCH /api/caderno-erros error:', error);
    return NextResponse.json(
      { success: false, error: 'Erro ao salvar a anotação' },
      { status: 500 }
    );
  }
}
