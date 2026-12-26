"use client";

import { useEffect, useState } from "react";
import dynamic from "next/dynamic";
import { MathText } from "@/components/MathText";
import { sanitizarSvg } from "@/lib/seguranca";

const DiagramaQuestao = dynamic(
  () => import("./DiagramaQuestao").then((m) => m.DiagramaQuestao),
  {
    ssr: false,
    loading: () => (
      <div className="h-44 w-full animate-pulse rounded-xl bg-bat-bg-elevated/40" />
    ),
  }
);

function urlImagemSegura(url?: string | null): string | null {
  if (!url) return null;
  const limpa = url.trim();
  if (!limpa) return null;
  if (limpa.startsWith("/")) return limpa;
  try {
    const parsed = new URL(limpa);
    if (parsed.protocol === "https:") return limpa;
  } catch {
    return null;
  }
  return null;
}

/**
 * Quadro de Figuras e Gráficos da questão.
 *
 * Prioridade de renderização:
 * 1. Imagem real oficial (PNG/WebP/JPG) recortada da prova (`imagemUrl` / `figura_url`),
 *    com clique para ampliar em tela cheia;
 * 2. SVG oficial sanitizado contra XSS (`svg` / `figura_svg`);
 * 3. Diagramas técnicos gerados dinamicamente (lazy-loaded) ou descrição textual com KaTeX.
 */
