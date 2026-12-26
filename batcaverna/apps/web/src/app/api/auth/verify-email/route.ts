import { NextRequest, NextResponse } from 'next/server';
import { createServerSupabaseClient } from '@/lib/supabase';
import { aplicarLimiteAsync } from '@/lib/seguranca';

// ═══════════════════════════════════════════════════════════════
// POST /api/auth/verify-email
// Recebe { token } e marca o e-mail como verificado
// ═══════════════════════════════════════════════════════════════
export async function POST(req: NextRequest) {
  try {
    const bloqueio = await aplicarLimiteAsync(req, 'verify-email', 10, 600);
    if (bloqueio) return bloqueio;

    const body = await req.json().catch(() => ({}));
    const token = typeof body?.token === 'string' ? body.token.trim() : '';

    // Nunca aceita tokens de reset de senha salvos no fallback (prefixo reset_)
    if (!token || token.startsWith('reset_') || token.length > 128) {
      return NextResponse.json(
        { success: false, error: 'Token inválido' },
        { status: 400 }
      );
    }

    const supabase = createServerSupabaseClient();

    // ─── Buscar token ─────────────────────────────────────────
    const { data: tokenData, error } = await supabase
      .from('email_verification_tokens')
      .select('id, user_id, expira_em, usado')
      .eq('token', token)
      .eq('usado', false)
      .maybeSingle();

    if (error || !tokenData) {
      return NextResponse.json(
        { success: false, error: 'Token inválido ou já utilizado' },
        { status: 400 }
      );
    }

    // ─── Verificar expiração ──────────────────────────────────
    if (new Date(tokenData.expira_em) < new Date()) {
      return NextResponse.json(
        { success: false, error: 'Token expirado. Solicite um novo.' },
        { status: 400 }
      );
    }

    // ─── Consumo atômico do token (evita replay) ──────────────
    const { data: consumido } = await supabase
      .from('email_verification_tokens')
      .update({ usado: true })
      .eq('id', tokenData.id)
      .eq('usado', false)
      .select('id');

    if (!consumido || consumido.length === 0) {
      return NextResponse.json(
        { success: false, error: 'Token já utilizado' },
        { status: 400 }
      );
    }

    // ─── Marcar e-mail como verificado ────────────────────────
    const { error: updateErr } = await supabase
      .from('users')
      .update({ email_verified: true })
      .eq('id', tokenData.user_id);

    if (updateErr) throw updateErr;

    return NextResponse.json({
      success: true,
      message: 'E-mail verificado com sucesso! Bem-vindo à BatCaverna.',
    });

  } catch (error) {
    console.error('Verify email error:', error);
    return NextResponse.json(
      { success: false, error: 'Erro interno do servidor' },
      { status: 500 }
    );
  }
}
