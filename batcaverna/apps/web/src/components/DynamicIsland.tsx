"use client";

import { useCallback, useEffect, useRef, useState } from "react";
import Link from "next/link";
import {
  usePlayerStore,
  formatarTempoMusica,
  extrairVideoIdYouTube,
} from "@/stores/player-store";
import {
  Play,
  Pause,
  SkipBack,
  SkipForward,
  Shuffle,
  Repeat,
  Repeat1,
  Volume2,
  Volume1,
  VolumeX,
  Music,
  ChevronDown,
  X,
} from "lucide-react";

/**
 * Dynamic Island do player.
 *
 * Acompanha o aluno por toda a plataforma e muda de cor conforme a capa da
 * música que está tocando — as cores não são fixas, são extraídas da arte de
 * cada faixa (com piso de contraste, ver abaixo).
 *
 * Três estados:
 *   • normal     capa, título e play/pause
 *   • expandido  controles completos e barra de progresso arrastável
 *   • recolhido  pastilha pequena; a música continua e a fila é preservada
 *
 * Posição: rodapé no celular, topo no desktop. No celular a ilha é fixa e não
 * empurra o conteúdo — no topo ela cobria o começo do enunciado justamente
 * quando o aluno rolava para cima para reler a questão.
 */

/**
 * Piso de contraste das cores extraídas da capa.
 *
 * O gradiente da ilha vem das duas cores dominantes da arte, e todo o texto
 * por cima é BRANCO. Numa capa clara — fundo bege, foto estourada, ilustração
 * pastel — a cor dominante saía clara e o resultado era branco sobre quase
 * branco: título, artista e tempo ficavam ilegíveis. Não havia nenhuma trava.
 *
 * O teto é de LUMINÂNCIA RELATIVA (WCAG), não de luminosidade HSL. A diferença
 * importa: amarelo e verde-oliva são percebidos como muito mais claros que
 * azul com o mesmo L do HSL. Travando por L, um oliva escuro passava com
 * 3,9:1 — abaixo do mínimo legível. Travando por luminância, todo matiz chega
 * ao mesmo contraste real.
 *
 *   contraste = (1,05) / (luminância + 0,05)
 *   para 4,5:1  ->  luminância <= 1,05/4,5 - 0,05 = 0,1833
 *
 * A identidade da capa é preservada: matiz e saturação ficam intactos, só a
 * luminosidade desce — e desce o mínimo necessário, por busca binária.
 */
/** Teto de luminância do fundo: garante 4,5:1 com texto branco. */
const LUZ_MAX_FUNDO = 0.18;
/** O destaque (borda e brilho) não recebe texto, então pode ser mais vivo. */
const LUZ_MAX_DESTAQUE = 0.45;

function rgbParaHsl(r: number, g: number, b: number): [number, number, number] {
  const rn = r / 255;
  const gn = g / 255;
  const bn = b / 255;
  const max = Math.max(rn, gn, bn);
  const min = Math.min(rn, gn, bn);
  const l = (max + min) / 2;

  if (max === min) return [0, 0, l];

  const d = max - min;
  const s = l > 0.5 ? d / (2 - max - min) : d / (max + min);

  let h: number;
  if (max === rn) h = ((gn - bn) / d + (gn < bn ? 6 : 0)) / 6;
  else if (max === gn) h = ((bn - rn) / d + 2) / 6;
  else h = ((rn - gn) / d + 4) / 6;

  return [h, s, l];
}

function hslParaRgb(h: number, s: number, l: number): [number, number, number] {
  if (s === 0) {
    const v = Math.round(l * 255);
    return [v, v, v];
  }

  const q = l < 0.5 ? l * (1 + s) : l + s - l * s;
  const p = 2 * l - q;

  const canal = (t: number) => {
    let tt = t;
    if (tt < 0) tt += 1;
    if (tt > 1) tt -= 1;
    if (tt < 1 / 6) return p + (q - p) * 6 * tt;
    if (tt < 1 / 2) return q;
    if (tt < 2 / 3) return p + (q - p) * (2 / 3 - tt) * 6;
    return p;
  };

  return [
    Math.round(canal(h + 1 / 3) * 255),
    Math.round(canal(h) * 255),
    Math.round(canal(h - 1 / 3) * 255),
  ];
}

/** Luminância relativa da WCAG 2.1. */
function luminancia([r, g, b]: [number, number, number]): number {
  const canal = (v: number) => {
    const c = v / 255;
    return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
  };
  return 0.2126 * canal(r) + 0.7152 * canal(g) + 0.0722 * canal(b);
}

