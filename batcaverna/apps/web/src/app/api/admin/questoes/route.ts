import { NextRequest, NextResponse } from 'next/server';
import { createServerSupabaseClient } from '@/lib/supabase';
import { getAuthUserFromRequest } from '@/lib/auth';
import {
  inteiroNaFaixa,
  limparTermoBusca,
  sanitizarSvg,
  svgContemAmeaca,
  uuidOuNulo,
  validarMidiaUrl,
} from '@/lib/seguranca';
import { limparCacheDiagnostico } from '@/lib/diagnostico';
import { limparCacheDistribuicao } from '@/lib/distribuicao-prova';

async function exigirAdmin(req: NextRequest) {
  const user = await getAuthUserFromRequest(req);
  if (!user || user.role !== 'admin') return null;
  const supabase = createServerSupabaseClient();
  const { data } = await supabase
    .from('users')
    .select('id, role, ativo, suspenso_ate')
    .eq('id', user.id)
    .maybeSingle();
  if (!data || data.role !== 'admin' || data.ativo === false) return null;
  if (data.suspenso_ate && new Date(data.suspenso_ate) > new Date()) return null;
  return user;
}

/**
 * GET /api/admin/questoes
 *
 * Listagem completa para o administrador:
 *   - page, per_page (padrão 20, máx 50)
 *   - busca (texto no enunciado)
 *   - concurso_id (UUID) ou concurso (sigla)
 *   - materia_id (UUID)
 *   - ano (número)
 *   - status: 'todas' | 'ativas' | 'anuladas' | 'sem_explicacao' | 'com_figura'
 *   - ordem: 'recentes' | 'antigas' | 'mais_respondidas' | 'mais_erros'
 */
export async function GET(req: NextRequest) {
  try {
    const admin = await exigirAdmin(req);
    if (!admin) {
      return NextResponse.json(
        { success: false, error: 'Acesso restrito a administradores.' },
        { status: 403 }
      );
    }

    const { searchParams } = new URL(req.url);
    const supabase = createServerSupabaseClient();

    const page = inteiroNaFaixa(searchParams.get('page'), 1, 10000, 1);
    const perPage = inteiroNaFaixa(searchParams.get('per_page'), 1, 50, 20);
    const offset = (page - 1) * perPage;

    // Concurso
    let concursoId = uuidOuNulo(searchParams.get('concurso_id'));
    const concursoSigla = searchParams.get('concurso');
    if (!concursoId && concursoSigla && concursoSigla.toLowerCase() !== 'todos') {
      const { data } = await supabase
        .from('concursos')
        .select('id')
        .ilike('sigla', concursoSigla)
        .maybeSingle();
      if (data) concursoId = data.id;
    }

    const materiaId = uuidOuNulo(searchParams.get('materia_id'));
    const ano = searchParams.get('ano');
    const status = searchParams.get('status') || 'todas';
    const ordem = searchParams.get('ordem') || 'recentes';
    const busca = limparTermoBusca(searchParams.get('busca'), 80);

    let query = supabase
      .from('questoes')
      .select(
        `
        id, concurso_id, materia_id, assunto_id,
        enunciado, alternativas, resposta_correta,
        explicacao, resolucao_passos, resolucao_status,
        precisa_resolucao, anulada,
        ano, banca, dificuldade, texto_base, numero_original,
        figura_descricao, figura_svg,
        vezes_respondida, vezes_acertada,
        criado_em,
        concursos (id, sigla, nome),
        materias  (id, nome, icone_emoji),
        assuntos  (id, nome)
      `,
        { count: 'exact' }
      );

    if (concursoId) query = query.eq('concurso_id', concursoId);
    if (materiaId) query = query.eq('materia_id', materiaId);
    if (ano && ano !== 'todos') query = query.eq('ano', parseInt(ano));

    if (busca.length >= 2) {
      query = query.ilike('enunciado', `%${busca}%`);
    }

    // Filtros de status
    if (status === 'ativas') {
      query = query.or('anulada.is.null,anulada.eq.false');
    } else if (status === 'anuladas') {
      query = query.eq('anulada', true);
    } else if (status === 'sem_explicacao') {
      query = query.is('explicacao', null);
    } else if (status === 'com_figura') {
      query = query.or('figura_svg.not.is.null,figura_descricao.not.is.null');
    }

    // Ordenação
    if (ordem === 'antigas') {
      query = query
        .order('ano', { ascending: true, nullsFirst: false })
        .order('criado_em', { ascending: true });
    } else if (ordem === 'mais_respondidas') {
      query = query.order('vezes_respondida', { ascending: false, nullsFirst: false });
    } else if (ordem === 'mais_erros') {
      query = query
        .order('vezes_respondida', { ascending: false, nullsFirst: false })
        .order('vezes_acertada', { ascending: true, nullsFirst: false });
    } else {
      query = query
        .order('ano', { ascending: false, nullsFirst: false })
        .order('criado_em', { ascending: false });
    }

    const { data: items, count, error } = await query.range(offset, offset + perPage - 1);

    if (error) {
      console.error('GET /api/admin/questoes DB error:', error);
      return NextResponse.json(
        { success: false, error: 'Erro ao consultar questões.' },
        { status: 500 }
      );
    }

    const total = count ?? 0;
    const totalPages = Math.ceil(total / perPage);

    return NextResponse.json({
      success: true,
      data: {
        items: items ?? [],
        total,
        page,
        per_page: perPage,
        total_pages: totalPages,
      },
    });
  } catch (err: any) {
    console.error('GET /api/admin/questoes error:', err);
    return NextResponse.json(
      { success: false, error: 'Erro interno no servidor.' },
      { status: 500 }
    );
  }
}

