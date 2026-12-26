import { NextRequest, NextResponse } from 'next/server';
import { createServerSupabaseClient } from '@/lib/supabase';
import { getAuthUserFromRequest } from '@/lib/auth';
import { uuidOuNulo } from '@/lib/seguranca';
import { errosEmAberto } from '@/lib/diagnostico';
import { distribuicaoDaProva, repartirVagas } from '@/lib/distribuicao-prova';
import {
  obterFormatoConcurso,
  type FormatoConcursoReal,
} from '@/lib/formatos-concursos';
import {
  selecionarQuestoesBalanceadas,
  selecionarQuestoesPorBlocos,
  type ModoDificuldade,
  type ProporcaoDificuldade,
  type VagasDificuldade,
  type QuestaoMeta,
  type BlocoInfoSimulado,
} from '@/lib/balanceamento-simulado';

/**
 * POST /api/simulados/start
 *
 * Gera um simulado cronometrado oficial ou personalizado com balanceamento
 * real de matérias e dificuldades.
 *
 * O gabarito e as explicações NUNCA saem daqui — o aluno realiza a prova sob
 * condições reais e só acessa o resultado detalhado após a entrega.
 */

const PRESETS: Record<string, { questoes: number; minutos: number }> = {
  sprint: { questoes: 5, minutos: 10 },
  rapido: { questoes: 10, minutos: 20 },
  materia: { questoes: 20, minutos: 40 },
  completo: { questoes: 45, minutos: 150 },
  personalizado: { questoes: 20, minutos: 45 },
  erros: { questoes: 20, minutos: 50 },
  oficial: { questoes: 50, minutos: 240 },
};

