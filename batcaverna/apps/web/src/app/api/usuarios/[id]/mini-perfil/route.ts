import { NextRequest, NextResponse } from 'next/server';
import { createServerSupabaseClient } from '@/lib/supabase';
import { lerTudo } from '@/lib/contagens';
import { calcularNivel } from '@batcaverna/utils';
import { getAuthUserFromRequest } from '@/lib/auth';
import { uuidOuNulo } from '@/lib/seguranca';

async function getUserFromRequest(req: NextRequest) {
  // Aceita cookie (navegador) e header Bearer (app/mobile).
  return getAuthUserFromRequest(req);
}

// GET /api/usuarios/[id]/mini-perfil — Dados públicos para modal do ranking
export async function GET(
  req: NextRequest,
  { params }: { params: Promise<{ id: string }> }
) {
  try {
    // A rota era PÚBLICA: chamava getUserFromRequest só para calcular o
    // status de amizade e não bloqueava quando não havia ninguém logado.
    // Com um UUID em mãos, qualquer pessoa na internet obtinha nome real,
    // foto, banner, bio, XP, sequência e tempo de estudo — de menores de
    // idade. O mini-perfil é uma tela de dentro da plataforma; exigir login
    // é o mínimo.
    const viewer = await getUserFromRequest(req);
    if (!viewer) {
      return NextResponse.json({ success: false, error: 'Não autorizado' }, { status: 401 });
    }

    const { id: idBruto } = await params;
    const id = uuidOuNulo(idBruto);
    if (!id) {
      return NextResponse.json({ success: false, error: 'Usuário não encontrado' }, { status: 404 });
    }

    const supabase = createServerSupabaseClient();

    // Busca relação de amizade, privacidade, dados do usuário, badges e top matéria em PARALELO
    const [privRes, amizadeRes, userRes, badgesRes, statsMateriaRes] = await Promise.all([
      viewer.id !== id
        ? supabase
            .from('user_privacy_settings')
            .select('ocultar_do_ranking')
            .eq('user_id', id)
            .maybeSingle()
        : Promise.resolve({ data: null }),
      viewer.id !== id
        ? supabase
            .from('amizades')
            .select('id, status')
            .or(
              `and(user_id_solicitante.eq.${viewer.id},user_id_destinatario.eq.${id}),` +
              `and(user_id_solicitante.eq.${id},user_id_destinatario.eq.${viewer.id})`
            )
            .limit(1)
            .maybeSingle()
        : Promise.resolve({ data: null }),
      supabase
        .from('users')
        .select(`
          id, nome, apelido, email, avatar_url, banner_url, banner_tipo, bio,
          xp_total, nivel_atual, maior_combo_pessoal, streak_dias, criado_em,
          ativo, tempo_estudo_total_segundos,
          user_concurso_favoritos (concursos (id, sigla)),
          user_categoria_escrita (texto)
        `)
        .eq('id', id)
        .maybeSingle(),
      supabase
        .from('user_badges')
        .select('ordem_exibicao, badges (nome, icone, cor_hex, raridade, descricao)')
        .eq('user_id', id)
        .eq('exibir_no_perfil', true)
        .order('ordem_exibicao'),
      supabase
        .from('user_materia_stats')
        .select('questoes_respondidas, acertos, materias (nome, icone_emoji)')
        .eq('user_id', id)
        .order('questoes_respondidas', { ascending: false })
        .limit(1),
    ]);

    const user = userRes.data as any;
    const amizade = amizadeRes.data;

    if (userRes.error || !user || user.ativo === false) {
      return NextResponse.json({ success: false, error: 'Usuário não encontrado' }, { status: 404 });
    }

    // Bloqueia visualização de perfil entre contas bloqueadas ou privadas
    if (viewer.id !== id) {
      if (amizade?.status === 'bloqueada') {
        return NextResponse.json({ success: false, error: 'Perfil indisponível.' }, { status: 403 });
      }
      if (privRes.data?.ocultar_do_ranking && amizade?.status !== 'aceita') {
        return NextResponse.json({ success: false, error: 'Este perfil é privado.' }, { status: 403 });
      }
    }

    const nivelInfo = calcularNivel(user.xp_total || 0);
    const amizade_status: string | null = amizade?.status ?? null;
    const amizade_id: string | null = amizade?.id ?? null;

    const siglasFavoritas: string[] = (user.user_concurso_favoritos || [])
      .map((cf: any) => cf.concursos?.sigla)
      .filter(Boolean);

    const badges = badgesRes.data;
    const fundadorEmail = (process.env.ADMIN_BOOTSTRAP_EMAIL || 'raf4biel.venafro@gmail.com').toLowerCase().trim();
    const ehFundadorConta = !!(user.email && user.email.toLowerCase().trim() === fundadorEmail);

    const badgesExibidas = (badges ?? [])
      .map((b: any) => b.badges)
      .filter((b: any) => {
        if (!b) return false;
        if (b.nome === 'Fundador') return ehFundadorConta;
        return true;
      });

    if (ehFundadorConta && !badgesExibidas.some((b: any) => b.nome === 'Fundador')) {
      const { data: bFundador } = await supabase
        .from('badges')
        .select('nome, icone, cor_hex, raridade, descricao')
        .eq('nome', 'Fundador')
        .maybeSingle();
      if (bFundador) {
        badgesExibidas.unshift(bFundador);
      }
    }

    const statsMateria = statsMateriaRes.data;
    const materiaTop = statsMateria?.[0]
      ? {
          nome: (statsMateria[0] as any).materias?.nome ?? null,
          emoji: (statsMateria[0] as any).materias?.icone_emoji ?? null,
          questoes: statsMateria[0].questoes_respondidas,
        }
      : null;

    // Usa o contador persistido de tempo total (evita full scan em study_sessions a cada modal);
    // só faz fallback se ainda estiver zerado no perfil legado.
    let tempoTotal = user.tempo_estudo_total_segundos ?? 0;
    if (tempoTotal === 0) {
      const sessoes = await lerTudo<{ duracao_segundos: number | null }>(() =>
        supabase
          .from('study_sessions')
          .select('duracao_segundos')
          .eq('user_id', id)
      );
      tempoTotal = (sessoes ?? []).reduce(
        (a, s) => a + (s.duracao_segundos ?? 0),
        0
      );
    }

    // user_categoria_escrita tem user_id como PK: PostgREST retorna objeto único ou array
    const categoriaEscritaRaw = user.user_categoria_escrita;
    const categoriaEscrita = Array.isArray(categoriaEscritaRaw)
      ? categoriaEscritaRaw[0]?.texto ?? null
      : categoriaEscritaRaw?.texto ?? null;

    return NextResponse.json({
      success: true,
      data: {
        id: user.id,
        nome: user.nome,
        apelido: user.apelido,
        avatar_url: user.avatar_url,
        banner_url: user.banner_url,
        banner_tipo: user.banner_tipo,
        bio: user.bio,
        nivel_atual: user.nivel_atual,
        titulo_nivel: nivelInfo.titulo,
        xp_total: user.xp_total || 0,
        streak_dias: user.streak_dias || 0,
        maior_combo_pessoal: user.maior_combo_pessoal || 0,
        concursos_favoritos: siglasFavoritas,
        categoria_escrita: categoriaEscrita,
        badges: badgesExibidas,
        materia_mais_estudada: materiaTop,
        tempo_total_estudo: tempoTotal,
        membro_desde: user.criado_em,
        amizade_status,
        amizade_id,
      },
    });
  } catch (error) {
    console.error('GET /api/usuarios/[id]/mini-perfil error:', error);
    return NextResponse.json({ success: false, error: 'Erro ao buscar mini perfil' }, { status: 500 });
  }
}
