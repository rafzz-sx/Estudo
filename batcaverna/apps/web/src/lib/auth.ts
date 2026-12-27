import { SignJWT, jwtVerify } from 'jose';

if (!process.env.JWT_SECRET) {
  if (process.env.NODE_ENV === 'production') {
    throw new Error(
      '[SEGURANÇA CRÍTICA] JWT_SECRET não está definido. Configure a variável no ambiente de produção imediatamente.'
    );
  }
  console.warn(
    '[AVISO DEV] JWT_SECRET não está definido no ambiente local. Usando segredo de desenvolvimento.'
  );
}

const JWT_SECRET = new TextEncoder().encode(
  process.env.JWT_SECRET || 'dev-secret-change-me'
);

// ─── Sessão Persistente de 10 Horas (36.000 segundos) — Seção 4.4 ──────
const ACCESS_EXPIRATION = parseInt(process.env.JWT_ACCESS_EXPIRATION || '36000'); // 10 horas
const REFRESH_EXPIRATION = parseInt(process.env.JWT_REFRESH_EXPIRATION || '36000'); // 10 horas

// ─── Gerar Access Token (10 horas de sessão ativa) ─────────────
export async function generateAccessToken(userId: string, role: string): Promise<string> {
  return new SignJWT({ sub: userId, role })
    .setProtectedHeader({ alg: 'HS256' })
    .setIssuedAt()
    .setExpirationTime(`${ACCESS_EXPIRATION}s`)
    .setIssuer('batcaverna')
    .sign(JWT_SECRET);
}

// ─── Gerar Refresh Token (Edge Compatible) ────────────────────
export function generateRefreshToken(): string {
  const array = new Uint8Array(32);
  crypto.getRandomValues(array);
  return Array.from(array, byte => byte.toString(16).padStart(2, '0')).join('');
}

// ─── Hash do refresh token (Edge Compatible SHA-256) ──────────
export async function hashToken(token: string): Promise<string> {
  const encoder = new TextEncoder();
  const data = encoder.encode(token);
  const hashBuffer = await crypto.subtle.digest('SHA-256', data);
  const hashArray = Array.from(new Uint8Array(hashBuffer));
  return hashArray.map(b => b.toString(16).padStart(2, '0')).join('');
}

// ─── Senha do usuário ────────────────────────────────────────
//
// A senha era guardada como `hashToken(senha)` — SHA-256 de UMA volta, sem
// sal. É adequado para o refresh token (que já é 256 bits de aleatoriedade),
// e é o pior caso possível para senha escolhida por gente:
//
//   • sem sal, senhas iguais viram hashes iguais, e uma tabela arco-íris
//     resolve as comuns instantaneamente;
//   • uma volta de SHA-256 é medida em BILHÕES por segundo numa GPU comum.
//
// Somado à chave `service_role` que esteve num repositório público, quem
// baixasse a tabela `users` quebraria a maior parte das senhas offline. E o
// público da plataforma é majoritariamente menor de idade.
//
// Agora é PBKDF2-HMAC-SHA256 com sal por usuário. A Web Crypto já traz o
// algoritmo: nenhuma dependência nova.
//
// ─── O formato guardado ─────────────────────────────────────────────────────
//
//     pbkdf2$<iteracoes>$<sal em hex>$<derivado em hex>
//
// Auto-descritivo de propósito: cabe na coluna `senha_hash` que já existe
// (VARCHAR), então NÃO PRECISA DE MIGRATION, e guarda o número de iterações
// junto — dá para aumentar o custo no futuro sem invalidar o que já existe.
//
// O hash antigo é reconhecível sem ambiguidade: 64 caracteres hexadecimais,
// sem `$`. A migração é transparente — ver `verificarSenha`.

/** Custo atual. Fica no hash, então pode subir depois sem quebrar nada. */
const PBKDF2_ITERACOES = 210_000;
const PBKDF2_BYTES = 32;

function paraHex(bytes: ArrayBuffer | Uint8Array): string {
  const view = bytes instanceof Uint8Array ? bytes : new Uint8Array(bytes);
  return Array.from(view, (b) => b.toString(16).padStart(2, '0')).join('');
}

function deHex(hex: string): Uint8Array {
  const out = new Uint8Array(hex.length / 2);
  for (let i = 0; i < out.length; i++) {
    out[i] = parseInt(hex.slice(i * 2, i * 2 + 2), 16);
  }
  return out;
}

async function derivar(
  senha: string,
  sal: Uint8Array,
  iteracoes: number
): Promise<string> {
  const chave = await crypto.subtle.importKey(
    'raw',
    new TextEncoder().encode(senha),
    'PBKDF2',
    false,
    ['deriveBits']
  );
  const bits = await crypto.subtle.deriveBits(
    { name: 'PBKDF2', salt: sal as unknown as BufferSource, iterations: iteracoes, hash: 'SHA-256' },
    chave,
    PBKDF2_BYTES * 8
  );
  return paraHex(bits);
}

