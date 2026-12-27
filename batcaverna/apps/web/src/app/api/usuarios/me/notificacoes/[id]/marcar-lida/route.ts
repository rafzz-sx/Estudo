import { NextRequest, NextResponse } from 'next/server';
import { createServerSupabaseClient } from '@/lib/supabase';
import { getAuthUserFromRequest } from '@/lib/auth';
import { uuidOuNulo } from '@/lib/seguranca';

async function getUserFromRequest(req: NextRequest) {
  // Aceita cookie (navegador) e header Bearer (app/mobile).
  return getAuthUserFromRequest(req);
}

// PUT /api/usuarios/me/notificacoes/[id]/marcar-lida — Marca notificação individual como lida
export async function PUT(
  req: NextRequest,
  { params }: { params: Promise<{ id: string }> }
) {
  try {
    const user = await getUserFromRequest(req);
    if (!user) return NextResponse.json({ success: false, error: 'Não autorizado' }, { status: 401 });

    const { id: idBruto } = await params;
    const id = uuidOuNulo(idBruto);
    if (!id) return NextResponse.json({ success: false, error: 'Notificação inválida' }, { status: 400 });
    const supabase = createServerSupabaseClient();

    const { error } = await supabase
      .from('notificacoes')
      .update({ lida: true })
      .eq('id', id)
      .eq('user_id', user.id);

    if (error) throw error;

    return NextResponse.json({ success: true, message: 'Notificação marcada como lida' });
  } catch (error) {
    console.error('PUT /api/usuarios/me/notificacoes/[id]/marcar-lida error:', error);
    return NextResponse.json({ success: false, error: 'Erro ao marcar notificação' }, { status: 500 });
  }
}
