import { NextRequest, NextResponse } from 'next/server';
import { createServerSupabaseClient } from '@/lib/supabase';
import { getAuthUserFromRequest } from '@/lib/auth';
import { uuidOuNulo } from '@/lib/seguranca';

async function getUserFromRequest(req: NextRequest) {
  // Aceita cookie (navegador) e header Bearer (app/mobile).
  return getAuthUserFromRequest(req);
}

// PUT /api/amizades/[id]/bloquear — Bloquear amizade / usuário
export async function PUT(
  req: NextRequest,
  { params }: { params: Promise<{ id: string }> }
) {
  try {
    const user = await getUserFromRequest(req);
    if (!user) return NextResponse.json({ success: false, error: 'Não autorizado' }, { status: 401 });

    const { id: idBruto } = await params;
    const id = uuidOuNulo(idBruto);
    if (!id) return NextResponse.json({ success: false, error: 'Amizade não encontrada' }, { status: 404 });

    const supabase = createServerSupabaseClient();

    // Verificar que a amizade envolve o usuário logado
    const { data: amizade, error: fetchErr } = await supabase
      .from('amizades')
      .select('*')
      .eq('id', id)
      .or(`user_id_solicitante.eq.${user.id},user_id_destinatario.eq.${user.id}`)
      .maybeSingle();

    if (fetchErr || !amizade) {
      return NextResponse.json({ success: false, error: 'Amizade não encontrada' }, { status: 404 });
    }

    // Se já está bloqueada por OUTRA pessoa, não permite sobrescrever bloqueado_por
    const bloqueadoPorAtual = (amizade as any).bloqueado_por as string | null | undefined;
    if (amizade.status === 'bloqueada' && bloqueadoPorAtual && bloqueadoPorAtual !== user.id) {
      return NextResponse.json({ success: false, error: 'Operação não permitida.' }, { status: 403 });
    }

    const agora = new Date().toISOString();
    const { error: updateErr } = await supabase
      .from('amizades')
      .update({ status: 'bloqueada', respondido_em: agora, bloqueado_por: user.id } as any)
      .eq('id', id);

    // Fallback se a coluna bloqueado_por ainda não foi migrada no banco
    if (updateErr && (updateErr.code === '42703' || updateErr.message?.includes('bloqueado_por'))) {
      const { error: fallbackErr } = await supabase
        .from('amizades')
        .update({ status: 'bloqueada', respondido_em: agora })
        .eq('id', id);
      if (fallbackErr) throw fallbackErr;
    } else if (updateErr) {
      throw updateErr;
    }

    return NextResponse.json({
      success: true,
      message: 'Usuário bloqueado com sucesso.',
    });
  } catch (error) {
    console.error('PUT /api/amizades/[id]/bloquear error:', error);
    return NextResponse.json({ success: false, error: 'Erro ao bloquear usuário' }, { status: 500 });
  }
}

// DELETE /api/amizades/[id]/bloquear — Desbloquear / desfazer amizade (somente quem bloqueou)
export async function DELETE(
  req: NextRequest,
  { params }: { params: Promise<{ id: string }> }
) {
  try {
    const user = await getUserFromRequest(req);
    if (!user) return NextResponse.json({ success: false, error: 'Não autorizado' }, { status: 401 });

    const { id: idBruto } = await params;
    const id = uuidOuNulo(idBruto);
    if (!id) return NextResponse.json({ success: false, error: 'Amizade não encontrada' }, { status: 404 });

    const supabase = createServerSupabaseClient();

    const { data: amizade, error: fetchErr } = await supabase
      .from('amizades')
      .select('*')
      .eq('id', id)
      .or(`user_id_solicitante.eq.${user.id},user_id_destinatario.eq.${user.id}`)
      .maybeSingle();

    if (fetchErr || !amizade) {
      return NextResponse.json({ success: false, error: 'Amizade não encontrada' }, { status: 404 });
    }

    if (amizade.status === 'bloqueada') {
      const bloqueadoPor = (amizade as any).bloqueado_por as string | null | undefined;
      if (!bloqueadoPor || bloqueadoPor !== user.id) {
        return NextResponse.json(
          { success: false, error: 'Apenas quem aplicou o bloqueio pode removê-lo.' },
          { status: 403 }
        );
      }
    }

    const { error } = await supabase
      .from('amizades')
      .delete()
      .eq('id', id);

    if (error) throw error;

    return NextResponse.json({ success: true, message: 'Amizade desfeita.' });
  } catch (error) {
    console.error('DELETE /api/amizades/[id]/bloquear error:', error);
    return NextResponse.json({ success: false, error: 'Erro ao desfazer amizade' }, { status: 500 });
  }
}