/**
 * PATCH /api/admin/questoes
 *
 * Atualiza campos de uma questão:
 *   - id (UUID obrigatório)
 *   - enunciado (string)
 *   - alternativas ({ letra, texto }[])
 *   - resposta_correta (string 'A', 'B', 'C', etc.)
 *   - explicacao (string)
 *   - anulada (boolean)
 *   - banca, ano, dificuldade, texto_base
 */
export async function PATCH(req: NextRequest) {
  try {
    const admin = await exigirAdmin(req);
    if (!admin) {
      return NextResponse.json(
        { success: false, error: 'Acesso restrito a administradores.' },
        { status: 403 }
      );
    }

    const body = await req.json().catch(() => ({}));
    const id = uuidOuNulo(body.id);
    if (!id) {
      return NextResponse.json(
        { success: false, error: 'ID da questão inválido ou não informado.' },
        { status: 400 }
      );
    }

    const supabase = createServerSupabaseClient();
    const dadosAtualizacao: Record<string, any> = {};

    if (typeof body.enunciado === 'string' && body.enunciado.trim().length > 0) {
      dadosAtualizacao.enunciado = body.enunciado.trim();
    }

    if (Array.isArray(body.alternativas) && body.alternativas.length >= 2) {
      dadosAtualizacao.alternativas = body.alternativas;
    }

    if (typeof body.resposta_correta === 'string' && body.resposta_correta.trim().length > 0) {
      dadosAtualizacao.resposta_correta = body.resposta_correta.trim().toUpperCase();
    }

    if (body.explicacao !== undefined) {
      dadosAtualizacao.explicacao =
        typeof body.explicacao === 'string' && body.explicacao.trim().length > 0
          ? body.explicacao.trim()
          : null;
    }

    if (typeof body.anulada === 'boolean') {
      dadosAtualizacao.anulada = body.anulada;
    }

    if (typeof body.ano === 'number') {
      dadosAtualizacao.ano = body.ano;
    }

    if (typeof body.banca === 'string') {
      dadosAtualizacao.banca = body.banca.trim();
    }

    if (typeof body.dificuldade === 'string') {
      const dif = body.dificuldade.trim().toLowerCase();
      if (['facil', 'medio', 'dificil'].includes(dif)) {
        dadosAtualizacao.dificuldade = dif;
      }
    }

    if (body.texto_base !== undefined) {
      dadosAtualizacao.texto_base =
        typeof body.texto_base === 'string' && body.texto_base.trim().length > 0
          ? body.texto_base.trim()
          : null;
    }

    if (body.figura_descricao !== undefined) {
      dadosAtualizacao.figura_descricao =
        typeof body.figura_descricao === 'string' && body.figura_descricao.trim().length > 0
          ? body.figura_descricao.trim()
          : null;
    }

    if (body.figura_url !== undefined) {
      if (body.figura_url === null || body.figura_url === '') {
        dadosAtualizacao.figura_url = null;
      } else {
        const v = validarMidiaUrl(body.figura_url);
        if (!v.ok) {
          return NextResponse.json(
            { success: false, error: v.erro || 'URL de imagem inválida.' },
            { status: 400 }
          );
        }
        dadosAtualizacao.figura_url = String(body.figura_url).trim();
      }
    }

    if (body.figura_svg !== undefined) {
      const svgBruto = typeof body.figura_svg === 'string' ? body.figura_svg.trim() : '';
      if (svgBruto) {
        if (svgContemAmeaca(svgBruto)) {
          return NextResponse.json(
            { success: false, error: 'SVG rejeitado: contém script, evento inline ou recurso externo.' },
            { status: 400 }
          );
        }
        dadosAtualizacao.figura_svg = sanitizarSvg(svgBruto);
      } else {
        dadosAtualizacao.figura_svg = null;
      }
    }

    if (Object.keys(dadosAtualizacao).length === 0) {
      return NextResponse.json(
        { success: false, error: 'Nenhum campo válido para atualização.' },
        { status: 400 }
      );
    }

    const { data, error } = await supabase
      .from('questoes')
      .update(dadosAtualizacao)
      .eq('id', id)
      .select(
        `
        id, concurso_id, materia_id, assunto_id,
        enunciado, alternativas, resposta_correta,
        explicacao, anulada, ano, banca, dificuldade,
        texto_base, numero_original, figura_descricao, figura_svg,
        concursos (id, sigla, nome),
        materias  (id, nome, icone_emoji),
        assuntos  (id, nome)
      `
      )
      .single();

    if (error) {
      console.error('PATCH /api/admin/questoes DB error:', error);
      return NextResponse.json(
        { success: false, error: 'Erro ao atualizar questão.' },
        { status: 500 }
      );
    }

    // Invalida caches dependentes + grava auditoria na tabela oficial `admin_audit_log`
    limparCacheDiagnostico(data?.concurso_id);
    limparCacheDistribuicao(data?.concurso_id);
    try {
      await supabase.from('admin_audit_log').insert({
        admin_id: admin.id,
        acao: 'editar_questao',
        entidade_afetada: 'questoes',
        entidade_id: id,
        detalhes: { campos: Object.keys(dadosAtualizacao) },
      });
    } catch {}

    return NextResponse.json({
      success: true,
      data,
      mensagem: 'Questão atualizada com sucesso.',
    });
  } catch (err: any) {
    console.error('PATCH /api/admin/questoes error:', err);
    return NextResponse.json(
      { success: false, error: 'Erro ao atualizar questão.' },
      { status: 500 }
    );
  }
}