export async function POST(req: NextRequest) {
  try {
    const user = await getAuthUserFromRequest(req);
    if (!user) {
      return NextResponse.json(
        { success: false, error: 'Não autorizado' },
        { status: 401 }
      );
    }

    const body = await req.json().catch(() => ({}));
    const tipo: string = PRESETS[body?.tipo] ? body.tipo : 'personalizado';
    const preset = PRESETS[tipo];

    const supabase = createServerSupabaseClient();

    // ─── 1. Resolve o Concurso ────────────────────────────────
    let concursoId: string | null = uuidOuNulo(body?.concurso_id);
    let concursoSigla: string = String(body?.concurso ?? '').trim().toUpperCase();

    if (!concursoId && concursoSigla) {
      const { data } = await supabase
        .from('concursos')
        .select('id, sigla, nome')
        .ilike('sigla', concursoSigla)
        .maybeSingle();

      if (data) {
        concursoId = data.id;
        concursoSigla = data.sigla;
      }
    } else if (concursoId && !concursoSigla) {
      const { data } = await supabase
        .from('concursos')
        .select('sigla')
        .eq('id', concursoId)
        .maybeSingle();

      if (data) concursoSigla = data.sigla;
    }

    if (!concursoId) {
      return NextResponse.json(
        {
          success: false,
          error:
            'Escolha um concurso para o simulado — a prova é montada no formato real da banca.',
        },
        { status: 400 }
      );
    }

    // ─── 2. Formato Real e Quantidade / Tempo ────────────────
    const variacaoId = body?.variacao_id ? String(body.variacao_id) : null;
    const formatoOficial: FormatoConcursoReal = obterFormatoConcurso(
      concursoSigla,
      variacaoId
    );

    const rawIdsEspecificos: string[] | null =
      Array.isArray(body?.questao_ids) && body.questao_ids.length > 0
        ? Array.from(
            new Set(
              (body.questao_ids as unknown[])
                .map((id) => uuidOuNulo(id))
                .filter((id): id is string => Boolean(id))
            )
          ).slice(0, 180)
        : null;

    let idsEspecificos: string[] | null = null;
    if (rawIdsEspecificos && rawIdsEspecificos.length > 0) {
      const { data: qValidas } = await supabase
        .from('questoes')
        .select('id')
        .in('id', rawIdsEspecificos)
        .eq('ativa', true);

      const setValidas = new Set((qValidas ?? []).map((q) => q.id));
      const filtradas = rawIdsEspecificos.filter((id) => setValidas.has(id));
      if (filtradas.length > 0) {
        idsEspecificos = filtradas;
      }
    }

    const tipoEfetivo = idsEspecificos ? 'erros' : tipo;

    const quantidadeDesejada =
      idsEspecificos
        ? idsEspecificos.length
        : tipo === 'oficial'
        ? formatoOficial.questoes
        : Math.min(180, Math.max(5, Number(body?.total_questoes) || preset.questoes));

    const duracaoBruta =
      idsEspecificos
        ? Number(body?.duracao_minutos) || Math.ceil(idsEspecificos.length * 2.5)
        : tipo === 'oficial'
        ? formatoOficial.minutos
        : Number(body?.duracao_minutos) || preset.minutos;
    const duracaoMinutos = Math.min(
      480,
      Math.max(5, Number.isFinite(duracaoBruta) ? Math.round(duracaoBruta) : preset.minutos)
    );

    // ─── 3. Modo de Dificuldade ──────────────────────────────
    const modoDificuldade: ModoDificuldade = [
      'balanceado',
      'facil',
      'medio',
      'dificil',
      'custom',
    ].includes(body?.dificuldade_modo)
      ? body.dificuldade_modo
      : 'balanceado';

    const customProporcao: Partial<ProporcaoDificuldade> | undefined =
      body?.dificuldade_proporcao && typeof body.dificuldade_proporcao === 'object'
        ? {
            facil: Number(body.dificuldade_proporcao.facil) || 0,
            medio: Number(body.dificuldade_proporcao.medio) || 0,
            dificil: Number(body.dificuldade_proporcao.dificil) || 0,
          }
        : undefined;

    // ─── 4. Filtros Adicionais & Inéditas ─────────────────────
    const materiaId = uuidOuNulo(body?.materia_id);
    const anoNum = Number(body?.ano);
    const ano =
      Number.isInteger(anoNum) && anoNum > 1990 && anoNum < 2100 ? anoNum : null;
    const apenasIneditas = Boolean(body?.apenas_ineditas);

    let idsExcluir: Set<string> | undefined;
    if (apenasIneditas) {
      const { data: respondidas } = await supabase
        .from('user_questao_respostas')
        .select('questao_id')
        .eq('user_id', user.id);

      if (respondidas && respondidas.length > 0) {
        idsExcluir = new Set(respondidas.map((r) => r.questao_id));
      }
    }

    // ─── 5. Modo "Erros em Aberto" ───────────────────────────
    let idsErrados: string[] | null = null;
    if (tipo === 'erros') {
      // Busca todos os erros abertos do aluno na plataforma inteira (sem prender a um concurso específico)
      const erros = await errosEmAberto(supabase, user.id, null);
      if (erros.total < 1) {
        return NextResponse.json(
          {
            success: false,
            error:
              'Você não possui questões erradas em aberto no momento. Continue resolvendo questões no banco para alimentar seu caderno!',
          },
          { status: 400 }
        );
      }
      idsErrados = erros.ids;
    }

    // ─── 6. Verificação de Estoque Disponível ─────────────────
    const filtrarContagem = (q: any) => {
      let r = q
        .eq('concurso_id', concursoId)
        .eq('ativa', true)
        .or('anulada.is.null,anulada.eq.false');
      if (materiaId) r = r.eq('materia_id', materiaId);
      if (ano) r = r.eq('ano', ano);
      return r;
    };

    const { count: totalDisponivel } = idsEspecificos
      ? { count: idsEspecificos.length }
      : idsErrados
      ? { count: idsErrados.length }
      : await filtrarContagem(
          supabase.from('questoes').select('id', { count: 'exact', head: true })
        );

    const minMinimo = (idsEspecificos || idsErrados || tipo === 'erros') ? 1 : 5;
    if (!totalDisponivel || totalDisponivel < minMinimo) {
      return NextResponse.json(
        {
          success: false,
          error:
            'Ainda não há questões suficientes cadastradas para montar este simulado.',
        },
        { status: 400 }
      );
    }

    // Se o banco tiver menos questões que o formato ideal (ex: banca nova no sistema),
    // capamos suavemente no total disponível em vez de travar.
    const quantidadeFinal = Math.min(quantidadeDesejada, totalDisponivel);

    // ─── 7. Seleção de Questões com Matéria e Dificuldade ─────
    let ids: string[] = [];
    let questoesMetaMap: Record<string, QuestaoMeta> = {};
    let distribuicaoMateriasUsada: { materia: string; questoes: number }[] | null = null;
    let distribuicaoDificuldadeUsada: VagasDificuldade | null = null;
    let blocosInfoUsados: BlocoInfoSimulado[] | null = null;
    let aplicaTriUsado = false;
    let totalIneditasCount = 0;
    let totalRepetidasCount = 0;

    const diaProvaNumero = formatoOficial.variacaoAtiva?.diaProvaNumero ?? null;

    if (idsEspecificos) {
      // 🎯 Modo recuperação direta de erros: usa exatamente as questões solicitadas
      ids = [...idsEspecificos];
    } else if (tipo === 'erros' && idsErrados) {
      // No modo erros, sorteamos do pool de erros do próprio aluno
      ids = [...idsErrados]
        .sort(() => Math.random() - 0.5)
        .slice(0, Math.min(quantidadeFinal, idsErrados.length));
    } else if (tipo === 'oficial' && !materiaId && !ano) {
      // 🎯 Modo oficial: Seleção estruturada por Blocos Oficiais da banca
      if (formatoOficial.blocos && formatoOficial.blocos.length > 0) {
        const resultadoBlocos = await selecionarQuestoesPorBlocos(supabase, {
          concursoId,
          blocos: formatoOficial.blocos,
          modoDificuldade,
          customProporcao,
          ano,
          idsExcluir,
          diaProvaNumero,
        });

        if (resultadoBlocos.ids.length > 0) {
          ids = resultadoBlocos.ids;
          distribuicaoDificuldadeUsada = resultadoBlocos.distribuicaoDificuldade;
          distribuicaoMateriasUsada = resultadoBlocos.distribuicaoMaterias;
          blocosInfoUsados = resultadoBlocos.blocosInfo;
          aplicaTriUsado = resultadoBlocos.aplicaTRI;
          questoesMetaMap = resultadoBlocos.questoesMeta;
          totalIneditasCount = resultadoBlocos.totalIneditas;
          totalRepetidasCount = resultadoBlocos.totalRepetidas;
        }
      }

      // Fallback para concurso sem blocos explícitos
      if (ids.length === 0) {
        const opcoesDist = formatoOficial.variacaoAtiva
          ? {
              materiasPermitidas: formatoOficial.variacaoAtiva.materiasPermitidas,
              pesosFixos: formatoOficial.variacaoAtiva.pesosFixos,
              diaProvaNumero: formatoOficial.variacaoAtiva.diaProvaNumero,
            }
          : undefined;

        const fatias = await distribuicaoDaProva(supabase, concursoId, opcoesDist);
        const vagasPorMateria = repartirVagas(quantidadeFinal, fatias);

        if (vagasPorMateria.size > 0) {
          const resultadoSelecao = await selecionarQuestoesBalanceadas(supabase, {
            concursoId,
            quantidadeTotal: quantidadeFinal,
            modoDificuldade,
            customProporcao,
            vagasPorMateria,
            ano,
            idsExcluir,
            diaProvaNumero,
          });

          ids = resultadoSelecao.ids;
          const ehEnem = formatoOficial.sigla === 'ENEM';
          aplicaTriUsado = ehEnem;
          distribuicaoDificuldadeUsada = ehEnem ? resultadoSelecao.distribuicaoDificuldade : null;
          totalIneditasCount = resultadoSelecao.totalIneditas;
          totalRepetidasCount = resultadoSelecao.totalRepetidas;

          const nomePorId = new Map(fatias.map((f) => [f.materia_id, f.nome]));
          distribuicaoMateriasUsada = [...vagasPorMateria.entries()]
            .map(([mid, n]) => ({ materia: nomePorId.get(mid) ?? 'Outros', questoes: n }))
            .sort((a, b) => b.questoes - a.questoes);
        }
      }
    }

    // Fallback ou outros modos (rápido, completo, por matéria, personalizado)
    if (ids.length === 0 && !idsErrados) {
      const resultadoSelecao = await selecionarQuestoesBalanceadas(supabase, {
        concursoId,
        quantidadeTotal: quantidadeFinal,
        modoDificuldade,
        customProporcao,
        materiaId,
        ano,
        idsExcluir,
        diaProvaNumero,
      });

      ids = resultadoSelecao.ids;
      distribuicaoDificuldadeUsada = resultadoSelecao.distribuicaoDificuldade;
      totalIneditasCount = resultadoSelecao.totalIneditas;
      totalRepetidasCount = resultadoSelecao.totalRepetidas;
    }

    if (ids.length === 0) {
      return NextResponse.json(
        {
          success: false,
          error: 'Não foi possível selecionar questões com os parâmetros escolhidos.',
        },
        { status: 400 }
      );
    }

    // ─── 8. Cria o Registro do Simulado ──────────────────────
    const { data: simulado, error: sErr } = await supabase
      .from('simulados')
      .insert({
        user_id: user.id,
        concurso_id: concursoId,
        materia_id: materiaId,
        tipo: tipoEfetivo,
        questoes_ids: ids,
        total_questoes: ids.length,
        duracao_minutos: duracaoMinutos,
        iniciado_em: new Date().toISOString(),
      })
      .select('id, total_questoes, duracao_minutos, iniciado_em, tipo')
      .single();

    if (sErr) throw sErr;

    // ─── 9. Busca as Questões SEM Gabarito ────────────────────
    let questoes: any[] | null = null;
    const resComUrl = await supabase
      .from('questoes')
      .select(
        `id, texto_base, enunciado, alternativas, ano, banca, dificuldade,
         figura_descricao, figura_svg, figura_url, numero_original,
         concursos (sigla, emoji), materias (nome, icone_emoji), assuntos (nome)`
      )
      .in('id', ids);

    if (resComUrl.error && resComUrl.error.code === '42703') {
      const resSemUrl = await supabase
        .from('questoes')
        .select(
          `id, texto_base, enunciado, alternativas, ano, banca, dificuldade,
           figura_descricao, figura_svg, numero_original,
           concursos (sigla, emoji), materias (nome, icone_emoji), assuntos (nome)`
        )
        .in('id', ids);
      questoes = resSemUrl.data;
    } else {
      questoes = resComUrl.data;
    }

    // Preserva a ordem estrita dos blocos e disciplinas definida pelo algoritmo
    const porId = new Map((questoes ?? []).map((q) => [q.id, q]));
    const ordenadas = ids
      .map((id) => {
        const q = porId.get(id);
        if (!q) return null;
        const meta = questoesMetaMap[id];
        return {
          ...q,
          area_conhecimento: meta?.area ?? (q.materias as any)?.nome ?? 'Geral',
          numero_no_simulado: meta?.posicaoNoSimulado ?? null,
          bloco_numero: meta?.blocoNumero ?? null,
        };
      })
      .filter(Boolean);

    return NextResponse.json({
      success: true,
      data: {
        simulado_id: simulado.id,
        tipo: simulado.tipo,
        total_questoes: simulado.total_questoes,
        duracao_minutos: simulado.duracao_minutos,
        iniciado_em: simulado.iniciado_em,
        questoes: ordenadas,
        distribuicao: distribuicaoMateriasUsada,
        distribuicao_dificuldade: distribuicaoDificuldadeUsada,
        blocos_info: blocosInfoUsados,
        aplica_tri: tipoEfetivo === 'erros' ? false : aplicaTriUsado,
        formato_info: tipoEfetivo === 'erros' ? {
          sigla: 'ERROS',
          nome: 'Superação de Erros',
          descricao: 'Treino direcionado exclusivamente para as questões que você já errou na plataforma',
          detalhesEdital: 'Simulado focado nas suas vulnerabilidades reais, abrangendo todas as matérias.',
          temRedacaoNaProvaReal: false,
          redacaoDescartada: false,
          adaptadoEstoque: false,
          variacaoAtiva: null,
          blocos: null,
        } : {
          sigla: formatoOficial.sigla,
          nome: formatoOficial.nome,
          descricao: formatoOficial.descricao,
          detalhesEdital: formatoOficial.detalhesEdital,
          temRedacaoNaProvaReal: formatoOficial.temRedacaoNaProvaReal,
          redacaoDescartada: formatoOficial.temRedacaoNaProvaReal,
          adaptadoEstoque: totalDisponivel < quantidadeDesejada,
          variacaoAtiva: formatoOficial.variacaoAtiva,
          blocos: formatoOficial.blocos ?? null,
        },
        ineditas_info: {
          solicitado: apenasIneditas,
          total_ineditas: totalIneditasCount,
          total_repetidas: totalRepetidasCount,
          percentual_ineditas:
            ids.length > 0 ? Math.round((totalIneditasCount / ids.length) * 100) : 100,
        },
      },
    });
  } catch (error) {
    console.error('POST /api/simulados/start error:', error);
    return NextResponse.json(
      { success: false, error: 'Erro ao gerar simulado' },
      { status: 500 }
    );
  }
}