/**
 * Comparação em tempo constante.
 *
 * `a !== b` sai no primeiro byte diferente, e o tempo até sair conta quantos
 * bateram. Aqui os dois lados têm o mesmo comprimento e o laço percorre tudo.
 */
function iguaisEmTempoConstante(a: string, b: string): boolean {
  if (a.length !== b.length) return false;
  let diferenca = 0;
  for (let i = 0; i < a.length; i++) {
    diferenca |= a.charCodeAt(i) ^ b.charCodeAt(i);
  }
  return diferenca === 0;
}

/** Gera o hash de uma senha nova, no formato atual. */
export async function hashSenha(senha: string): Promise<string> {
  const sal = new Uint8Array(16);
  crypto.getRandomValues(sal);
  const derivado = await derivar(senha, sal, PBKDF2_ITERACOES);
  return `pbkdf2$${PBKDF2_ITERACOES}$${paraHex(sal)}$${derivado}`;
}

/**
 * Confere a senha contra o que está guardado, aceitando os dois formatos.
 *
 * `precisaRehash` volta `true` quando a conta ainda está no formato antigo (ou
 * num custo menor que o atual): quem chamou deve regravar o hash novo depois
 * de um login bem-sucedido. É assim que a base migra sozinha, sem pedir nada
 * ao aluno e sem invalidar ninguém.
 */
export async function verificarSenha(
  senha: string,
  armazenado: string | null | undefined
): Promise<{ ok: boolean; precisaRehash: boolean }> {
  if (!armazenado) return { ok: false, precisaRehash: false };

  if (armazenado.startsWith('pbkdf2$')) {
    const [, iteracoesTexto, salHex, esperado] = armazenado.split('$');
    const iteracoes = Number(iteracoesTexto);

    if (!Number.isFinite(iteracoes) || iteracoes < 1 || !salHex || !esperado) {
      return { ok: false, precisaRehash: false };
    }

    const derivado = await derivar(senha, deHex(salHex), iteracoes);
    const ok = iguaisEmTempoConstante(derivado, esperado);
    return { ok, precisaRehash: ok && iteracoes < PBKDF2_ITERACOES };
  }

  // Formato antigo: SHA-256 de uma volta, sem sal.
  const antigo = await hashToken(senha);
  const ok = iguaisEmTempoConstante(antigo, armazenado);
  return { ok, precisaRehash: ok };
}

// ─── Verificar Access Token ──────────────────────────────────
export async function verifyAccessToken(token: string): Promise<{
  sub: string;
  role: string;
  iat?: number;
} | null> {
  try {
    const { payload } = await jwtVerify(token, JWT_SECRET, {
      issuer: 'batcaverna',
    });
    if (typeof payload.sub !== 'string' || !payload.sub) return null;
    return {
      sub: payload.sub,
      role: typeof payload.role === 'string' ? payload.role : 'user',
      iat: typeof payload.iat === 'number' ? payload.iat : undefined,
    };
  } catch {
    return null;
  }
}

// ─── Gerar token de verificação de e-mail (Edge Compatible) ───
export function generateEmailToken(): string {
  const array = new Uint8Array(24);
  crypto.getRandomValues(array);
  return Array.from(array, byte => byte.toString(16).padStart(2, '0')).join('');
}

// ─── Expiração do refresh token (10 horas) ───────────────────
export function getRefreshTokenExpiry(): Date {
  return new Date(Date.now() + REFRESH_EXPIRATION * 1000);
}

// ─── Expiração do token de verificação de e-mail (24h) ───────
export function getEmailTokenExpiry(): Date {
  return new Date(Date.now() + 24 * 60 * 60 * 1000);
}

/**
 * Validade do código de REDEFINIÇÃO DE SENHA — 30 minutos.
 *
 * Não é a mesma da verificação de e-mail, e a diferença é o ponto. Confirmar
 * e-mail é uma conveniência: o link vale 24 h porque a pessoa pode abrir a
 * caixa de entrada só no dia seguinte, e quem interceptasse o link ganharia
 * pouco. Redefinir senha é uma tomada de conta: quem tiver o código troca a
 * senha e entra.
 *
 * O código tem 6 dígitos — 1 milhão de combinações. Cada hora de validade a
 * mais é uma hora a mais de tentativas para quem estiver adivinhando, e uma
 * hora a mais em que um código esquecido num e-mail aberto ainda abre a
 * conta. 30 minutos é tempo de sobra para quem pediu e está esperando.
 */
