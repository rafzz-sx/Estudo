import { NextRequest, NextResponse } from 'next/server';
import { createServerSupabaseClient } from '@/lib/supabase';
import { aplicarLimiteAsync } from '@/lib/seguranca';
import {
  generateAccessToken,
  generateRefreshToken,
  hashToken,
  getRefreshTokenExpiry,
} from '@/lib/auth';

// ═══════════════════════════════════════════════════════════════
// POST /api/auth/refresh
// Rotação segura de Refresh Token (RFC 6749 / OWASP ASVS)
// ═══════════════════════════════════════════════════════════════
export async function POST(req: NextRequest) {
  try {
    const bloqueio = await aplicarLimiteAsync(req, 'auth-refresh', 30, 300);
    if (bloqueio) return bloqueio;

    const body = await req.json().catch(() => ({}));
    const rawToken =
      body?.refresh_token ||
      req.cookies.get('bat_refresh_token')?.value;

    if (!rawToken || typeof rawToken !== 'string') {
      return NextResponse.json(
        { success: false, error: 'Refresh token é obrigatório' },
        { status: 400 }
      );
    }

    const supabase = createServerSupabaseClient();
    const tokenHash = await hashToken(rawToken);

    // ─── 1. Buscar refresh token + status da conta no banco ──────
    const { data: storedToken, error } = await supabase
      .from('refresh_tokens')
      .select('*, users!inner(id, role, ativo, suspenso_ate)')
      .eq('token_hash', tokenHash)
      .maybeSingle();

    if (error || !storedToken) {
      return NextResponse.json(
        { success: false, error: 'Refresh token inválido' },
        { status: 401 }
      );
    }

    // ─── 1.5 Bloquear renovação de contas banidas ou suspensas ───
    const user = storedToken.users;
    const estaSuspenso =
      user?.suspenso_ate && new Date(user.suspenso_ate) > new Date();
    if (!user || user.ativo === false || estaSuspenso) {
      await supabase
        .from('refresh_tokens')
        .update({ revogado: true })
        .eq('user_id', storedToken.user_id);

      const resp = NextResponse.json(
        { success: false, error: 'Conta desativada ou suspensa.' },
        { status: 403 }
      );
      resp.cookies.delete('bat_access_token');
      resp.cookies.delete('bat_refresh_token');
      return resp;
    }

    // ─── 2. Detecção de Replay / Reuso de Token Vazado ──────────
    if (storedToken.revogado) {
      console.warn(
        `[SEGURANÇA] Tentativa de reuso de refresh token revogado para o usuário ${storedToken.user_id}. Revogando sessões ativas.`
      );
      await supabase
        .from('refresh_tokens')
        .update({ revogado: true })
        .eq('user_id', storedToken.user_id);

      const resp = NextResponse.json(
        { success: false, error: 'Sessão comprometida ou expirada. Faça login novamente.' },
        { status: 401 }
      );
      resp.cookies.delete('bat_access_token');
      resp.cookies.delete('bat_refresh_token');
      return resp;
    }

    // ─── 3. Verificar expiração ──────────────────────────────────
    if (new Date(storedToken.expira_em) < new Date()) {
      await supabase
        .from('refresh_tokens')
        .update({ revogado: true })
        .eq('id', storedToken.id);

      return NextResponse.json(
        { success: false, error: 'Refresh token expirado. Faça login novamente.' },
        { status: 401 }
      );
    }

    // ─── 4. Revogar o token atual atomicamente (Uso Único) ───────
    const { data: revogadoAgora } = await supabase
      .from('refresh_tokens')
      .update({ revogado: true })
      .eq('id', storedToken.id)
      .eq('revogado', false)
      .select('id');

    if (!revogadoAgora || revogadoAgora.length === 0) {
      return NextResponse.json(
        { success: false, error: 'Sessão renovada em outra requisição. Tente novamente.' },
        { status: 401 }
      );
    }

    // ─── 5. Emitir novo Access Token e novo Refresh Token (Rotação) ─
    const newAccessToken = await generateAccessToken(user.id, user.role);
    const newRefreshToken = generateRefreshToken();
    const newHashedRefresh = await hashToken(newRefreshToken);
    const maxAge = parseInt(process.env.JWT_ACCESS_EXPIRATION || '36000');
    const novaExpiracao = new Date(Date.now() + maxAge * 1000).toISOString();

    await Promise.all([
      supabase.from('refresh_tokens').insert({
        user_id: user.id,
        token_hash: newHashedRefresh,
        dispositivo: storedToken.dispositivo || 'web',
        expira_em: getRefreshTokenExpiry().toISOString(),
        revogado: false,
      }),
      supabase
        .from('users')
        .update({ sessao_expira_em: novaExpiracao })
        .eq('id', user.id),
    ]);

    const response = NextResponse.json({
      success: true,
      data: {
        access_token: newAccessToken,
        refresh_token: newRefreshToken,
      },
    });

    // ─── 6. Atualizar Cookies Seguros ─────────────────────────────
    response.cookies.set('bat_access_token', newAccessToken, {
      httpOnly: true,
      secure: process.env.NODE_ENV === 'production',
      sameSite: 'lax',
      path: '/',
      maxAge,
    });

    response.cookies.set('bat_refresh_token', newRefreshToken, {
      httpOnly: true,
      secure: process.env.NODE_ENV === 'production',
      sameSite: 'lax',
      path: '/',
      maxAge: 60 * 60 * 24 * 30, // 30 dias
    });

    return response;

  } catch (error) {
    console.error('Refresh token error:', error);
    return NextResponse.json(
      { success: false, error: 'Erro interno do servidor' },
      { status: 500 }
    );
  }
}
