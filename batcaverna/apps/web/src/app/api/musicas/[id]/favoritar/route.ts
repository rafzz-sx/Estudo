import { NextRequest, NextResponse } from 'next/server';
import { createServerSupabaseClient } from '@/lib/supabase';
import { getAuthUserFromRequest } from '@/lib/auth';
import { uuidOuNulo } from '@/lib/seguranca';

/** POST /api/musicas/[id]/favoritar — alterna o favorito da faixa. */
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
        { success: false, error: 'Música inválida' },
        { status: 400 }
      );
    }

    const supabase = createServerSupabaseClient();

    // Impede IDOR: só permite favoritar faixas públicas ou do próprio aluno
    const { data: musicaAcessivel } = await supabase
      .from('musicas')
      .select('id')
      .eq('id', id)
      .or(`user_id.is.null,user_id.eq.${user.id}`)
      .maybeSingle();

    if (!musicaAcessivel) {
      return NextResponse.json(
        { success: false, error: 'Música não encontrada' },
        { status: 404 }
      );
    }

    const { data: existente } = await supabase
      .from('user_musicas_favoritas')
      .select('musica_id')
      .eq('user_id', user.id)
      .eq('musica_id', id)
      .maybeSingle();

    if (existente) {
      await supabase
        .from('user_musicas_favoritas')
        .delete()
        .eq('user_id', user.id)
        .eq('musica_id', id);
      return NextResponse.json({ success: true, data: { favorita: false } });
    }

    await supabase
      .from('user_musicas_favoritas')
      .insert({ user_id: user.id, musica_id: id });

    return NextResponse.json({ success: true, data: { favorita: true } });
  } catch (error) {
    console.error('POST /api/musicas/[id]/favoritar error:', error);
    return NextResponse.json(
      { success: false, error: 'Erro ao favoritar' },
      { status: 500 }
    );
  }
}
