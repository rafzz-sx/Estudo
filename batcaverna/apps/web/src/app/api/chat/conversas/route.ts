import { NextRequest, NextResponse } from 'next/server';
import { createServerSupabaseClient } from '@/lib/supabase';
import { getAuthUserFromRequest } from '@/lib/auth';
import { decriptarTexto } from '@/lib/cripto';

/**
 * Aceita cookie (navegador) e header Bearer (app/mobile).
 *
 * Devolvia só o `id` (`Promise<string | null>`), mas TODO este arquivo usa o
 * retorno como objeto: `user.id`, `user.role`. Em TypeScript isso é erro de
 * compilação — o build do Vercel não passaria. Em execução, `user.id` seria
 * `undefined` e a rota quebraria por inteiro.
 */
async function getUserFromRequest(
  req: NextRequest
): Promise<{ id: string; role: string } | null> {
  return getAuthUserFromRequest(req);
}

// GET /api/chat/conversas — Lista todas as conversas ativas do usuário (diretas + grupos)
export async function GET(req: NextRequest) {
  try {
    const user = await getUserFromRequest(req);
    if (!user) return NextResponse.json({ success: false, error: 'Não autorizado' }, { status: 401 });

    const supabase = createServerSupabaseClient();

    // ─── Conversas diretas (1-a-1) ────────────────────────────
    const { data: diretas, error } = await supabase
      .from('conversas')
      .select(`
        id, amizade_id, user_id_a, user_id_b, criada_em, ultima_mensagem_em, tipo, nome_grupo,
        userA:users!user_id_a (id, nome, apelido, avatar_url, nivel_atual, ultimo_login_em,
          user_concurso_favoritos (concursos (sigla))),
        userB:users!user_id_b (id, nome, apelido, avatar_url, nivel_atual, ultimo_login_em,
          user_concurso_favoritos (concursos (sigla)))
      `)
      .or(`user_id_a.eq.${user.id},user_id_b.eq.${user.id}`)
      .order('ultima_mensagem_em', { ascending: false });

    if (error) throw error;

    // ─── Conversas de grupo (via conversa_participantes) ──────
    const { data: gruposPart } = await supabase
      .from('conversa_participantes')
      .select('conversa_id')
      .eq('user_id', user.id);

    const grupoIds = (gruposPart || []).map((g: any) => g.conversa_id);
    
    // Buscar grupos que não vieram na query direta
    const diretaIds = new Set((diretas || []).map((c: any) => c.id));
    const grupoIdsFaltantes = grupoIds.filter((id: string) => !diretaIds.has(id));

    let grupos: any[] = [];
    if (grupoIdsFaltantes.length > 0) {
      const { data: gruposData } = await supabase
        .from('conversas')
        .select(`
          id, criada_em, ultima_mensagem_em, tipo, nome_grupo, criador_id
        `)
        .in('id', grupoIdsFaltantes)
        .order('ultima_mensagem_em', { ascending: false });
      grupos = gruposData || [];
    }

    const todasIds = [...Array.from(diretaIds), ...grupoIdsFaltantes];
    const msgsPorConversa: Record<string, any[]> = {};

    if (todasIds.length > 0) {
      // Busca apenas as mensagens recentes das conversas com limite adequado,
      // evitando transferir o histórico inteiro de mensagens do banco
      const { data: mensagensRecentes } = await supabase
        .from('mensagem_chat')
        .select('id, conversa_id, conteudo_texto, midia_url, tipo, enviado_em, lida, autor_id')
        .in('conversa_id', todasIds)
        .order('enviado_em', { ascending: false })
        .limit(Math.min(todasIds.length * 20, 200));

      for (const m of mensagensRecentes || []) {
        if (!msgsPorConversa[m.conversa_id]) {
          msgsPorConversa[m.conversa_id] = [];
        }
        msgsPorConversa[m.conversa_id].push(m);
      }
    }

    // Formatar conversas diretas
    const formatadas = await Promise.all(
      (diretas || [])
        .filter((c: any) => c.tipo !== 'grupo')
        .map(async (c: any) => {
          const outro = c.user_id_a === user.id ? c.userB : c.userA;
          const msgs = msgsPorConversa[c.id] || [];
          const ultimaMsg = msgs[0];
          const naoLidas = msgs.filter((m: any) => !m.lida && m.autor_id !== user.id).length;

          let textoUltima = 'Conversa iniciada';
          if (ultimaMsg) {
            if (ultimaMsg.tipo === 'audio') textoUltima = '🎤 Mensagem de voz';
            else if (ultimaMsg.tipo === 'imagem') textoUltima = '📷 Foto';
            else if (ultimaMsg.conteudo_texto) {
              textoUltima = await decriptarTexto(ultimaMsg.conteudo_texto);
            }
          }

          return {
            id: c.id,
            tipo: 'direta',
            amizade_id: c.amizade_id,
            user_1_id: c.user_id_a,
            user_2_id: c.user_id_b,
            atualizado_em: c.ultima_mensagem_em || c.criada_em,
            outro_usuario: {
              id: outro?.id,
              nome: outro?.nome,
              apelido: outro?.apelido,
              avatar_url: outro?.avatar_url,
              nivel_atual: outro?.nivel_atual || 1,
              ultimo_login_em: outro?.ultimo_login_em ?? null,
              concurso:
                outro?.user_concurso_favoritos?.[0]?.concursos?.sigla ?? null,
            },
            ultima_mensagem: textoUltima,
            nao_lidas: naoLidas,
          };
        })
    );

    // Formatar conversas diretas que são grupo (vieram na query principal)
    const gruposDaQueryDireta = await Promise.all(
      (diretas || [])
        .filter((c: any) => c.tipo === 'grupo')
        .map((c: any) => formatarGrupo(c, user.id, msgsPorConversa[c.id] || []))
    );

    // Formatar grupos da query separada
    const gruposFormatados = await Promise.all(
      grupos.map((c: any) => formatarGrupo(c, user.id, msgsPorConversa[c.id] || []))
    );

    const todasConversas = [...formatadas, ...gruposDaQueryDireta, ...gruposFormatados]
      .sort((a, b) => new Date(b.atualizado_em).getTime() - new Date(a.atualizado_em).getTime());

    return NextResponse.json({
      success: true,
      data: todasConversas,
    });
  } catch (error) {
    console.error('GET /api/chat/conversas error:', error);
    return NextResponse.json({ success: false, error: 'Erro ao buscar conversas' }, { status: 500 });
  }
}

