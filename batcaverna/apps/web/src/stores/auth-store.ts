import { create } from 'zustand';
import { persist } from 'zustand/middleware';
// Módulo sem dependências (nem de stores): importar aqui não cria ciclo.
import { apagarProvaSalva } from '@/lib/prova-em-andamento';

// ─── Tipo do usuário no client ───────────────────────────────
interface AuthUser {
  id: string;
  nome: string;
  apelido: string;
  email: string;
  email_verified: boolean;
  avatar_url: string | null;
  banner_url: string | null;
  banner_tipo?: 'imagem' | 'gif' | 'video' | null;
  bio: string | null;
  role: 'user' | 'admin';
  xp_total: number;
  nivel_atual: number;
  streak_dias: number;
  maior_combo_pessoal: number;
  // Combo persistido no banco: sobrevive à troca de página e ao refresh.
  combo_atual?: number;
  maior_streak?: number;
  questoes_respondidas?: number;
  total_acertos?: number;
  taxa_acerto?: number;
  tempo_total_estudo?: number;
  sessao_expira_em?: string | null;
  materia_mais_estudada?: {
    nome: string | null;
    emoji: string | null;
    questoes: number;
  } | null;
}

interface AuthState {
  // State
  user: AuthUser | null;
  accessToken: string | null;
  refreshToken: string | null;
  isLoading: boolean;

  // Actions
  setAuth: (user: AuthUser, accessToken: string, refreshToken: string) => void;
  setAccessToken: (token: string) => void;
  logout: () => void;
  updateUser: (partial: Partial<AuthUser>) => void;
}

export const useAuthStore = create<AuthState>()(
  persist(
    (set) => ({
      user: null,
      accessToken: null,
      refreshToken: null,
      isLoading: false,

      setAuth: (user, accessToken, refreshToken) =>
        set({
          user,
          accessToken,
          refreshToken,
          isLoading: false,
        }),

      setAccessToken: (token) =>
        set({ accessToken: token }),

      logout: () => {
        set({
          user: null,
          accessToken: null,
          refreshToken: null,
        });
        // Nada da sessão que acabou pode ficar no cache do service worker
        // para a próxima pessoa que abrir este navegador. O SW responde a
        // esta mensagem apagando todos os caches (ver public/sw.js).
        if (typeof navigator !== 'undefined' && navigator.serviceWorker?.controller) {
          navigator.serviceWorker.controller.postMessage({ tipo: 'LIMPAR_CACHE' });
        }
        // A prova em andamento também é da sessão que acabou. Ela já carrega o
        // dono e é recusada na leitura, mas não há motivo para deixá-la no
        // aparelho: quem sai não volta para a mesma prova.
        apagarProvaSalva();
      },

      updateUser: (partial) =>
        set((state) => ({
          user: state.user
            ? { ...state.user, ...partial }
            : partial.id
            ? (partial as AuthUser)
            : null,
        })),
    }),
    {
      name: 'batcaverna-auth',
      // Tokens de sessão ficam protegidos nos cookies HttpOnly emitidos pelo servidor;
      // nunca persistir accessToken/refreshToken em localStorage (reduz superfície de XSS).
      partialize: (state) => ({
        user: state.user,
      }),
      onRehydrateStorage: () => (state) => {
        // Limpa eventuais tokens legados de versões anteriores salvos em localStorage
        if (state && (state.accessToken || state.refreshToken)) {
          state.setAccessToken(null as unknown as string);
        }
      },
    }
  )
);

// ─── Helper: chamadas autenticadas à API ─────────────────────
// Várias telas disparam requisições em paralelo. Sem esta trava, um token
// expirado provocava N chamadas simultâneas a /api/auth/refresh — e as
// perdedoras da corrida recebiam "refresh token inválido" e deslogavam o
// usuário no meio do estudo.
let refreshEmAndamento: Promise<string | null> | null = null;

async function renovarToken(): Promise<string | null> {
  if (refreshEmAndamento) return refreshEmAndamento;

  refreshEmAndamento = (async () => {
    const { refreshToken, user, setAuth, setAccessToken, logout } = useAuthStore.getState();

    try {
      // Usa o cookie HttpOnly `bat_refresh_token` via credentials: 'same-origin'
      // (com fallback opcional para token em memória).
      const res = await fetch('/api/auth/refresh', {
        method: 'POST',
        credentials: 'same-origin',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(refreshToken ? { refresh_token: refreshToken } : {}),
      });

      if (!res.ok) {
        logout();
        return null;
      }

      const json = await res.json();
      const novoToken: string | undefined = json?.data?.access_token;
      const novoRefresh: string | undefined = json?.data?.refresh_token;
      if (!novoToken) {
        logout();
        return null;
      }

      if (user && novoRefresh) {
        setAuth(user, novoToken, novoRefresh);
      } else {
        setAccessToken(novoToken);
      }
      return novoToken;
    } catch {
      // Falha de rede não deve deslogar: pode ser oscilação momentânea.
      return null;
    } finally {
      // Libera a trava no próximo tick, para que chamadas que chegaram
      // durante o refresh reaproveitem o resultado.
      setTimeout(() => {
        refreshEmAndamento = null;
      }, 0);
    }
  })();

  return refreshEmAndamento;
}

export async function fetchWithAuth(
  url: string,
  options: RequestInit = {}
): Promise<Response> {
  const enviar = (accessToken: string | null) => {
    const headers = new Headers(options.headers || {});
    // Só declara JSON quando há corpo — em GET/DELETE o header é ruído.
    if (options.body && !headers.has('Content-Type')) {
      headers.set('Content-Type', 'application/json');
    }
    if (accessToken) headers.set('Authorization', `Bearer ${accessToken}`);

    return fetch(url, { ...options, headers, credentials: 'same-origin' });
  };

  const response = await enviar(useAuthStore.getState().accessToken);
  if (response.status !== 401) return response;

  const novoToken = await renovarToken();
  if (!novoToken) return response;

  return enviar(novoToken);
}
