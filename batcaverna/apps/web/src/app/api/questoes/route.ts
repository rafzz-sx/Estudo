import { NextRequest, NextResponse } from 'next/server';
import { createServerSupabaseClient } from '@/lib/supabase';
import { getAuthUserFromRequest } from '@/lib/auth';
import { inteiroNaFaixa, limparTermoBusca, uuidOuNulo } from '@/lib/seguranca';

const EMOJIS_CONCURSO: Record<string, string> = {
  EEAR: '✈️',
  ESA: '⭐',
  EAM: '⚓',
  CN: '🚢',
  EPCAR: '🛩️',
  ESPCEX: '🎖️',
  EFOMM: '🌊',
  IME: '🔬',
  ENEM: '📚',
};

const CORES_CONCURSO: Record<string, string> = {
  EEAR: '#0284c7',
  ESA: '#16a34a',
  EAM: '#2563eb',
  CN: '#0d9488',
  EPCAR: '#3b82f6',
  ESPCEX: '#b45309',
  EFOMM: '#0891b2',
  IME: '#dc2626',
  ENEM: '#eab308',
};

const AREAS_VALIDAS = new Set(['linguagens', 'humanas', 'natureza', 'matematica']);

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

    const page = inteiroNaFaixa(searchParams.get('page'), 1, 10000, 1);
    const perPage = inteiroNaFaixa(searchParams.get('per_page'), 1, 50, 10);

    // ─── Filtro direto por ID (deep-link do Caderno / Questão do Dia) ───
    const questaoId = uuidOuNulo(searchParams.get('id'));

    // ─── Resolve siglas/nomes em PARALELO (economiza round-trips) ──────
    let concursoId = uuidOuNulo(searchParams.get('concurso_id'));
    const concursoSigla = searchParams.get('concurso')?.trim();
    let materiaId = uuidOuNulo(searchParams.get('materia_id'));
    const materiaNome = searchParams.get('materia')?.trim();

    const [concLookup, matLookup] = await Promise.all([
      !questaoId && !concursoId && concursoSigla && concursoSigla.toLowerCase() !== 'todos'
        ? supabase
            .from('concursos')
            .select('id')
            .ilike('sigla', concursoSigla.replace(/[\\%_]/g, '\\$&'))
            .limit(1)
            .maybeSingle()
        : Promise.resolve({ data: null, skipped: true } as any),
      !questaoId && !materiaId && materiaNome && materiaNome.toLowerCase() !== 'todas'
        ? supabase
            .from('materias')
            .select('id')
            .ilike('nome', materiaNome.replace(/[\\%_]/g, '\\$&'))
            .limit(1)
            .maybeSingle()
        : Promise.resolve({ data: null, skipped: true } as any),
    ]);

    if (!concLookup.skipped) {
      if (!concLookup.data) {
        return NextResponse.json({
          success: true,
          data: { items: [], total: 0, page, per_page: perPage, total_pages: 0 },
        });
      }
      concursoId = concLookup.data.id;
    }

    if (!matLookup.skipped) {
      if (!matLookup.data) {
        return NextResponse.json({
          success: true,
          data: { items: [], total: 0, page, per_page: perPage, total_pages: 0 },
        });
      }
      materiaId = matLookup.data.id;
    }

    // Resolve assunto e respondidas do usuário em paralelo
    let assuntoId = uuidOuNulo(searchParams.get('assunto_id'));
    const assuntoNome = searchParams.get('assunto')?.trim();

    const [assuntoLookup, respondidasLookup] = await Promise.all([
      !questaoId && !assuntoId && assuntoNome && assuntoNome.toLowerCase() !== 'todos'
        ? (() => {
            let qA = supabase
              .from('assuntos')
              .select('id')
              .ilike('nome', assuntoNome.replace(/[\\%_]/g, '\\$&'))
              .limit(1);
            if (materiaId) qA = qA.eq('materia_id', materiaId);
            return qA.maybeSingle();
          })()
        : Promise.resolve({ data: null }),
      !questaoId && user && searchParams.get('nao_respondidas') === '1'
        ? supabase
            .from('user_questao_respostas')
            .select('questao_id')
            .eq('user_id', user.id)
            .order('respondido_em', { ascending: false })
            .limit(200)
        : Promise.resolve({ data: null }),
    ]);

    if (assuntoLookup.data) assuntoId = assuntoLookup.data.id;
    const idsRespondidos = respondidasLookup.data
      ? [...new Set((respondidasLookup.data as any[]).map((r) => r.questao_id))]
      : [];

    const montarConsulta = (incluirFiguraUrl: boolean) => {
      // Seleciona `tem_comentario` em vez de trafegar o texto completo de `explicacao`
      // e inclui `vezes_respondida`/`vezes_acertada` + `figura_url`.
      let query = supabase
        .from('questoes')
        .select(
          `
          id, concurso_id, materia_id, assunto_id,
          texto_base, enunciado, alternativas,
          ano, banca, dificuldade, dia_prova,
          numero_ordem, numero_original,
          figura_descricao, figura_svg, ${incluirFiguraUrl ? 'figura_url,' : ''}
          precisa_resolucao, anulada,
          tem_comentario, vezes_respondida, vezes_acertada, criado_em,
          concursos (id, sigla, nome),
          materias  (id, nome, icone_emoji),
          assuntos  (id, nome)
        `,
          { count: 'exact' }
        )
        .eq('ativa', true);

      if (questaoId) {
        query = query.eq('id', questaoId);
      } else {
        if (searchParams.get('incluir_anuladas') !== '1') {
          query = query.or('anulada.is.null,anulada.eq.false');
        }
        if (concursoId) query = query.eq('concurso_id', concursoId);
        if (materiaId) query = query.eq('materia_id', materiaId);
        if (assuntoId) query = query.eq('assunto_id', assuntoId);

        const area = searchParams.get('area')?.toLowerCase().trim();
        if (area && AREAS_VALIDAS.has(area)) {
          query = query.eq('area_conhecimento', area);
        }

        const anoStr = searchParams.get('ano');
        if (anoStr && anoStr !== 'todos') {
          const anoNum = inteiroNaFaixa(anoStr, 1950, 2100, -1);
          if (anoNum > 0) query = query.eq('ano', anoNum);
        }

        const dificuldade = searchParams.get('dificuldade')?.toLowerCase();
        if (dificuldade && ['facil', 'medio', 'dificil'].includes(dificuldade)) {
          query = query.eq('dificuldade', dificuldade);
        }

        const busca = limparTermoBusca(searchParams.get('busca'), 80);
        if (busca.length >= 3) {
          query = query.ilike('enunciado', `%${busca}%`);
        }

        if (searchParams.get('comentadas') === '1') {
          query = query.eq('tem_comentario', true);
        }

        if (idsRespondidos.length) {
          query = query.not('id', 'in', `(${idsRespondidos.join(',')})`);
        }
      }

      const ordem = searchParams.get('ordem') || 'recentes';
      if (ordem === 'antigas') {
        query = query
          .order('ano', { ascending: true, nullsFirst: false })
          .order('criado_em', { ascending: true });
      } else {
        query = query
          .order('ano', { ascending: false, nullsFirst: false })
          .order('criado_em', { ascending: false });
      }

      const offset = (page - 1) * perPage;
      return query.range(offset, offset + perPage - 1);
    };

    let resQuery: any = await montarConsulta(true);
    if (
      resQuery.error &&
      (resQuery.error.code === '42703' || resQuery.error.message?.includes('figura_url'))
    ) {
      resQuery = await montarConsulta(false);
    }

    if (resQuery.error) throw resQuery.error;
    const data = resQuery.data;
    const count = resQuery.count;

    const formatados = (data ?? []).map((q: any) => {
      const sigla = (q.concursos?.sigla || '').toUpperCase();
      return {
        id: q.id,
        texto_base: q.texto_base ?? null,
        enunciado: q.enunciado,
        alternativas: Array.isArray(q.alternativas) ? q.alternativas : [],
        ano: q.ano ?? null,
        banca: q.banca ?? null,
        dificuldade: q.dificuldade ?? 'medio',
        dia_prova: q.dia_prova ?? null,
        numero_ordem: q.numero_ordem ?? null,
        numero_original: q.numero_original ?? null,
        figura_descricao: q.figura_descricao ?? null,
        figura_svg: q.figura_svg ?? null,
        figura_url: q.figura_url ?? null,
        precisa_resolucao: q.precisa_resolucao ?? false,
        anulada: q.anulada ?? false,
        tem_comentario: Boolean(q.tem_comentario),
        vezes_respondida: q.vezes_respondida ?? 0,
        vezes_acertada: q.vezes_acertada ?? 0,
        concursos: q.concursos
          ? {
              id: q.concursos.id,
              sigla: q.concursos.sigla,
              nome: q.concursos.nome,
              emoji: q.concursos.emoji ?? EMOJIS_CONCURSO[sigla] ?? '🎯',
              cor_tema: q.concursos.cor_tema ?? CORES_CONCURSO[sigla] ?? '#F5C518',
            }
          : null,
        materias: q.materias
          ? {
              id: q.materias.id,
              nome: q.materias.nome,
              icone_emoji: q.materias.icone_emoji ?? '📚',
            }
          : null,
        assuntos: q.assuntos
          ? {
              id: q.assuntos.id,
              nome: q.assuntos.nome,
            }
          : null,
      };
    });

    return NextResponse.json({
      success: true,
      data: {
        items: formatados,
        total: count ?? 0,
        page,
        per_page: perPage,
        total_pages: Math.ceil((count ?? 0) / perPage),
      },
    });
  } catch (error) {
    console.error('GET /api/questoes error:', error);
    return NextResponse.json(
      { success: false, error: 'Erro ao buscar questões' },
      { status: 500 }
    );
  }
}