/**
 * POST /api/admin/questoes
 *
 * Cadastra uma nova questão no banco de dados.
 */
export async function POST(req: NextRequest) {
  try {
    const admin = await exigirAdmin(req);
    if (!admin) {
      return NextResponse.json(
        { success: false, error: 'Acesso restrito a administradores.' },
        { status: 403 }
      );
    }

    const body = await req.json().catch(() => ({}));
    const enunciado = String(body.enunciado || '').trim();
    if (enunciado.length < 5) {
      return NextResponse.json(
        { success: false, error: 'O enunciado deve ter pelo menos 5 caracteres.' },
        { status: 400 }
      );
    }

    const alternativas = Array.isArray(body.alternativas) ? body.alternativas : [];
    if (alternativas.length < 2) {
      return NextResponse.json(
        { success: false, error: 'Informe pelo menos duas alternativas (ex: A, B, C, D, E).' },
        { status: 400 }
      );
    }

    const respostaCorreta = String(body.resposta_correta || '').trim().toUpperCase();
    if (!respostaCorreta) {
      return NextResponse.json(
        { success: false, error: 'A alternativa correta (gabarito) é obrigatória.' },
        { status: 400 }
      );
    }

    const concursoId = uuidOuNulo(body.concurso_id);
    const materiaId = uuidOuNulo(body.materia_id);
    const assuntoId = uuidOuNulo(body.assunto_id);

    if (!concursoId || !materiaId || !assuntoId) {
      return NextResponse.json(
        { success: false, error: 'Concurso, matéria e assunto são obrigatórios.' },
        { status: 400 }
      );
    }

    const explicacao =
      typeof body.explicacao === 'string' && body.explicacao.trim().length > 0
        ? body.explicacao.trim()
        : 'Gabarito comentado em elaboração pela equipe pedagógica.';

    const dificuldade = ['facil', 'medio', 'dificil'].includes(body.dificuldade)
      ? body.dificuldade
      : 'medio';

    const ano = typeof body.ano === 'number' && !isNaN(body.ano)
      ? body.ano
      : parseInt(body.ano) || new Date().getFullYear();

    const banca = typeof body.banca === 'string' && body.banca.trim().length > 0
      ? body.banca.trim()
      : 'Oficial';

    const textoBase = typeof body.texto_base === 'string' && body.texto_base.trim().length > 0
      ? body.texto_base.trim()
      : null;

    const figuraDescricao = typeof body.figura_descricao === 'string' && body.figura_descricao.trim().length > 0
      ? body.figura_descricao.trim()
      : null;

    const figuraSvgBruto = typeof body.figura_svg === 'string' && body.figura_svg.trim().length > 0
      ? body.figura_svg.trim()
      : null;

    if (figuraSvgBruto && svgContemAmeaca(figuraSvgBruto)) {
      return NextResponse.json(
        { success: false, error: 'SVG rejeitado: contém script, evento inline ou recurso externo.' },
        { status: 400 }
      );
    }
    const figuraSvg = figuraSvgBruto ? sanitizarSvg(figuraSvgBruto) : null;

    let figuraUrl: string | null = null;
    if (typeof body.figura_url === 'string' && body.figura_url.trim().length > 0) {
      const vUrl = validarMidiaUrl(body.figura_url.trim());
      if (!vUrl.ok) {
        return NextResponse.json(
          { success: false, error: vUrl.erro || 'URL da figura inválida.' },
          { status: 400 }
        );
      }
      figuraUrl = body.figura_url.trim();
    }

    const supabase = createServerSupabaseClient();

    const novaQuestao: Record<string, any> = {
      concurso_id: concursoId,
      materia_id: materiaId,
      assunto_id: assuntoId,
      enunciado,
      alternativas,
      resposta_correta: respostaCorreta,
      explicacao,
      ano,
      banca,
      dificuldade,
      texto_base: textoBase,
      figura_descricao: figuraDescricao,
      figura_svg: figuraSvg,
      ...(figuraUrl ? { figura_url: figuraUrl } : {}),
      anulada: Boolean(body.anulada),
      vezes_respondida: 0,
      vezes_acertada: 0,
    };

    const { data, error } = await supabase
      .from('questoes')
      .insert(novaQuestao)
      .select(
        `
        id, concurso_id, materia_id, assunto_id,
        enunciado, alternativas, resposta_correta,
        explicacao, anulada, ano, banca, dificuldade,
        texto_base, numero_original, figura_descricao, figura_svg,
        vezes_respondida, vezes_acertada, criado_em,
        concursos (id, sigla, nome),
        materias  (id, nome, icone_emoji),
        assuntos  (id, nome)
      `
      )
      .single();

    if (error) {
      console.error('POST /api/admin/questoes DB error:', error);
      return NextResponse.json(
        { success: false, error: 'Erro ao cadastrar questão.' },
        { status: 500 }
      );
    }

    limparCacheDiagnostico(concursoId);
    limparCacheDistribuicao(concursoId);

    // Log de auditoria
    try {
      await supabase.from('admin_audit_log').insert({
        admin_id: admin.id,
        acao: 'criar_questao',
        entidade_afetada: 'questoes',
        entidade_id: data.id,
        detalhes: {
          concurso_id: concursoId,
          materia_id: materiaId,
          assunto_id: assuntoId,
          ano,
          resposta_correta: respostaCorreta,
        },
      });
    } catch {}

    return NextResponse.json({
      success: true,
      data,
      mensagem: 'Questão cadastrada com sucesso!',
    });
  } catch (err: any) {
    console.error('POST /api/admin/questoes error:', err);
    return NextResponse.json(
      { success: false, error: 'Erro ao cadastrar questão.' },
      { status: 500 }
    );
  }
}