export function QuadroFigura({
  descricao,
  svg,
  imagemUrl,
  titulo = "Figura da questão",
}: {
  descricao?: string | null;
  svg?: string | null;
  imagemUrl?: string | null;
  titulo?: string;
}) {
  const [modo, setModo] = useState<"diagrama" | "texto">("diagrama");
  const [mostrarDetalhes, setMostrarDetalhes] = useState(false);
  const [ampliada, setAmpliada] = useState(false);
  const [erroImagem, setErroImagem] = useState(false);

  const imgSegura = erroImagem ? null : urlImagemSegura(imagemUrl);
  const svgSeguro = sanitizarSvg(svg);

  useEffect(() => {
    setErroImagem(false);
  }, [imagemUrl]);

  useEffect(() => {
    if (!ampliada) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === "Escape") setAmpliada(false);
    };
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, [ampliada]);

  if (!descricao && !svgSeguro && !imgSegura) return null;

  return (
    <>
      <figure className="my-5 overflow-hidden rounded-2xl border border-bat-border bg-bat-bg-card shadow-[0_8px_24px_rgba(0,0,0,0.35)]">
        {/* Moldura do quadro com controles */}
        <figcaption className="flex flex-wrap items-center justify-between gap-2 border-b border-bat-border bg-bat-bg-secondary px-4 py-2.5">
          <div className="flex items-center gap-2">
            <span className="text-sm">{imgSegura ? "🖼️" : "📐"}</span>
            <span className="text-xs font-bold uppercase tracking-wider text-bat-gold-400">
              {titulo}
            </span>
          </div>

          {imgSegura && (
            <button
              type="button"
              onClick={() => setAmpliada(true)}
              className="rounded-lg border border-bat-border bg-bat-bg-card px-2.5 py-1 text-[11px] font-semibold text-bat-text-secondary transition-colors hover:border-bat-gold-400/50 hover:text-bat-gold-400 cursor-pointer"
            >
              🔍 Ampliar imagem
            </button>
          )}

          {/* Alternador de visualização se não tiver imagem real nem SVG pré-definido */}
          {!imgSegura && !svgSeguro && descricao && (
            <div className="flex items-center gap-1 rounded-lg bg-neutral-900/60 p-1 border border-neutral-800">
              <button
                type="button"
                onClick={() => setModo("diagrama")}
                className={`rounded-md px-2.5 py-1 text-xs font-semibold transition-all ${
                  modo === "diagrama"
                    ? "bg-bat-gold-400 text-black shadow-xs"
                    : "text-neutral-400 hover:text-white"
                }`}
              >
                📊 Gráfico / Diagrama
              </button>
              <button
                type="button"
                onClick={() => setModo("texto")}
                className={`rounded-md px-2.5 py-1 text-xs font-semibold transition-all ${
                  modo === "texto"
                    ? "bg-bat-gold-400 text-black shadow-xs"
                    : "text-neutral-400 hover:text-white"
                }`}
              >
                📝 Descrição Textual
              </button>
            </div>
          )}
        </figcaption>

        <div className="p-4 sm:p-5">
          {imgSegura ? (
            <div className="space-y-3">
              <div className="flex w-full justify-center rounded-xl bg-white/95 p-2 sm:p-3">
                {/* eslint-disable-next-line @next/next/no-img-element */}
                <img
                  src={imgSegura}
                  alt={descricao || titulo}
                  loading="lazy"
                  decoding="async"
                  onClick={() => setAmpliada(true)}
                  onError={() => setErroImagem(true)}
                  className="max-h-[460px] w-auto max-w-full cursor-zoom-in rounded-lg object-contain transition-transform duration-200 hover:scale-[1.01]"
                />
              </div>

              {descricao && (
                <div className="pt-1 text-center">
                  <button
                    type="button"
                    onClick={() => setMostrarDetalhes((prev) => !prev)}
                    className="text-xs font-medium text-bat-text-muted hover:text-bat-gold-400 transition-colors inline-flex items-center gap-1.5 cursor-pointer"
                  >
                    <span>{mostrarDetalhes ? "Ocultar" : "Ver"} descrição acessível da imagem</span>
                    <span className="text-[10px]">{mostrarDetalhes ? "▲" : "▼"}</span>
                  </button>

                  {mostrarDetalhes && (
                    <div className="mt-3 rounded-xl border border-bat-border/60 bg-bat-bg-elevated/40 p-3.5 text-left text-xs leading-relaxed text-bat-text-secondary">
                      <MathText>{descricao}</MathText>
                    </div>
                  )}
                </div>
              )}
            </div>
          ) : svgSeguro ? (
            <div
              className="flex w-full justify-center [&_svg]:h-auto [&_svg]:max-w-full"
              dangerouslySetInnerHTML={{ __html: svgSeguro }}
            />
          ) : modo === "diagrama" && descricao ? (
            <div className="space-y-4">
              <DiagramaQuestao descricao={descricao} />

              {/* Expansor opcional para ver o texto exato da prova */}
              <div className="pt-2 text-center">
                <button
                  type="button"
                  onClick={() => setMostrarDetalhes((prev) => !prev)}
                  className="text-xs font-medium text-bat-text-muted hover:text-bat-gold-400 transition-colors inline-flex items-center gap-1.5 cursor-pointer"
                >
                  <span>{mostrarDetalhes ? "Ocultar" : "Ver"} transcrição do enunciado da imagem</span>
                  <span className="text-[10px]">{mostrarDetalhes ? "▲" : "▼"}</span>
                </button>

                {mostrarDetalhes && (
                  <div className="mt-3 rounded-xl border border-bat-border/60 bg-bat-bg-elevated/40 p-3.5 text-left text-xs leading-relaxed text-bat-text-secondary">
                    <MathText>{descricao}</MathText>
                  </div>
                )}
              </div>
            </div>
          ) : (
            <div className="rounded-xl border border-bat-border bg-bat-bg-elevated/40 p-4 font-mono text-sm leading-relaxed text-bat-text-secondary">
              <MathText>{descricao}</MathText>
            </div>
          )}
        </div>
      </figure>

      {/* Lightbox de ampliação para gráficos/figuras da prova */}
      {ampliada && imgSegura && (
        <div
          role="dialog"
          aria-modal="true"
          aria-label={titulo}
          onClick={() => setAmpliada(false)}
          className="fixed inset-0 z-[90] flex items-center justify-center bg-black/90 p-3 sm:p-6 backdrop-blur-sm"
        >
          <div
            onClick={(e) => e.stopPropagation()}
            className="relative max-h-[92vh] max-w-[95vw] overflow-auto rounded-2xl border border-bat-gold-400/40 bg-white p-3 sm:p-5 shadow-2xl"
          >
            <button
              type="button"
              onClick={() => setAmpliada(false)}
              className="fixed top-4 right-4 z-[95] rounded-xl border border-bat-border bg-bat-bg-card/95 px-3.5 py-2 text-xs font-bold text-bat-text shadow-lg hover:border-bat-gold-400 hover:text-bat-gold-400 cursor-pointer"
            >
              ✕ Fechar (ESC)
            </button>
            {/* eslint-disable-next-line @next/next/no-img-element */}
            <img
              src={imgSegura}
              alt={descricao || titulo}
              className="max-h-[84vh] w-auto max-w-full rounded-lg object-contain"
            />
          </div>
        </div>
      )}
    </>
  );
}
