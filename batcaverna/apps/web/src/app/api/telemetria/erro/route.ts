import { NextRequest, NextResponse } from 'next/server';
import { createServerSupabaseClient } from '@/lib/supabase';
import { getAuthUserFromRequest } from '@/lib/auth';
import { aplicarLimiteAsync, limparTexto } from '@/lib/seguranca';

/**
 * POST /api/telemetria/erro
 * Telemetria leve e gratuita de erros inesperados do cliente (Error Boundary).
 * Protegida por rate-limit estrito para impedir poluição de logs.
 */
export async function POST(req: NextRequest) {
  try {
    const user = await getAuthUserFromRequest(req);
    if (!user?.id) {
      return NextResponse.json({ success: true });
    }

    const bloqueio = await aplicarLimiteAsync(req, 'telemetria-erro', 10, 300, user.id);
    if (bloqueio) return bloqueio;

    const body = await req.json().catch(() => ({}));

    const mensagem = limparTexto(body?.mensagem, 220) || 'Erro desconhecido';
    const rota = limparTexto(body?.rota, 120) || '';
    const digest = limparTexto(body?.digest, 64);
    const ua = limparTexto(req.headers.get('user-agent'), 180) || '';

    const supabase = createServerSupabaseClient();
    await supabase.from('admin_audit_log').insert({
      admin_id: user.id,
      acao: 'erro_frontend',
      entidade_afetada: 'frontend',
      entidade_id: user.id,
      detalhes: {
        mensagem,
        rota,
        digest,
        ua,
      },
    });

    return NextResponse.json({ success: true });
  } catch {
    // Nunca propaga erro de telemetria
    return NextResponse.json({ success: true });
  }
}
