import { NextRequest, NextResponse } from 'next/server';
import { createServerSupabaseClient } from '@/lib/supabase';
import { getAuthUserFromRequest, hashSenha } from '@/lib/auth';
import { aplicarLimiteAsync, uuidOuNulo } from '@/lib/seguranca';
import crypto from 'crypto';

// ═══════════════════════════════════════════════════════════════
// GET  /api/admin/reset-senha — Lista solicitações pendentes
// POST /api/admin/reset-senha — Admin redefine senha de um aluno
// ═══════════════════════════════════════════════════════════════

async function verificarAdmin(req: NextRequest) {
  const user = await getAuthUserFromRequest(req);
  if (!user) return null;

  const supabase = createServerSupabaseClient();
  const { data } = await supabase
    .from('users')
    .select('id, role')
    .eq('id', user.id)
    .single();

  if (!data || data.role !== 'admin') return null;
  return data;
}

export async function GET(req: NextRequest) {
  try {
    const admin = await verificarAdmin(req);
    if (!admin) {
      return NextResponse.json(
        { success: false, error: 'Acesso negado: administrador obrigatório' },
        { status: 403 }
      );
    }

    const supabase = createServerSupabaseClient();

    const { data: solicitacoes, error } = await supabase
      .from('solicitacoes_reset_senha')
      .select(`
        id,
        motivo,
        status,
        criado_em,
        resolvida_em,
        users!solicitacoes_reset_senha_user_id_fkey (
          id,
          nome,
          apelido,
          email
        )
      `)
      .order('criado_em', { ascending: false })
      .limit(50);

    if (error) {
      console.error('Erro ao buscar solicitações de reset:', error);
      return NextResponse.json(
        { success: false, error: 'Erro ao buscar solicitações' },
        { status: 500 }
      );
    }

    const formatadas = (solicitacoes || []).map((s: any) => ({
      id: s.id,
      motivo: s.motivo,
      status: s.status,
      criado_em: s.criado_em,
      resolvida_em: s.resolvida_em,
      user_nome: s.users?.nome || 'Desconhecido',
      user_apelido: s.users?.apelido || '',
      user_email: s.users?.email || '',
      user_id: s.users?.id || '',
    }));

    return NextResponse.json({ success: true, data: formatadas });
  } catch (error: any) {
    console.error('Erro em GET /api/admin/reset-senha:', error);
    return NextResponse.json(
      { success: false, error: 'Erro interno' },
      { status: 500 }
    );
  }
}

export async function POST(req: NextRequest) {
  try {
    const admin = await verificarAdmin(req);
    if (!admin) {
      return NextResponse.json(
        { success: false, error: 'Acesso negado: administrador obrigatório' },
        { status: 403 }
      );
    }

    const bloqueio = await aplicarLimiteAsync(req, 'admin-reset', 20, 300, admin.id);
    if (bloqueio) return bloqueio;

    const body = await req.json().catch(() => ({}));
    const solicitacao_id = uuidOuNulo(body?.solicitacao_id);
    const user_id = uuidOuNulo(body?.user_id);

    if (!solicitacao_id && !user_id) {
      return NextResponse.json(
        { success: false, error: 'ID válido da solicitação ou do usuário é obrigatório' },
        { status: 400 }
      );
    }

    const supabase = createServerSupabaseClient();

    // Determinar o user_id alvo
    let targetUserId = user_id;
    if (solicitacao_id && !targetUserId) {
      const { data: sol } = await supabase
        .from('solicitacoes_reset_senha')
        .select('user_id')
        .eq('id', solicitacao_id)
        .maybeSingle();

      if (!sol) {
        return NextResponse.json(
          { success: false, error: 'Solicitação não encontrada' },
          { status: 404 }
        );
      }
      targetUserId = sol.user_id;
    }

    if (!targetUserId) {
      return NextResponse.json(
        { success: false, error: 'Usuário alvo não identificado' },
        { status: 400 }
      );
    }

    // Buscar info do usuário alvo e impedir reset de outro administrador por esta rota
    const { data: userInfo } = await supabase
      .from('users')
      .select('id, nome, apelido, email, role')
      .eq('id', targetUserId)
      .maybeSingle();

    if (!userInfo) {
      return NextResponse.json(
        { success: false, error: 'Usuário não encontrado' },
        { status: 404 }
      );
    }

    if (userInfo.role === 'admin' && userInfo.id !== admin.id) {
      return NextResponse.json(
        {
          success: false,
          error: 'Não é permitido redefinir a senha de outro administrador por esta rota.',
        },
        { status: 403 }
      );
    }

    // Gerar senha temporária segura (12 caracteres legíveis)
    const chars = 'ABCDEFGHJKLMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789!@#';
    let senhaTemporaria = '';
    const randomBytes = crypto.randomBytes(12);
    for (let i = 0; i < 12; i++) {
      senhaTemporaria += chars[randomBytes[i] % chars.length];
    }

    // Hash PBKDF2 da nova senha
    const novoHash = await hashSenha(senhaTemporaria);
    const agoraIso = new Date().toISOString();
    const sessaoExpirada = new Date(Date.now() - 1000).toISOString();

    // Atualizar senha, limpar bloqueio de força bruta e invalidar sessão ativa anterior
    const { error: updateErr } = await supabase
      .from('users')
      .update({
        senha_hash: novoHash,
        tentativas_login_falhas: 0,
        bloqueado_ate: null,
        sessao_expira_em: sessaoExpirada,
      })
      .eq('id', targetUserId);

    if (updateErr) {
      console.error('Erro ao atualizar senha:', updateErr);
      return NextResponse.json(
        { success: false, error: 'Erro ao redefinir a senha' },
        { status: 500 }
      );
    }

    // Revogar refresh tokens, resolver solicitação (se houver) e registrar auditoria
    await Promise.allSettled([
      supabase.from('refresh_tokens').delete().eq('user_id', targetUserId),
      ...(solicitacao_id
        ? [
            supabase
              .from('solicitacoes_reset_senha')
              .update({
                status: 'resolvida',
                resolvida_por: admin.id,
                resolvida_em: agoraIso,
              })
              .eq('id', solicitacao_id),
          ]
        : []),
      supabase.from('admin_audit_log').insert({
        admin_id: admin.id,
        acao: 'reset_senha_usuario',
        entidade_afetada: 'users',
        entidade_id: targetUserId,
        detalhes: {
          solicitacao_id: solicitacao_id || null,
          user_apelido: userInfo.apelido || null,
        },
      }),
    ]);

    return NextResponse.json({
      success: true,
      data: {
        senha_temporaria: senhaTemporaria,
        user_nome: userInfo.nome || '',
        user_email: userInfo.email || '',
      },
      message: `✅ Senha redefinida! Envie a senha temporária para o aluno: ${senhaTemporaria}`,
    });
  } catch (error: any) {
    console.error('Erro em POST /api/admin/reset-senha:', error);
    return NextResponse.json(
      { success: false, error: 'Erro interno do servidor' },
      { status: 500 }
    );
  }
}
