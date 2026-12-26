import { NextRequest, NextResponse } from 'next/server';
import { getAuthUserFromRequest } from '@/lib/auth';
import { createServerSupabaseClient } from '@/lib/supabase';
import { aplicarLimiteAsync } from '@/lib/seguranca';

export const dynamic = 'force-dynamic';

const FORMATOS_AVATAR = new Set(['png', 'jpeg', 'jpg', 'webp', 'gif', 'avif']);
const FORMATOS_QUESTAO = new Set(['png', 'jpeg', 'jpg', 'webp', 'avif']);
const FORMATOS_AUDIO = new Set(['webm', 'mp4', 'ogg', 'opus', 'mp3', 'wav', 'aac', 'm4a', 'weba']);
const FORMATOS_BANNER = new Set([
  'png',
  'jpeg',
  'jpg',
  'webp',
  'gif',
  'avif',
  'mp4',
  'webm',
  'mov',
  'quicktime',
  'm4v',
]);

let bucketMediaVerificado = false;

/**
 * POST /api/upload/signed-url
 *
 * Gera uma URL assinada para upload direto do navegador ao Supabase Storage.
 * Suporta: "banner", "avatar", "audio-chat" e "questao-figura" (somente admin).
 */
export async function POST(req: NextRequest) {
  try {
    const user = await getAuthUserFromRequest(req);
    if (!user) {
      return NextResponse.json({ success: false, error: 'Não autorizado' }, { status: 401 });
    }

    // Rate limiting: no máximo 20 gerações de upload por minuto por usuário/IP
    const bloqueio = await aplicarLimiteAsync(req, 'upload-signed-url', 20, 60, user.id);
    if (bloqueio) return bloqueio;

    const body = await req.json().catch(() => ({}));
    const { tipo, nomeArquivo, contentType } = body;

    const tiposPermitidos = new Set(['banner', 'avatar', 'audio-chat', 'questao-figura']);
    if (typeof tipo !== 'string' || !tiposPermitidos.has(tipo)) {
      return NextResponse.json(
        { success: false, error: 'Tipo de mídia inválido. Use "banner", "avatar" ou "audio-chat".' },
        { status: 400 }
      );
    }

    if (tipo === 'questao-figura' && user.role !== 'admin') {
      return NextResponse.json(
        { success: false, error: 'Apenas administradores podem enviar figuras de questões.' },
        { status: 403 }
      );
    }

    if (!nomeArquivo || typeof nomeArquivo !== 'string') {
      return NextResponse.json(
        { success: false, error: 'Nome de arquivo inválido.' },
        { status: 400 }
      );
    }

    // Extrair extensão
    const ext = nomeArquivo.split('.').pop()?.toLowerCase() || '';
    const formatosPermitidos =
      tipo === 'avatar'
        ? FORMATOS_AVATAR
        : tipo === 'questao-figura'
        ? FORMATOS_QUESTAO
        : tipo === 'audio-chat'
        ? FORMATOS_AUDIO
        : FORMATOS_BANNER;

    if (!formatosPermitidos.has(ext)) {
      return NextResponse.json(
        {
          success: false,
          error: `Formato de arquivo ".${ext}" não suportado. Use ${Array.from(formatosPermitidos).join(', ')}.`,
        },
        { status: 400 }
      );
    }

    // Identificar tipo de mídia
    const ehAudio = tipo === 'audio-chat';
    const ehVideo =
      tipo === 'banner' &&
      (['mp4', 'webm', 'mov', 'quicktime', 'm4v'].includes(ext) ||
        String(contentType).startsWith('video/'));
    const ehGif = !ehAudio && !ehVideo && (ext === 'gif' || contentType === 'image/gif');
    const midiaTipo: 'video' | 'gif' | 'imagem' | 'audio' = ehAudio
      ? 'audio'
      : ehVideo
      ? 'video'
      : ehGif
      ? 'gif'
      : 'imagem';

    // Gerar caminho limpo e isolado por usuário/tipo
    const randomId =
      typeof crypto !== 'undefined' && crypto.randomUUID
        ? crypto.randomUUID().slice(0, 8)
        : Math.random().toString(36).slice(2, 10);
    const prefixoPasta =
      tipo === 'audio-chat'
        ? 'audios'
        : tipo === 'questao-figura'
        ? 'questoes'
        : `${tipo}s`;
    const path = `${prefixoPasta}/${user.id}/${Date.now()}-${randomId}.${ext}`;

    const supabase = createServerSupabaseClient();

    // Verifica existência do bucket apenas uma vez por instância (economiza 1 round-trip por upload)
    if (!bucketMediaVerificado) {
      const { data: bucketInfo, error: getBucketErr } = await supabase.storage.getBucket('media');
      if (getBucketErr || !bucketInfo) {
        await supabase.storage.createBucket('media', {
          public: true,
          fileSizeLimit: 104857600, // 100MB
          allowedMimeTypes: [
            'image/png',
            'image/jpeg',
            'image/jpg',
            'image/webp',
            'image/gif',
            'image/avif',
            'video/mp4',
            'video/webm',
            'video/quicktime',
            'video/x-m4v',
            'audio/webm',
            'audio/mp4',
            'audio/ogg',
            'audio/opus',
            'audio/mpeg',
            'audio/wav',
            'audio/aac',
            'audio/x-m4a',
          ],
        });
      }
      bucketMediaVerificado = true;
    }

    // Criar a signed upload URL
    const { data: uploadData, error: uploadErr } = await supabase.storage
      .from('media')
      .createSignedUploadUrl(path);

    if (uploadErr || !uploadData) {
      console.error('Erro ao gerar signed upload URL:', uploadErr);
      return NextResponse.json(
        { success: false, error: 'Falha ao preparar upload no storage.' },
        { status: 500 }
      );
    }

    // URL pública definitiva
    const { data: { publicUrl } } = supabase.storage
      .from('media')
      .getPublicUrl(path);

    return NextResponse.json({
      success: true,
      signedUrl: uploadData.signedUrl,
      token: uploadData.token,
      path: uploadData.path,
      publicUrl,
      midiaTipo,
    });
  } catch (err: any) {
    console.error('Erro na rota /api/upload/signed-url:', err);
    return NextResponse.json(
      { success: false, error: 'Erro interno ao processar upload.' },
      { status: 500 }
    );
  }
}
