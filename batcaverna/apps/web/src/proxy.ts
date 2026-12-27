import { NextRequest, NextResponse } from 'next/server';

/**
 * Proxy de autenticação.
 *
 * Era `middleware.ts`. O Next.js 16 depreciou esse nome de arquivo e a
 * função exportada, renomeando ambos para `proxy` — a funcionalidade é
 * idêntica. Mantido aqui já no nome novo para não depender de um
 * convenção marcada como deprecated.
 */
import { verifyAccessToken } from '@/lib/auth';

// Rotas que requerem autenticação
// Todas as rotas do route group `(privado)`. Faltavam seis: quem estava
// deslogado abria /caderno ou /progresso e via uma tela quebrada em vez de
// ser mandado para o login (os dados em si já eram protegidos na API).
const PROTECTED_ROUTES = [
  '/dashboard',
  '/progresso',
  '/concursos',
  '/questoes',
  '/simulado',
  '/redacao',
  '/revisoes',
  '/caderno',
  '/cronograma',
  '/bizus',
  '/ranking',
  '/chat',
  '/musica',
  '/tickets',
  '/novidades',
  '/feedback',
  '/perfil',
  '/admin',
];

// Rotas que NÃO devem ser acessadas se já logado
const AUTH_ROUTES = ['/auth'];

// Métodos que alteram estado e exigem verificação de origem (defesa em profundidade contra CSRF)
const METODOS_MUTAVEIS = new Set(['POST', 'PUT', 'PATCH', 'DELETE']);

export async function proxy(request: NextRequest) {
  const { pathname } = request.nextUrl;

  // ─── Proteção CSRF (Origin vs Host) nas rotas de API mutáveis ──
  if (pathname.startsWith('/api/')) {
    if (METODOS_MUTAVEIS.has(request.method.toUpperCase())) {
      const origin = request.headers.get('origin');
      const host = request.headers.get('x-forwarded-host') || request.headers.get('host');
      if (origin && host) {
        try {
          const originHost = new URL(origin).host.toLowerCase();
          const expectedHost = host.split(',')[0].trim().toLowerCase();
          if (originHost !== expectedHost) {
            return NextResponse.json(
              { success: false, error: 'Origem da requisição não permitida.' },
              { status: 403 }
            );
          }
        } catch {
          return NextResponse.json(
            { success: false, error: 'Cabeçalho Origin inválido.' },
            { status: 403 }
          );
        }
      }
    }
    return NextResponse.next();
  }

  // ─── Ignorar arquivos estáticos conhecidos ──────────────────
  const ehAssetEstatico = /\.(?:ico|png|jpg|jpeg|gif|webp|avif|svg|css|js|map|woff2?|ttf|eot|txt|xml|json|webmanifest|mp3|mp4|webm)$/i.test(
    pathname
  );
  if (
    pathname.startsWith('/_next/') ||
    pathname.startsWith('/favicon') ||
    ehAssetEstatico
  ) {
    return NextResponse.next();
  }

  // ─── Extrair access token do cookie ou header ───────────────
  const accessToken =
    request.cookies.get('bat_access_token')?.value ||
    request.headers.get('Authorization')?.replace('Bearer ', '');

  const isProtectedRoute = PROTECTED_ROUTES.some(
    (route) => pathname === route || pathname.startsWith(`${route}/`)
  );
  const isAuthRoute = AUTH_ROUTES.some(
    (route) => pathname === route || pathname.startsWith(`${route}/`)
  );

  // ─── Rota protegida sem token → redirecionar para login ─────
  if (isProtectedRoute) {
    if (!accessToken) {
      const loginUrl = new URL('/auth', request.url);
      loginUrl.searchParams.set('redirect', pathname);
      return NextResponse.redirect(loginUrl);
    }

    const payload = await verifyAccessToken(accessToken);
    if (!payload) {
      const loginUrl = new URL('/auth', request.url);
      loginUrl.searchParams.set('redirect', pathname);
      loginUrl.searchParams.set('expired', '1');
      return NextResponse.redirect(loginUrl);
    }

    // ─── Rota admin: verificar role ───────────────────────────
    if (pathname.startsWith('/admin') && payload.role !== 'admin') {
      return NextResponse.redirect(new URL('/dashboard', request.url));
    }

    // Antes, daqui saíam dois cabeçalhos `x-user-id` e `x-user-role`. O
    // comentário dizia "para as páginas", mas `response.headers` é a resposta
    // que vai para o NAVEGADOR — para repassar algo à página seria
    // `NextResponse.next({ request: { headers } })`. Ou seja: não chegavam a
    // página nenhuma (nenhum arquivo os lia) e iam para o cliente, ficando
    // registrados em log de proxy e de CDN a cada resposta HTML.
    return NextResponse.next();
  }

  // ─── Rota de auth com token válido → redirecionar para dashboard
  if (isAuthRoute && accessToken) {
    const payload = await verifyAccessToken(accessToken);
    if (payload) {
      return NextResponse.redirect(new URL('/dashboard', request.url));
    }
  }

  return NextResponse.next();
}

export const config = {
  matcher: ['/((?!_next/static|_next/image|favicon.ico).*)'],
};
