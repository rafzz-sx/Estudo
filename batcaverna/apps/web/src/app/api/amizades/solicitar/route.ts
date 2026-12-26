import { NextRequest, NextResponse } from 'next/server';
import { createServerSupabaseClient } from '@/lib/supabase';
import { getAuthUserFromRequest } from '@/lib/auth';
import { aplicarLimiteAsync, uuidOuNulo } from '@/lib/seguranca';

async function getUserFromRequest(req: NextRequest) {
  // Aceita cookie (navegador) e header Bearer (app/mobile).
  return getAuthUserFromRequest(req);
}

// POST /api/amizades/solicitar — Enviar solicitação de amizade
export async function POST(req: NextRequest) {
  try {
    const user = await getUserFromRequest(req);
    if (!user) return NextResponse.json({ success: false, error: 'Não autorizado' }, { status: 401 });

    const bloqueio = await aplicarLimiteAsync(req, 'amizade-solicitar', 15, 300, user.id);
    if (bloqueio) return bloqueio;

    const body = await req.json().catch(() => ({}));
    const user_id_destinatario = uuidOuNulo(body?.user_id_destinatario);

    if (!user_id_destinatario || user_id_destinatario === user.id) {
      return NextResponse.json({ success: false, error: 'Destinatário inválido' }, { status: 400 });
    }

    const supabase = createServerSupabaseClient();

    // Verificar se já existe amizade (em qualquer direção)
    const { data: existente } = await supabase
      .from('amizades')
      .select('id, status')
      .or(
        `and(user_id_solicitante.eq.${user.id},user_id_destinatario.eq.${user_id_destinatario}),` +
        `and(user_id_solicitante.eq.${user_id_destinatario},user_id_destinatario.eq.${user.id})`
      )
      .limit(1)
      .maybeSingle();

    if (existente) {
      if (existente.status === 'aceita') {
        return NextResponse.json({ success: false, error: 'Vocês já são amigos' }, { status: 409 });
      }
      if (existente.status === 'pendente') {
        return NextResponse.json({ success: false, error: 'Solicitação já enviada' }, { status: 409 });
      }
      if (existente.status === 'bloqueada') {
        return NextResponse.json({ success: false, error: 'Não é possível enviar solicitação para este usuário' }, { status: 403 });
      }
      // Reativar solicitação previamente recusada/desfeita sem violar UNIQUE
      const { data: reativada, error: updErr } = await supabase
        .from('amizades')
        .update({
          user_id_solicitante: user.id,
          user_id_destinatario,
          status: 'pendente',
          respondido_em: null,
        })
        .eq('id', existente.id)
        .select('*')
        .single();
      if (updErr) throw updErr;

      await supabase.from('notificacoes').insert({
        user_id: user_id_destinatario,
        tipo: 'solicitacao_amizade',
        titulo: 'Nova solicitação de amizade',
        mensagem: 'Alguém quer se conectar com você!',
        dados_extra: { amizade_id: reativada.id, solicitante_id: user.id },
      });

      return NextResponse.json({ success: true, data: reativada }, { status: 201 });
    }

    // Criar solicitação
    const { data: amizade, error } = await supabase
      .from('amizades')
      .insert({
        user_id_solicitante: user.id,
        user_id_destinatario: user_id_destinatario,
        status: 'pendente',
      })
      .select('*')
      .single();

    if (error) throw error;

    // Criar notificação para o destinatário
    await supabase.from('notificacoes').insert({
      user_id: user_id_destinatario,
      tipo: 'solicitacao_amizade',
      titulo: 'Nova solicitação de amizade',
      mensagem: 'Alguém quer se conectar com você!',
      dados_extra: { amizade_id: amizade.id, solicitante_id: user.id },
    });

    return NextResponse.json({ success: true, data: amizade }, { status: 201 });
  } catch (error) {
    console.error('POST /api/amizades/solicitar error:', error);
    return NextResponse.json({ success: false, error: 'Erro ao solicitar amizade' }, { status: 500 });
  }
}
