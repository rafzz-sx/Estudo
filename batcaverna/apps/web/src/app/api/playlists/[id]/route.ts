import { NextRequest, NextResponse } from 'next/server';
import { createServerSupabaseClient } from '@/lib/supabase';
import { getAuthUserFromRequest } from '@/lib/auth';
import { uuidOuNulo, validarUrlImagemSegura } from '@/lib/seguranca';

/** Confere que a playlist existe E pertence a quem está chamando. */
async function minhaPlaylist(
  supabase: ReturnType<typeof createServerSupabaseClient>,
  playlistId: string,
  userId: string
) {
  const { data } = await supabase
    .from('playlists')
    .select('id')
    .eq('id', playlistId)
    .eq('user_id', userId)
    .maybeSingle();
  return !!data;
}

/** POST /api/playlists/[id] — adiciona ou remove uma faixa. */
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

    const id = uuidOuNulo(idBruto);
    if (!id) {
      return NextResponse.json(
        { success: false, error: 'Playlist não encontrada' },
        { status: 404 }
      );
    }

    const supabase = createServerSupabaseClient();
    if (!(await minhaPlaylist(supabase, id, user.id))) {
      return NextResponse.json(
        { success: false, error: 'Playlist não encontrada' },
        { status: 404 }
      );
    }

    const body = await req.json().catch(() => ({}));
    const musicaId = uuidOuNulo(body?.musica_id);
    const acao = body?.acao === 'remover' ? 'remover' : 'adicionar';

    if (!musicaId) {
      return NextResponse.json(
        { success: false, error: 'Informe uma música válida.' },
        { status: 400 }
      );
    }

    if (acao === 'remover') {
      await supabase
        .from('playlist_itens')
        .delete()
        .eq('playlist_id', id)
        .eq('musica_id', musicaId);
      return NextResponse.json({ success: true, data: { removida: true } });
    }

    // Impede IDOR: só permite adicionar músicas do acervo público ou criadas pelo próprio aluno
    const { data: musicaAcessivel } = await supabase
      .from('musicas')
      .select('id')
      .eq('id', musicaId)
      .or(`user_id.is.null,user_id.eq.${user.id}`)
      .maybeSingle();

    if (!musicaAcessivel) {
      return NextResponse.json(
        { success: false, error: 'Música não encontrada ou indisponível.' },
        { status: 404 }
      );
    }

    const { count } = await supabase
      .from('playlist_itens')
      .select('musica_id', { count: 'exact', head: true })
      .eq('playlist_id', id);

    await supabase
      .from('playlist_itens')
      .upsert(
        { playlist_id: id, musica_id: musicaId, ordem: count ?? 0 },
        { onConflict: 'playlist_id,musica_id' }
      );

    return NextResponse.json({ success: true, data: { adicionada: true } });
  } catch (error) {
    console.error('POST /api/playlists/[id] error:', error);
    return NextResponse.json(
      { success: false, error: 'Erro ao atualizar playlist' },
      { status: 500 }
    );
  }
}

/** DELETE /api/playlists/[id] — apaga a playlist. */
export async function DELETE(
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

    const id = uuidOuNulo(idBruto);
    if (!id) {
      return NextResponse.json(
        { success: false, error: 'Playlist não encontrada' },
        { status: 404 }
      );
    }

    const supabase = createServerSupabaseClient();
    if (!(await minhaPlaylist(supabase, id, user.id))) {
      return NextResponse.json(
        { success: false, error: 'Playlist não encontrada' },
        { status: 404 }
      );
    }

    await supabase.from('playlists').delete().eq('id', id);
    return NextResponse.json({ success: true });
  } catch (error) {
    console.error('DELETE /api/playlists/[id] error:', error);
    return NextResponse.json(
      { success: false, error: 'Erro ao apagar playlist' },
      { status: 500 }
    );
  }
}

/** PATCH /api/playlists/[id] — atualiza nome, descrição ou capa da playlist. */
export async function PATCH(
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

    const id = uuidOuNulo(idBruto);
    if (!id) {
      return NextResponse.json(
        { success: false, error: 'Playlist não encontrada' },
        { status: 404 }
      );
    }

    const supabase = createServerSupabaseClient();
    if (!(await minhaPlaylist(supabase, id, user.id))) {
      return NextResponse.json(
        { success: false, error: 'Playlist não encontrada' },
        { status: 404 }
      );
    }

    const body = await req.json().catch(() => ({}));
    const updates: Record<string, any> = {};

    if (body?.nome !== undefined) {
      const nome = String(body.nome).trim();
      if (nome.length < 2 || nome.length > 80) {
        return NextResponse.json(
          { success: false, error: 'O nome da playlist deve ter entre 2 e 80 caracteres.' },
          { status: 400 }
        );
      }
      updates.nome = nome;
    }

    if (body?.descricao !== undefined) {
      updates.descricao = body.descricao ? String(body.descricao).slice(0, 200).trim() : null;
    }

    if (body?.capa_url !== undefined) {
      const capaValidada = validarUrlImagemSegura(body.capa_url);
      if (!capaValidada.ok) {
        return NextResponse.json(
          { success: false, error: capaValidada.erro || 'URL da capa inválida.' },
          { status: 400 }
        );
      }
      updates.capa_url = capaValidada.url;
    }

    if (Object.keys(updates).length === 0) {
      return NextResponse.json(
        { success: false, error: 'Nenhum campo fornecido para atualização.' },
        { status: 400 }
      );
    }

    const { data, error } = await supabase
      .from('playlists')
      .update(updates)
      .eq('id', id)
      .select('id, nome, descricao, capa_url, criada_em')
      .single();

    if (error) throw error;

    return NextResponse.json({ success: true, data });
  } catch (error) {
    console.error('PATCH /api/playlists/[id] error:', error);
    return NextResponse.json(
      { success: false, error: 'Erro ao atualizar dados da playlist' },
      { status: 500 }
    );
  }
}