/**
 * Escurece a cor até caber no teto de luminância, mexendo SÓ na luminosidade.
 *
 * Busca binária porque a relação entre L do HSL e luminância não é linear e
 * muda com o matiz — não dá para calcular o L alvo direto. 24 passos levam a
 * precisão bem além do que 8 bits por canal conseguem representar.
 */
function comContraste(
  rgb: [number, number, number],
  tetoLuz: number
): [number, number, number] {
  if (luminancia(rgb) <= tetoLuz) return rgb;

  const [h, s, l] = rgbParaHsl(rgb[0], rgb[1], rgb[2]);

  let baixo = 0;
  let alto = l;
  let melhor: [number, number, number] = hslParaRgb(h, s, 0);

  for (let i = 0; i < 24; i++) {
    const meio = (baixo + alto) / 2;
    const tentativa = hslParaRgb(h, s, meio);
    if (luminancia(tentativa) <= tetoLuz) {
      melhor = tentativa;
      baixo = meio;
    } else {
      alto = meio;
    }
  }

  return melhor;
}

function hex([r, g, b]: [number, number, number]): string {
  return (
    "#" +
    [r, g, b].map((v) => Math.max(0, Math.min(255, v)).toString(16).padStart(2, "0")).join("")
  );
}

/** Extrai as duas cores dominantes da capa, para o gradiente do widget. */
function extrairCores(
  url: string
): Promise<{ primaria: string; secundaria: string } | null> {
  return new Promise((resolve) => {
    const img = new Image();
    img.crossOrigin = "anonymous";

    img.onload = () => {
      try {
        const canvas = document.createElement("canvas");
        const tamanho = 32; // amostra pequena basta e é rápida
        canvas.width = tamanho;
        canvas.height = tamanho;

        const ctx = canvas.getContext("2d", { willReadFrequently: true });
        if (!ctx) return resolve(null);

        ctx.drawImage(img, 0, 0, tamanho, tamanho);
        const { data } = ctx.getImageData(0, 0, tamanho, tamanho);

        // Agrupa em blocos de cor para achar as duas famílias dominantes.
        const contagem = new Map<string, { n: number; r: number; g: number; b: number }>();

        for (let i = 0; i < data.length; i += 4) {
          const a = data[i + 3];
          if (a < 200) continue; // ignora transparência

          const r = data[i];
          const g = data[i + 1];
          const b = data[i + 2];

          // Descarta quase-preto e quase-branco: não geram gradiente legível.
          const luz = (r + g + b) / 3;
          if (luz < 25 || luz > 235) continue;

          const chave = `${r >> 5}-${g >> 5}-${b >> 5}`;
          const atual = contagem.get(chave) ?? { n: 0, r: 0, g: 0, b: 0 };
          contagem.set(chave, {
            n: atual.n + 1,
            r: atual.r + r,
            g: atual.g + g,
            b: atual.b + b,
          });
        }

        const ordenadas = [...contagem.values()].sort((a, b) => b.n - a.n);
        if (!ordenadas.length) return resolve(null);

        const media = (c: { n: number; r: number; g: number; b: number }) =>
          [
            Math.round(c.r / c.n),
            Math.round(c.g / c.n),
            Math.round(c.b / c.n),
          ] as [number, number, number];

        resolve({
          primaria: hex(comContraste(media(ordenadas[0]), LUZ_MAX_DESTAQUE)),
          secundaria: hex(
            comContraste(media(ordenadas[1] ?? ordenadas[0]), LUZ_MAX_FUNDO)
          ),
        });
      } catch {
        // Capa de outro domínio sem CORS "suja" o canvas e bloqueia a leitura.
        resolve(null);
      }
    };

    img.onerror = () => resolve(null);
    img.src = url;
  });
}

