import { NextRequest, NextResponse } from 'next/server';
import { createServerSupabaseClient } from '@/lib/supabase';
import { getAuthUserFromRequest } from '@/lib/auth';
import { buscarPrimeiroVideoYouTube } from '@/lib/youtube';
import { aplicarLimiteAsync } from '@/lib/seguranca';

/**
 * Extrai o ID da playlist a partir de URLs do Spotify como:
 * - https://open.spotify.com/playlist/37i9dQZF1DXcBWIGoYBM5M?si=...
 * - spotify:playlist:37i9dQZF1DXcBWIGoYBM5M
 */
function extrairPlaylistId(url: string): string | null {
  if (!url) return null;
  const matchWeb = url.match(/playlist\/([a-zA-Z0-9]+)/);
  if (matchWeb) return matchWeb[1];
  const matchUri = url.match(/spotify:playlist:([a-zA-Z0-9]+)/);
  if (matchUri) return matchUri[1];
  return null;
}

interface FaixaSpotify {
  titulo: string;
  artista: string;
  duracao_segundos: number;
  preview_url?: string | null;
  capa_url?: string | null;
}

/**
 * POST /api/musicas/spotify/importar
 * Importa faixas de uma playlist pública do Spotify, descobre o áudio via YouTube e cria a playlist pessoal do aluno.
 */