/**
 * DELETE /api/admin/questoes
 *
 * Remove uma questão fisicamente do banco, limpando dependências diretas.
 */
export async function DELETE(req: NextRequest) {
  try {
    const admin = await exigirAdmin(req);
    if (!admin) {
      return NextResponse.json(
        { success: false, error: 'Acesso restrito a administradores.' },
        { status: 403 }
      );
    }

    const { searchParams } = new URL(req.url);
    const id = uuidOuNulo(searchParams.get('id'));

    if (!id) {
      return NextResponse.json(
        { success: false, error: 'ID da questão não informado.' },
        { status: 400 }
      );
    }

    const supabase = createServerSupabaseClient();

    // 1. Limpa de questao_importadas para evitar trava de FK
    await supabase.from('questao_importadas').delete().eq('questao_id', id);

    // 2. Exclui de questoes
    const { error } = await supabase.from('questoes').delete().eq('id', id);

    if (error) {
      console.error('DELETE /api/admin/questoes DB error:', error);
      return NextResponse.json(
        { success: false, error: 'Erro ao excluir questão.' },
        { status: 500 }
      );
    }

    // Log de auditoria
    try {
      await supabase.from('admin_audit_log').insert({
        admin_id: admin.id,
        acao: 'excluir_questao',
        entidade_afetada: 'questoes',
        entidade_id: id,
        detalhes: { questao_id: id },
      });
    } catch {}

    return NextResponse.json({
      success: true,
      mensagem: 'Questão excluída com sucesso.',
    });
  } catch (err: any) {
    console.error('DELETE /api/admin/questoes error:', err);
    return NextResponse.json(
      { success: false, error: 'Erro ao excluir questão.' },
      { status: 500 }
    );
  }
}
