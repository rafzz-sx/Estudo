"use client";

import { useEffect, useRef, useState, useTransition } from "react";
import { useRouter } from "next/navigation";
import { useAuthStore } from "@/stores/auth-store";

const CHUNK_RELOAD_KEY = "batcaverna_chunk_reload_ts";

function ehErroDeChunk(err: Error | null | undefined): boolean {
  const msg = `${err?.name ?? ""} ${err?.message ?? ""}`.toLowerCase();
  return (
    msg.includes("chunkloaderror") ||
    msg.includes("loading chunk") ||
    msg.includes("failed to fetch dynamically imported module") ||
    msg.includes("importing a module script failed")
  );
}

export default function PrivadoErrorBoundary({
  error,
  reset,
}: {
  error: Error & { digest?: string };
  reset: () => void;
}) {
  const router = useRouter();
  const [tentando, setTentando] = useState(false);
  const [, startTransition] = useTransition();
  const isMountedRef = useRef(true);
  const jaTentouAutoReset = useRef(false);
  const retryTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);

  useEffect(() => {
    isMountedRef.current = true;
    console.warn("[BatCaverna] Transição de rota interceptada pelo ErrorBoundary:", error?.message);

    // 1. Falha de chunk pós-deploy: tenta reload automático 1 única vez a cada 30s
    if (ehErroDeChunk(error) && typeof window !== "undefined") {
      try {
        const ultimo = Number(sessionStorage.getItem(CHUNK_RELOAD_KEY) || "0");
        if (Date.now() - ultimo > 30_000) {
          sessionStorage.setItem(CHUNK_RELOAD_KEY, String(Date.now()));
          window.location.reload();
          return;
        }
      } catch {}
    }

    // 2. Se o erro foi estritamente cancelamento de transição/navegação (AbortError),
    // tenta recuperação suave uma única vez.
    const isAbort =
      error?.name === "AbortError" ||
      error?.message?.toLowerCase().includes("abort") ||
      error?.message?.toLowerCase().includes("cancelled");

    if (isAbort && !jaTentouAutoReset.current) {
      jaTentouAutoReset.current = true;
      const timer = setTimeout(() => {
        try {
          reset();
        } catch {}
      }, 100);
      return () => clearTimeout(timer);
    }

    if (!isAbort) {
      // Telemetria silenciosa gratuita para o Painel de Saúde do Admin
      try {
        const token =
          typeof window !== "undefined" ? useAuthStore.getState().accessToken : null;
        fetch("/api/telemetria/erro", {
          method: "POST",
          keepalive: true,
          credentials: "same-origin",
          headers: {
            "Content-Type": "application/json",
            ...(token ? { Authorization: `Bearer ${token}` } : {}),
          },
          body: JSON.stringify({
            mensagem: error?.message || "Erro desconhecido na área privada",
            digest: error?.digest,
            rota: typeof window !== "undefined" ? window.location.pathname : "",
          }),
        }).catch(() => undefined);
      } catch {}
    }

    return () => {
      isMountedRef.current = false;
      if (retryTimerRef.current) clearTimeout(retryTimerRef.current);
    };
  }, [error, reset]);

  const handleRetry = () => {
    setTentando(true);
    try {
      reset();
    } catch {}
    try {
      startTransition(() => {
        router.refresh();
      });
    } catch {}

    // Só recarrega a janela inteira se o reset não conseguiu desmontar o ErrorBoundary em 450ms
    retryTimerRef.current = setTimeout(() => {
      if (isMountedRef.current) {
        window.location.reload();
      }
    }, 450);
  };

  return (
    <div className="flex min-h-[65vh] flex-col items-center justify-center p-6 text-center">
      <div className="relative mb-5 flex h-20 w-20 items-center justify-center rounded-2xl border border-bat-gold-400/30 bg-bat-gold-400/10 shadow-[0_0_35px_rgba(234,179,8,0.18)]">
        <span className="text-3xl">⚡</span>
      </div>

      <h2 className="mb-2 text-xl font-black text-bat-text sm:text-2xl">
        Transição de Tela Interrompida
      </h2>
      <p className="mb-6 max-w-md text-xs sm:text-sm text-bat-text-secondary leading-relaxed">
        Você trocou de tela muito rápido ou a conexão oscilou brevemente.
        Seus dados e progresso estão 100% seguros na BatCaverna.
      </p>

      <div className="flex flex-wrap items-center justify-center gap-3">
        <button
          type="button"
          disabled={tentando}
          onClick={handleRetry}
          className="flex items-center gap-2 rounded-xl bg-bat-gold-400 px-5 py-2.5 text-xs sm:text-sm font-bold text-black transition-all hover:bg-bat-gold-300 active:scale-95 shadow-md shadow-bat-gold-400/20 disabled:opacity-80"
        >
          <span className={tentando ? "animate-spin" : ""}>🔄</span>
          <span>{tentando ? "Recarregando..." : "Tentar Novamente"}</span>
        </button>

        <button
          type="button"
          onClick={() => {
            window.location.href = "/dashboard";
          }}
          className="rounded-xl border border-bat-border bg-bat-bg-elevated px-5 py-2.5 text-xs sm:text-sm font-semibold text-bat-text transition-all hover:border-bat-gold-400/40 hover:text-bat-gold-400 active:scale-95"
        >
          Ir para o Painel
        </button>
      </div>
    </div>
  );
}