export async function POST(req: NextRequest) {
  try {
    const user = await getAuthUserFromRequest(req);
    if (!user) {
      return NextResponse.json({ success: false, error: 'Não autorizado' }, { status: 401 });
    }

    // Rate limit: no máximo 3 importações de playlist Spotify a cada 10 minutos por aluno
    const bloqueio = await aplicarLimiteAsync(req, 'spotify-importar', 3, 600, user.id);
    if (bloqueio) return bloqueio;

    const body = await req.json().catch(() => ({}));
    const rawUrl = String(body?.url ?? '').trim().slice(0, 500);

    const playlistId = extrairPlaylistId(rawUrl);
    if (!playlistId || playlistId.length > 64) {
      return NextResponse.json(
        { success: false, error: 'Link de playlist do Spotify inválido. Exemplo: https://open.spotify.com/playlist/...' },
        { status: 400 }
      );
    }

    // 1. Obter metadados e faixas da playlist pública do Spotify via página embed (com timeout)
    const embedRes = await fetch(`https://open.spotify.com/embed/playlist/${playlistId}`, {
      headers: {
        'User-Agent':
          'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36',
      },
      signal: AbortSignal.timeout(8000),
    });

    if (!embedRes.ok) {
      return NextResponse.json(
        { success: false, error: 'Não foi possível acessar a playlist do Spotify. Verifique se o link é público.' },
        { status: 400 }
      );
    }

    const embedHtml = await embedRes.text();
    let nomePlaylist = 'Minha Playlist do Spotify';
    let capaPlaylist: string | null = null;
    const faixas: FaixaSpotify[] = [];

    // Tentar ler dados do __NEXT_DATA__
    const nextDataMatch = embedHtml.match(
      /<script id="__NEXT_DATA__" type="application\/json">(.+?)<\/script>/
    );

    if (nextDataMatch) {
      try {
        const parsed = JSON.parse(nextDataMatch[1]);
        const entity = parsed?.props?.pageProps?.state?.data?.entity;
        if (entity?.name) nomePlaylist = entity.name;
        if (entity?.images?.[0]?.url) capaPlaylist = entity.images[0].url;

        const trackList = entity?.trackList || [];
        for (const t of trackList) {
          const tit = t?.title?.trim();
          const art = t?.subtitle?.trim() || 'Artista';
          if (tit) {
            faixas.push({
              titulo: tit,
              artista: art,
              duracao_segundos: Math.round((t?.duration || 0) / 1000),
              preview_url: t?.audioPreview?.url || null,
              capa_url: capaPlaylist,
            });
          }
        }
      } catch (err) {
        console.warn('Erro ao parsear __NEXT_DATA__ do Spotify:', err);
      }
    }

    // Fallback: tentar regex caso o formato JSON tenha mudado
    if (faixas.length === 0) {
      const matchTracks = [
        ...embedHtml.matchAll(/"name":"([^"]+)","artists":\[{"name":"([^"]+)"/g),
      ];
      for (const m of matchTracks) {
        faixas.push({
          titulo: m[1],
          artista: m[2],
          duracao_segundos: 180,
          capa_url: null,
        });
        if (faixas.length >= 25) break;
      }
    }

    if (faixas.length === 0) {
      return NextResponse.json(
        { success: false, error: 'Nenhuma música identificada nesta playlist. Certifique-se de que a playlist tem faixas visíveis e é pública.' },
        { status: 400 }
      );
    }

    const supabase = createServerSupabaseClient();

    // 2. Criar a playlist no banco para o usuário
    const nomeFinal = nomePlaylist.length > 70 ? `${nomePlaylist.slice(0, 67)}...` : nomePlaylist;
    const { data: novaPlaylist, error: erroPlaylist } = await supabase
      .from('playlists')
      .insert({
        user_id: user.id,
        nome: nomeFinal,
        descricao: `Importada do Spotify (${faixas.length} faixas)`,
        capa_url: capaPlaylist,
      })
      .select()
      .single();

    if (erroPlaylist || !novaPlaylist) {
      throw erroPlaylist || new Error('Falha ao criar playlist');
    }

    // 3. Cadastrar as faixas em lotes paralelos (evita timeout em playlists maiores)
    const faixasProcessadas = faixas.slice(0, 20);
    const itensAssociar: { playlist_id: string; musica_id: string; ordem: number }[] = [];
    const TAMANHO_LOTE = 5;

    for (let inicio = 0; inicio < faixasProcessadas.length; inicio += TAMANHO_LOTE) {
      const lote = faixasProcessadas.slice(inicio, inicio + TAMANHO_LOTE);
      const resultados = await Promise.allSettled(
        lote.map(async (f, deslocamento) => {
          const ordem = inicio + deslocamento;
          const yt = await buscarPrimeiroVideoYouTube(f.titulo, f.artista);

          let audioUrl = f.preview_url;
          let fonte = 'spotify';
          let fonteId = playlistId;
          let capaUrl = f.capa_url;
          let duracao = f.duracao_segundos || 180;

          if (yt && yt.videoId) {
            audioUrl = `https://www.youtube.com/watch?v=${yt.videoId}`;
            fonte = 'youtube';
            fonteId = yt.videoId;
            capaUrl = yt.capa_url || f.capa_url;
            duracao = yt.duracao_segundos || duracao;
          }

          if (!audioUrl) return null;

          const payload: any = {
            user_id: user.id,
            titulo: f.titulo.slice(0, 200),
            artista: f.artista.slice(0, 200),
            capa_url: capaUrl || null,
            audio_url: audioUrl,
            duracao_segundos: duracao,
            fonte,
            fonte_id: fonteId,
          };

          let musicaSalva: any = null;
          const resInsert = await supabase.from('musicas').insert(payload).select('id').single();
          if (resInsert.error && resInsert.error.code === '42703') {
            delete payload.user_id;
            const retry = await supabase.from('musicas').insert(payload).select('id').single();
            musicaSalva = retry.data;
          } else {
            musicaSalva = resInsert.data;
          }

          return musicaSalva?.id ? { musica_id: musicaSalva.id as string, ordem } : null;
        })
      );

      for (const res of resultados) {
        if (res.status === 'fulfilled' && res.value) {
          itensAssociar.push({
            playlist_id: novaPlaylist.id,
            musica_id: res.value.musica_id,
            ordem: res.value.ordem,
          });
        } else if (res.status === 'rejected') {
          console.warn('Erro ao inserir faixa do Spotify:', res.reason);
        }
      }
    }

    if (itensAssociar.length > 0) {
      itensAssociar.sort((a, b) => a.ordem - b.ordem);
      await supabase.from('playlist_itens').insert(itensAssociar);
    }
    const faixasAdicionadas = itensAssociar.length;

    return NextResponse.json({
      success: true,
      data: {
        playlist_id: novaPlaylist.id,
        nome: novaPlaylist.nome,
        total_faixas: faixasAdicionadas,
      },
      message: `Playlist "${novaPlaylist.nome}" importada com sucesso com ${faixasAdicionadas} faixas!`,
    });
  } catch (error: any) {
    console.error('Erro na rota de importação do Spotify:', error);
    return NextResponse.json(
      { success: false, error: 'Erro interno ao importar playlist do Spotify.' },
      { status: 500 }
    );
  }
}