export const MINUTOS_DO_CODIGO = 30;

export function getResetTokenExpiry(): Date {
  return new Date(Date.now() + MINUTOS_DO_CODIGO * 60 * 1000);
}

/**
 * Gera tokens de recuperação de senha criptograficamente seguros (Web Crypto).
 * Retorna:
 * - token: string de 64 caracteres hex (32 bytes de alta entropia para links)
 * - code: código numérico de 6 dígitos (para digitação manual)
 */
export function generatePasswordResetTokens(): { token: string; code: string } {
  // Token de 64 caracteres hex
  const array = new Uint8Array(32);
  crypto.getRandomValues(array);
  const token = Array.from(array, b => b.toString(16).padStart(2, '0')).join('');

  // Código numérico de 6 dígitos
  const codeBuf = new Uint32Array(1);
  crypto.getRandomValues(codeBuf);
  const code = (100000 + (codeBuf[0] % 900000)).toString();

  return { token, code };
}

/**
 * Gera um lote de 8 códigos de contingência (Recovery Codes) para o Administrador.
 * Formato legível: BAT-XXXX-XXXX (ex: BAT-4B8F-9C12)
 */
export function gerarCodigosRecuperacaoAdmin(quantidade = 8): string[] {
  const codigos: string[] = [];
  const chars = '23456789ABCDEFGHJKLMNPQRSTUVWXYZ'; // base32 legível (sem 0, 1, O, I para evitar confusão)

  for (let i = 0; i < quantidade; i++) {
    const bytes = new Uint8Array(8);
    crypto.getRandomValues(bytes);
    let parte1 = '';
    let parte2 = '';
    for (let j = 0; j < 4; j++) parte1 += chars[bytes[j] % chars.length];
    for (let j = 4; j < 8; j++) parte2 += chars[bytes[j] % chars.length];
    codigos.push(`BAT-${parte1}-${parte2}`);
  }

  return codigos;
}


/**
 * Extrai e valida o usuário autenticado da requisição.
 * Suporta tanto o header Authorization: Bearer <token> quanto o cookie bat_access_token.
 *
 * Além de validar a assinatura JWT, confirma no banco o estado real da conta:
 * - bloqueia imediatamente contas desativadas (`ativo = false`) ou suspensas (`suspenso_ate > agora`);
 * - respeita revogação forçada de sessão (`sessao_expira_em <= agora`, ex.: banimento, rebaixamento ou reset de senha);
 * - devolve sempre o `role` atualizado do banco (nunca um claim obsoleto do token).
 */
export async function getAuthUserFromRequest(req: any): Promise<{
  id: string;
  role: string;
} | null> {
  let token: string | undefined;

  // 1. Tentar ler do Header Authorization
  const authHeader = req.headers?.get?.('Authorization') || req.headers?.get?.('authorization');
  if (authHeader && authHeader.startsWith('Bearer ')) {
    token = authHeader.slice(7).trim();
  }

  // 2. Tentar ler do Cookie bat_access_token (com fronteira estrita de nome)
  if (!token) {
    if (typeof req.cookies?.get === 'function') {
      token = req.cookies.get('bat_access_token')?.value;
    }
    if (!token && req.headers?.get) {
      const cookieStr = req.headers.get('cookie') || '';
      const match = cookieStr.match(/(?:^|;\s*)bat_access_token=([^;]+)/);
      if (match) {
        try {
          token = decodeURIComponent(match[1].trim());
        } catch {
          token = match[1].trim();
        }
      }
    }
  }

  if (!token) return null;

  const payload = await verifyAccessToken(token);
  if (!payload) return null;

  // 3. Confirmação de estado ativo, suspensão, expiração forçada e cargo atual no banco
  try {
    const { createServerSupabaseClient } = await import('@/lib/supabase');
    const supabase = createServerSupabaseClient();
    const { data: dbUser, error } = await supabase
      .from('users')
      .select('id, role, ativo, suspenso_ate, sessao_expira_em')
      .eq('id', payload.sub)
      .maybeSingle();

    if (error || !dbUser) return null;
    if (dbUser.ativo === false) return null;

    const agoraMs = Date.now();
    if (dbUser.suspenso_ate && new Date(dbUser.suspenso_ate).getTime() > agoraMs) {
      return null;
    }
    if (dbUser.sessao_expira_em && new Date(dbUser.sessao_expira_em).getTime() <= agoraMs) {
      return null;
    }

    return {
      id: dbUser.id,
      role: typeof dbUser.role === 'string' ? dbUser.role : 'user',
    };
  } catch (err) {
    console.error('[AUTH] Falha ao validar estado da conta no banco:', err);
    return null;
  }
}