export function DynamicIsland() {
  const fila = usePlayerStore((s) => s.fila);
  const indice = usePlayerStore((s) => s.indice);
  const tocando = usePlayerStore((s) => s.tocando);
  const posicao = usePlayerStore((s) => s.posicao);
  const duracao = usePlayerStore((s) => s.duracao);
  const volume = usePlayerStore((s) => s.volume);
  const aleatorio = usePlayerStore((s) => s.aleatorio);
  const repetir = usePlayerStore((s) => s.repetir);
  const expandido = usePlayerStore((s) => s.expandido);
  const minimizado = usePlayerStore((s) => s.minimizado);
  const corPrimaria = usePlayerStore((s) => s.corPrimaria);
  const corSecundaria = usePlayerStore((s) => s.corSecundaria);

  const alternarPlay = usePlayerStore((s) => s.alternarPlay);
  const proxima = usePlayerStore((s) => s.proxima);
  const anterior = usePlayerStore((s) => s.anterior);
  const irPara = usePlayerStore((s) => s.irPara);
  const definirVolume = usePlayerStore((s) => s.definirVolume);
  const alternarAleatorio = usePlayerStore((s) => s.alternarAleatorio);
  const alternarRepetir = usePlayerStore((s) => s.alternarRepetir);
  const definirExpandido = usePlayerStore((s) => s.definirExpandido);
  const alternarMinimizado = usePlayerStore((s) => s.alternarMinimizado);
  const definirCores = usePlayerStore((s) => s.definirCores);
  const fechar = usePlayerStore((s) => s.fechar);

  const musica = fila[indice];
  const capaProcessada = useRef<string | null>(null);
  const [arrastando, setArrastando] = useState<number | null>(null);

  const [avisoPlayer, setAvisoPlayer] = useState<string | null>(null);

  const volumeAnterior = useRef(0.7);
  const toggleMudo = useCallback(() => {
    if (volume > 0) {
      volumeAnterior.current = volume;
      definirVolume(0);
    } else {
      const volRestaurar = volumeAnterior.current > 0 ? volumeAnterior.current : 0.7;
      definirVolume(volRestaurar);
    }
  }, [volume, definirVolume]);

  // O `onMouseUp`/`onTouchEnd` ficava só no <input>. Quem arrastava e soltava
  // o dedo fora da barra — o normal num celular, a barra tem 4px de altura —
  // nunca disparava o evento: a posição congelava no valor arrastado e a
  // música seguia tocando em outro ponto. Ouvir no documento resolve, porque
  // o ponteiro sempre é solto em algum lugar.
  const soltar = useCallback(() => {
    setArrastando((v) => {
      if (v != null) irPara(v);
      return null;
    });
  }, [irPara]);

  useEffect(() => {
    if (arrastando == null) return;
    window.addEventListener("pointerup", soltar);
    window.addEventListener("pointercancel", soltar);
    return () => {
      window.removeEventListener("pointerup", soltar);
      window.removeEventListener("pointercancel", soltar);
    };
  }, [arrastando, soltar]);

  // Espaço e setas controlam o player de qualquer tela — desde que o aluno
  // não esteja digitando num campo (senão a barra de espaço pausaria a
  // música no meio de uma mensagem do chat).
  //
  // DUAS TRAVAS que faltavam, e as duas valiam para a plataforma inteira:
  //
  //   1. O atalho era registrado MESMO SEM MÚSICA. O `if (!musica) return
  //      null` fica depois dos efeitos, então o ouvinte existia em toda tela
  //      logada, tocando ou não. Com `preventDefault()` no Espaço, rolar a
  //      página com a barra de espaço — comportamento padrão do navegador —
  //      parava de funcionar em todo o site.
  //
  //   2. Espaço também ATIVA um botão em foco. Como <button> não é INPUT
  //      nem TEXTAREA, o atalho engolia a tecla: quem navega por teclado não
  //      conseguia marcar alternativa, entregar simulado nem abrir menu
  //      nenhum. São 151 botões na plataforma.
  useEffect(() => {
    if (!musica) return;

    const atalho = (e: KeyboardEvent) => {
      const alvo = e.target as HTMLElement | null;
      if (!alvo) return;

      // Campo de digitação: a tecla é do aluno, não do player.
      if (
        alvo.tagName === "INPUT" ||
        alvo.tagName === "TEXTAREA" ||
        alvo.tagName === "SELECT" ||
        alvo.isContentEditable
      ) {
        return;
      }

      // Elemento que o próprio navegador aciona com Espaço/Enter.
      if (alvo.closest("button, a, summary, [role='button'], [tabindex]")) {
        return;
      }

      if (e.code === "Space") {
        e.preventDefault();
        alternarPlay();
      } else if (e.code === "ArrowRight" && e.shiftKey) {
        e.preventDefault();
        proxima();
      } else if (e.code === "ArrowLeft" && e.shiftKey) {
        e.preventDefault();
        anterior();
      }
    };

    window.addEventListener("keydown", atalho);
    return () => window.removeEventListener("keydown", atalho);
  }, [musica, alternarPlay, proxima, anterior]);

  // Recalcula as cores sempre que a capa muda.
  useEffect(() => {
    if (!musica?.capa_url || capaProcessada.current === musica.capa_url) return;
    capaProcessada.current = musica.capa_url;

    extrairCores(musica.capa_url).then((cores) => {
      if (cores) definirCores(cores.primaria, cores.secundaria);
    });
  }, [musica?.capa_url, definirCores]);

  const progresso = duracao > 0 ? ((arrastando ?? posicao) / duracao) * 100 : 0;
  const ehYouTube =
    musica?.fonte === "youtube" ||
    Boolean(extrairVideoIdYouTube(musica?.audio_url));

  return (
    <>
      {!musica ? null : minimizado ? (
        <div
          data-bat-dynamic-island="true"
          className="fixed top-14 right-3 z-40 sm:top-15 sm:right-4 lg:top-4 lg:right-6"
        >
          <button
            onClick={alternarMinimizado}
            className="group flex items-center gap-2 rounded-full border py-1.5 pl-1.5 pr-3 shadow-2xl backdrop-blur-2xl transition-all duration-300 hover:scale-105 active:scale-95 cursor-pointer"
            style={{
              background: `linear-gradient(135deg, ${corPrimaria}40, ${corSecundaria}f5)`,
              borderColor: `${corPrimaria}66`,
              boxShadow: `0 8px 24px ${corPrimaria}30, 0 2px 8px rgba(0,0,0,0.6)`,
            }}
            aria-label={`Reabrir o player — tocando ${musica.titulo}`}
            title={`${musica.titulo}${musica.artista ? ` — ${musica.artista}` : ""}`}
          >
            <span className="h-8 w-8 shrink-0 overflow-hidden rounded-full border border-white/20 bg-black/40 shadow-xs">
              {musica.capa_url ? (
                <img
                  src={musica.capa_url}
                  alt=""
                  className="h-full w-full object-cover"
                />
              ) : (
                <span className="flex h-full w-full items-center justify-center text-xs text-bat-gold-400">
                  <Music className="h-4 w-4" />
                </span>
              )}
            </span>
            <span className="text-white/90 group-hover:scale-110 transition-transform">
              {tocando ? (
                <Pause className="h-3.5 w-3.5 fill-current" />
              ) : (
                <Play className="h-3.5 w-3.5 fill-current ml-0.5" />
              )}
            </span>
          </button>
        </div>
      ) : (
        <div
          data-bat-dynamic-island="true"
          className={`fixed top-14 left-1/2 z-40 -translate-x-1/2 transition-all duration-500 ease-out sm:top-15 lg:top-4 ${
            expandido ? "w-[min(94vw,26.5rem)]" : "w-[min(90vw,22rem)]"
          }`}
        >
      <div
        className="overflow-hidden rounded-[1.75rem] border shadow-2xl backdrop-blur-2xl transition-all duration-500"
        style={{
          background: `linear-gradient(145deg, ${corPrimaria}28, ${corSecundaria}f2 55%, ${corSecundaria}fa)`,
          borderColor: `${corPrimaria}55`,
          boxShadow: `0 12px 36px ${corPrimaria}33, 0 4px 16px rgba(0,0,0,0.65)`,
        }}
      >
        {avisoPlayer && (
          <div className="bg-amber-500/25 border-b border-amber-500/30 px-3 py-1.5 text-center text-[11px] font-medium text-amber-200 animate-pulse">
            {avisoPlayer}
          </div>
        )}
        {/* ═══ BARRA RECOLHIDA ═══ */}
        <div className="flex items-center gap-2.5 px-3 py-2 sm:gap-3">
          <button
            onClick={() => definirExpandido(!expandido)}
            className="group relative h-10 w-10 shrink-0 cursor-pointer overflow-hidden rounded-xl border border-white/10 bg-black/40 shadow-sm transition-transform active:scale-95 sm:h-11 sm:w-11"
            aria-label={expandido ? "Recolher player" : "Expandir player"}
            title="Expandir controles do player"
          >
            {musica.capa_url ? (
              <img
                src={musica.capa_url}
                alt={musica.titulo}
                className="h-full w-full object-cover transition-transform duration-300 group-hover:scale-105"
              />
            ) : (
              <span className="flex h-full w-full items-center justify-center bg-white/5 text-bat-gold-400">
                <Music className="h-5 w-5" />
              </span>
            )}
          </button>

          <button
            onClick={() => definirExpandido(!expandido)}
            className="min-w-0 flex-1 cursor-pointer text-left focus:outline-none"
          >
            <div className="flex items-center gap-1.5">
              <p className="truncate text-xs font-bold text-white tracking-tight sm:text-[13px]">
                {musica.titulo}
              </p>
              {ehYouTube && (
                <span className="inline-flex items-center gap-1 shrink-0 rounded-md bg-red-600 px-1.5 py-0.5 text-[8.5px] font-black text-white tracking-wider shadow-xs uppercase">
                  YT
                </span>
              )}
            </div>
            <p className="truncate text-[11px] font-medium text-white/70">
              {musica.artista ?? "BatCaverna"}
            </p>
          </button>

          <div className="flex shrink-0 items-center gap-0.5 sm:gap-1">
            <Botao onClick={anterior} rotulo="Faixa anterior">
              <SkipBack className="h-3.5 w-3.5 sm:h-4 sm:w-4 fill-current" />
            </Botao>
            <button
              onClick={alternarPlay}
              className="flex h-9 w-9 cursor-pointer items-center justify-center rounded-full shadow-lg transition-transform hover:scale-105 active:scale-95 sm:h-10 sm:w-10"
              style={{ background: corPrimaria, color: "#0B0B0F" }}
              aria-label={tocando ? "Pausar" : "Tocar"}
            >
              {tocando ? (
                <Pause className="h-4 w-4 fill-current" />
              ) : (
                <Play className="h-4 w-4 fill-current ml-0.5" />
              )}
            </button>
            <Botao onClick={proxima} rotulo="Próxima faixa">
              <SkipForward className="h-3.5 w-3.5 sm:h-4 sm:w-4 fill-current" />
            </Botao>
          </div>
        </div>

        {/* Progresso fino quando recolhido */}
        {!expandido && (
          <div className="h-0.5 w-full bg-white/10">
            <div
              className="h-full transition-all"
              style={{ width: `${progresso}%`, background: corPrimaria }}
            />
          </div>
        )}

        {/* ═══ PAINEL EXPANDIDO ═══ */}
        {expandido && (
          <div className="px-4 pb-4">
            {/* Barra de progresso arrastável */}
            <div className="mb-2 mt-0.5">
              <input
                type="range"
                min={0}
                max={Math.max(duracao, 1)}
                step={0.5}
                value={arrastando ?? posicao}
                onChange={(e) => setArrastando(Number(e.target.value))}
                onPointerUp={soltar}
                onKeyUp={soltar}
                className="w-full cursor-pointer appearance-none rounded-full bg-white/20 transition-all hover:bg-white/30 [&::-webkit-slider-thumb]:h-3.5 [&::-webkit-slider-thumb]:w-3.5 [&::-webkit-slider-thumb]:appearance-none [&::-webkit-slider-thumb]:rounded-full [&::-webkit-slider-thumb]:shadow-md [&::-webkit-slider-thumb]:bg-white hover:[&::-webkit-slider-thumb]:scale-110 active:[&::-webkit-slider-thumb]:scale-125"
                style={{
                  height: 4,
                  accentColor: corPrimaria,
                }}
                aria-label="Posição da música"
              />
              <div className="mt-1 flex justify-between font-mono text-[10px] text-white/60 tabular-nums">
                <span>{formatarTempoMusica(arrastando ?? posicao)}</span>
                <span>{formatarTempoMusica(duracao)}</span>
              </div>
            </div>

            {/* Controles secundários */}
            <div className="flex items-center justify-between gap-1 sm:gap-2">
              {/* Aleatório */}
              <button
                onClick={alternarAleatorio}
                className={`flex h-8 w-8 cursor-pointer items-center justify-center rounded-xl transition-all ${
                  aleatorio
                    ? "bg-bat-gold-400/20 text-bat-gold-400 shadow-sm border border-bat-gold-400/50"
                    : "text-white/40 hover:text-white hover:bg-white/10"
                }`}
                aria-label="Modo aleatório"
                title={aleatorio ? "Modo aleatório ativo (clique para desativar)" : "Ativar modo aleatório"}
              >
                <Shuffle className="h-3.5 w-3.5" />
              </button>

              {/* Repetir */}
              <button
                onClick={alternarRepetir}
                className={`relative flex h-8 w-8 cursor-pointer items-center justify-center rounded-xl transition-all ${
                  repetir !== "nao"
                    ? "bg-bat-gold-400/20 text-bat-gold-400 shadow-sm border border-bat-gold-400/50 font-bold"
                    : "text-white/40 hover:text-white hover:bg-white/10"
                }`}
                aria-label="Modo de repetição"
                title={
                  repetir === "uma"
                    ? "Repetindo a faixa atual (clique para desativar)"
                    : repetir === "todas"
                    ? "Repetindo toda a fila (clique para repetir apenas esta)"
                    : "Repetição desativada (clique para ativar)"
                }
              >
                {repetir === "uma" ? (
                  <Repeat1 className="h-4 w-4" />
                ) : (
                  <Repeat className="h-3.5 w-3.5" />
                )}
                {repetir === "todas" && (
                  <span className="absolute -top-1 -right-1 text-[7.5px] font-black leading-none px-1 py-0.5 rounded-full bg-bat-gold-400 text-black shadow-xs">
                    ALL
                  </span>
                )}
                {repetir === "uma" && (
                  <span className="absolute -top-1 -right-1 text-[7.5px] font-black leading-none px-1 py-0.5 rounded-full bg-bat-gold-400 text-black shadow-xs">
                    1
                  </span>
                )}
              </button>

              {/* Volume com Mute Interativo */}
              <div className="flex flex-1 items-center gap-1.5 px-1 sm:px-2 min-w-0">
                <button
                  type="button"
                  onClick={toggleMudo}
                  className="p-1 rounded-lg hover:bg-white/10 transition-colors cursor-pointer shrink-0"
                  title={volume <= 0 ? "Desmutar volume" : "Mutar volume (silêncio total)"}
                  aria-label={volume <= 0 ? "Desmutar" : "Mutar"}
                >
                  {volume <= 0 ? (
                    <VolumeX className="h-4 w-4 text-red-400 animate-pulse" />
                  ) : volume < 0.5 ? (
                    <Volume1 className="h-4 w-4 text-white/70 hover:text-white" />
                  ) : (
                    <Volume2 className="h-4 w-4 text-white/70 hover:text-white" />
                  )}
                </button>
                <input
                  type="range"
                  min={0}
                  max={1}
                  step={0.01}
                  value={volume}
                  onChange={(e) => definirVolume(Number(e.target.value))}
                  className="w-full cursor-pointer appearance-none rounded-full bg-white/20 [&::-webkit-slider-thumb]:h-2.5 [&::-webkit-slider-thumb]:w-2.5 [&::-webkit-slider-thumb]:appearance-none [&::-webkit-slider-thumb]:rounded-full [&::-webkit-slider-thumb]:bg-white"
                  style={{ height: 3, accentColor: corPrimaria }}
                  aria-label="Volume"
                />
              </div>

              {/* Contador de Faixas */}
              <span className="hidden sm:inline-flex items-center rounded-full bg-white/10 border border-white/10 px-2 py-0.5 text-[10px] font-mono font-medium text-white/70">
                {indice + 1}/{fila.length}
              </span>

              {/* Link Sala de Música */}
              <Link
                href="/musica"
                onClick={() => definirExpandido(false)}
                className="flex h-8 w-8 items-center justify-center rounded-xl text-white/50 transition-colors hover:text-white hover:bg-white/10"
                aria-label="Abrir a sala de música"
                title="Abrir a sala de música"
              >
                <Music className="h-3.5 w-3.5" />
              </Link>

              {/* Minimizar */}
              <button
                onClick={alternarMinimizado}
                className="flex h-8 w-8 cursor-pointer items-center justify-center rounded-xl text-white/50 transition-colors hover:text-white hover:bg-white/10"
                aria-label="Recolher o player sem perder a fila"
                title="Recolher (a música continua)"
              >
                <ChevronDown className="h-4 w-4" />
              </button>

              {/* Fechar */}
              <button
                onClick={fechar}
                className="flex h-8 w-8 cursor-pointer items-center justify-center rounded-xl text-white/50 transition-colors hover:text-red-400 hover:bg-red-500/15"
                aria-label="Fechar o player e limpar a fila"
                title="Fechar (limpa a fila)"
              >
                <X className="h-3.5 w-3.5" />
              </button>
            </div>
          </div>
        )}
      </div>
    </div>
      )}
    </>
  );
}

function Botao({
  onClick,
  children,
  rotulo,
}: {
  onClick: () => void;
  children: React.ReactNode;
  rotulo: string;
}) {
  return (
    <button
      onClick={onClick}
      className="flex h-8 w-8 sm:h-9 sm:w-9 cursor-pointer items-center justify-center rounded-full text-white/75 transition-all hover:bg-white/12 hover:text-white active:scale-95"
      aria-label={rotulo}
    >
      {children}
    </button>
  );
}
