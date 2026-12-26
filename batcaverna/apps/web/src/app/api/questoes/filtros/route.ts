import { NextRequest, NextResponse } from 'next/server';
import { createServerSupabaseClient } from '@/lib/supabase';
import { anosDisponiveis, contarPorId, contarQuestoes, lerTudo } from '@/lib/contagens';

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

// Cache em memória de 5 minutos com deduplicação de promessas em voo.
// Transforma ~35-45 queries ao banco em resposta <2ms no cache quente.
const CACHE_FILTROS_TTL_MS = 5 * 60 * 1000;
const filtrosCache = new Map<string, { expiraEm: number; data: any }>();
const filtrosEmAndamento = new Map<string, Promise<any>>();

/**
 * GET /api/questoes/filtros?concurso=EEAR&materia=Matemática
 */
export async function GET(req: NextRequest) {
  try {
    const { searchParams } = new URL(req.url);
    const sigla = (searchParams.get('concurso') || 'todos').trim();
    const materiaFiltro = (searchParams.get('materia') || 'todas').trim();
    const chave = `${sigla.toLowerCase()}::${materiaFiltro.toLowerCase()}`;

    const agora = Date.now();
    const emCache = filtrosCache.get(chave);
    if (emCache && emCache.expiraEm > agora) {
      return NextResponse.json(
        { success: true, data: emCache.data },
        {
          headers: {
            'Cache-Control': 'public, max-age=300, s-maxage=300, stale-while-revalidate=3600',
          },
        }
      );
    }

    let promessa = filtrosEmAndamento.get(chave);
    if (!promessa) {
      promessa = (async () => {
        const supabase = createServerSupabaseClient();

        const { data: concursos, error: concErr } = await supabase
          .from('concursos')
          .select('id, sigla, nome, forca');

        if (concErr) {
          console.warn('Aviso ao buscar concursos em filtros:', concErr.message);
        }

        const lista = concursos ?? [];
        const concursoId =
          sigla && sigla.toLowerCase() !== 'todos'
            ? lista.find((c) => c.sigla.toLowerCase() === sigla.toLowerCase())?.id ?? null
            : null;

        // Dispara em PARALELO: contagem por concurso, lista de matérias vinculadas, anos e total
        const [totalPorConcurso, materiasVinculadasRes, anos, total] = await Promise.all([
          contarPorId(supabase, 'concurso_id', lista.map((c) => c.id)),
          concursoId
            ? supabase
                .from('concurso_materias')
                .select('materia_id')
                .eq('concurso_id', concursoId)
            : supabase.from('materias').select('id'),
          anosDisponiveis(supabase, concursoId),
          contarQuestoes(supabase, concursoId ? { concurso_id: concursoId } : {}),
        ]);

        const materiaIds: string[] = concursoId
          ? ((materiasVinculadasRes.data ?? []) as any[]).map((v) => v.materia_id)
          : ((materiasVinculadasRes.data ?? []) as any[]).map((m) => m.id);

        // Em PARALELO: contagem por matéria e metadados de matérias
        const [contagemMateria, materiasRes] = await Promise.all([
          contarPorId(
            supabase,
            'materia_id',
            materiaIds,
            concursoId ? { concurso_id: concursoId } : {}
          ),
          materiaIds.length
            ? supabase
                .from('materias')
                .select('id, nome, icone_emoji')
                .in('id', materiaIds)
                .order('nome')
            : Promise.resolve({ data: [] as { id: string; nome: string; icone_emoji: string | null }[] }),
        ]);

        const materias = materiasRes.data ?? [];

        let materiaIdFiltro: string | null = null;
        if (materiaFiltro && materiaFiltro.toLowerCase() !== 'todas') {
          const encontrada = materias.find(
            (m: any) =>
              m.nome.toLowerCase() === materiaFiltro.toLowerCase() || m.id === materiaFiltro
          );
          materiaIdFiltro = encontrada?.id ?? null;
          if (!materiaIdFiltro) {
            const matEscapada = materiaFiltro.replace(/[\\%_]/g, '\\$&');
            const { data: matData } = await supabase
              .from('materias')
              .select('id')
              .ilike('nome', matEscapada)
              .limit(1)
              .maybeSingle();
            materiaIdFiltro = matData?.id ?? null;
          }
        }

        // Usa lerTudo() com filtro de ativa/não-anulada para eliminar truncamento silencioso em 1.000 linhas
        const questoesComAssunto = await lerTudo<{ assunto_id: string | null }>(() => {
          let q = supabase
            .from('questoes')
            .select('assunto_id')
            .eq('ativa', true)
            .or('anulada.is.null,anulada.eq.false')
            .not('assunto_id', 'is', null);

          if (concursoId) q = q.eq('concurso_id', concursoId);
          if (materiaIdFiltro) {
            q = q.eq('materia_id', materiaIdFiltro);
          } else if (materiaIds.length > 0 && concursoId) {
            q = q.in('materia_id', materiaIds);
          }
          return q;
        });

        const contagemAssunto: Record<string, number> = {};
        for (const q of questoesComAssunto) {
          if (q.assunto_id) {
            contagemAssunto[q.assunto_id] = (contagemAssunto[q.assunto_id] || 0) + 1;
          }
        }
        const idsAssuntos = Object.keys(contagemAssunto);

        let assuntos: { id: string; nome: string; materia_id: string; total_questoes: number }[] = [];
        if (idsAssuntos.length > 0) {
          const lotes: string[][] = [];
          for (let i = 0; i < idsAssuntos.length; i += 200) {
            lotes.push(idsAssuntos.slice(i, i + 200));
          }
          const resLotes = await Promise.all(
            lotes.map((lote) =>
              supabase
                .from('assuntos')
                .select('id, nome, materia_id')
                .in('id', lote)
            )
          );
          const todosAssuntos: any[] = [];
          for (const r of resLotes) {
            if (r.data) todosAssuntos.push(...r.data);
          }
          assuntos = todosAssuntos
            .map((a: any) => ({
              id: a.id,
              nome: a.nome,
              materia_id: a.materia_id,
              total_questoes: contagemAssunto[a.id] ?? 0,
            }))
            .sort((a, b) => a.nome.localeCompare(b.nome, 'pt-BR'));
        }

        const payload = {
          concursos: lista.map((c: any) => {
            const s = (c.sigla || '').toUpperCase();
            return {
              id: c.id,
              sigla: c.sigla,
              nome: c.nome,
              forca: c.forca,
              emoji: c.emoji ?? EMOJIS_CONCURSO[s] ?? '🎯',
              cor_tema: c.cor_tema ?? CORES_CONCURSO[s] ?? '#F5C518',
              total_questoes: totalPorConcurso[c.id] ?? 0,
            };
          }),
          materias: materias
            .map((m: any) => ({
              ...m,
              total_questoes: contagemMateria[m.id] ?? 0,
            }))
            .filter((m: any) => m.total_questoes > 0 || !concursoId),
          assuntos,
          anos,
          total,
        };

        if (filtrosCache.size > 120) {
          const ts = Date.now();
          for (const [k, v] of filtrosCache) {
            if (v.expiraEm <= ts) filtrosCache.delete(k);
          }
        }
        filtrosCache.set(chave, { expiraEm: Date.now() + CACHE_FILTROS_TTL_MS, data: payload });
        return payload;
      })().finally(() => {
        filtrosEmAndamento.delete(chave);
      });

      filtrosEmAndamento.set(chave, promessa);
    }

    const data = await promessa;
    return NextResponse.json(
      { success: true, data },
      {
        headers: {
          'Cache-Control': 'public, max-age=300, s-maxage=300, stale-while-revalidate=3600',
        },
      }
    );
  } catch (error) {
    console.error('GET /api/questoes/filtros error:', error);
    return NextResponse.json(
      { success: false, error: 'Erro ao carregar filtros' },
      { status: 500 }
    );
  }
}