async function formatarGrupo(c: any, userId: string, msgsDaConversa?: any[]) {
  const msgs = msgsDaConversa || (c.mensagens || []).sort(
    (a: any, b: any) => new Date(b.enviado_em).getTime() - new Date(a.enviado_em).getTime()
  );
  const ultimaMsg = msgs[0];
  const naoLidas = msgs.filter((m: any) => !m.lida && m.autor_id !== userId).length;

  let textoUltima = '📢 Grupo criado';
  if (ultimaMsg) {
    if (ultimaMsg.tipo === 'audio') textoUltima = '🎤 Mensagem de voz';
    else if (ultimaMsg.tipo === 'imagem') textoUltima = '📷 Foto';
    else if (ultimaMsg.conteudo_texto) {
      textoUltima = await decriptarTexto(ultimaMsg.conteudo_texto);
    }
  }

  return {
    id: c.id,
    tipo: 'grupo',
    nome_grupo: c.nome_grupo || 'Grupo sem nome',
    atualizado_em: c.ultima_mensagem_em || c.criada_em,
    outro_usuario: null,
    ultima_mensagem: textoUltima,
    nao_lidas: naoLidas,
  };
}


// POST /api/chat/conversas — Inicia ou recupera uma conversa entre dois amigos
export async function POST(req: NextRequest) {
  try {
    const user = await getUserFromRequest(req);
    if (!user) return NextResponse.json({ success: false, error: 'Não autorizado' }, { status: 401 });

    const body = await req.json().catch(() => ({}));
    const target_user_id =
      typeof body?.target_user_id === 'string' &&
      /^[0-9a-f]{8}-[0-9a-f]{4}-[1-5][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i.test(body.target_user_id)
        ? body.target_user_id
        : null;

    if (!target_user_id || target_user_id === user.id) {
      return NextResponse.json({ success: false, error: 'Usuário de destino inválido' }, { status: 400 });
    }

    const supabase = createServerSupabaseClient();

    // 1. Verificar se são amigos aceitos
    const { data: amizade } = await supabase
      .from('amizades')
      .select('id, status')
      .or(
        `and(user_id_solicitante.eq.${user.id},user_id_destinatario.eq.${target_user_id}),` +
        `and(user_id_solicitante.eq.${target_user_id},user_id_destinatario.eq.${user.id})`
      )
      .eq('status', 'aceita')
      .maybeSingle();

    if (!amizade) {
      return NextResponse.json(
        { success: false, error: 'O chat só é desbloqueado entre amigos confirmados.' },
        { status: 403 }
      );
    }

    // 2. Ordenar IDs e buscar apenas conversa direta (nunca colidir com grupos)
    const [u1, u2] = [user.id, target_user_id].sort();

    const { data: existing } = await supabase
      .from('conversas')
      .select('*')
      .eq('user_id_a', u1)
      .eq('user_id_b', u2)
      .neq('tipo', 'grupo')
      .maybeSingle();

    if (existing) {
      // Se a conversa antiga perdeu o vínculo após desfazer e refazer amizade, restaura amizade_id
      if (!existing.amizade_id) {
        await supabase.from('conversas').update({ amizade_id: amizade.id }).eq('id', existing.id);
      }
      return NextResponse.json({ success: true, data: existing });
    }

    const { data: novaConversa, error: cErr } = await supabase
      .from('conversas')
      .insert({
        amizade_id: amizade.id,
        user_id_a: u1,
        user_id_b: u2,
        tipo: 'direta',
      })
      .select('*')
      .single();

    if (cErr) throw cErr;

    return NextResponse.json({ success: true, data: novaConversa }, { status: 201 });
  } catch (error) {
    console.error('POST /api/chat/conversas error:', error);
    return NextResponse.json({ success: false, error: 'Erro ao criar conversa' }, { status: 500 });
  }
}
