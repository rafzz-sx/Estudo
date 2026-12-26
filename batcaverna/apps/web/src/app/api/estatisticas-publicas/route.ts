import { NextResponse } from 'next/server';
import { createServerSupabaseClient } from '@/lib/supabase';
import { anosDisponiveis } from '@/lib/contagens';

const CACHE_TTL_MS = 5 * 60 * 1000;
let cacheStats: {
  expiraEm: number;
  data: {
    total_questoes: string | number;
    total_questoes_exato: number;
    total_concursos: number;
    total_materias: number;
    anos_cobertos: number;
  };
} | null = null;

/**
 * GET /api/estatisticas-publicas
 *
 * Números do acervo para a landing page. Cacheado por 5 min em memória + Edge CDN
 * e consultas em paralelo para resposta instantânea.
 */
export async function GET() {
  try {
    const agora = Date.now();
    if (cacheStats && cacheStats.expiraEm > agora) {
      return NextResponse.json(
        { success: true, data: cacheStats.data },
        {
          headers: {
            'Cache-Control': 'public, max-age=300, s-maxage=300, stale-while-revalidate=600',
          },
        }
      );
    }

    const supabase = createServerSupabaseClient();

    const [qRes, cRes, mRes, anosLista] = await Promise.all([
      supabase
        .from('questoes')
        .select('id', { count: 'exact', head: true })
        .eq('ativa', true)
        .or('anulada.is.null,anulada.eq.false'),
      supabase.from('concursos').select('id', { count: 'exact', head: true }),
      supabase.from('materias').select('id', { count: 'exact', head: true }),
      anosDisponiveis(supabase, null),
    ]);

    const totalQuestoes = qRes.count ?? 0;
    const totalConcursos = cRes.count ?? 0;
    const totalMaterias = mRes.count ?? 0;
    const anosDistintos = anosLista.length;

    const payload = {
      total_questoes: totalQuestoes >= 2000 ? '+2 mil' : totalQuestoes,
      total_questoes_exato: totalQuestoes,
      total_concursos: totalConcursos,
      total_materias: totalMaterias,
      anos_cobertos: anosDistintos,
    };

    cacheStats = { expiraEm: agora + CACHE_TTL_MS, data: payload };

    return NextResponse.json(
      { success: true, data: payload },
      {
        headers: {
          'Cache-Control': 'public, max-age=300, s-maxage=300, stale-while-revalidate=600',
        },
      }
    );
  } catch (error) {
    console.error('GET /api/estatisticas-publicas error:', error);
    return NextResponse.json({
      success: true,
      data: {
        total_questoes: 0,
        total_questoes_exato: 0,
        total_concursos: 0,
        total_materias: 0,
        anos_cobertos: 0,
      },
    });
  }
}
