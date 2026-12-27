"use client";

import { memo, useEffect, useRef } from "react";
import { AudioMensagemPlayer } from "@/components/chat/AudioMensagemPlayer";

export interface MensagemChatItem {
  id: string;
  conversa_id: string;
  remetente_id: string;
  conteudo: string | null;
  tipo: "texto" | "audio" | "imagem";
  midia_url?: string | null;
  duracao_segundos?: number | null;
  enviado_em: string;
  lida?: boolean;
  remetente?: {
    id: string;
    apelido: string;
    avatar_url: string | null;
  };
  _otimista?: boolean;
  _erroEnvio?: boolean;
  _audioBlob?: Blob | null;
}

function formatarDataWhatsApp(dataIso: string): string {
  if (!dataIso) return "";
  const data = new Date(dataIso);
  const hoje = new Date();

  const inicioHoje = new Date(hoje.getFullYear(), hoje.getMonth(), hoje.getDate()).getTime();
  const inicioData = new Date(data.getFullYear(), data.getMonth(), data.getDate()).getTime();
  const diffDias = Math.round((inicioHoje - inicioData) / (1000 * 60 * 60 * 24));

  if (diffDias === 0) return "Hoje";
  if (diffDias === 1) return "Ontem";
  if (diffDias > 1 && diffDias < 7) {
    const dias = [
      "Domingo",
      "Segunda-feira",
      "Terça-feira",
      "Quarta-feira",
      "Quinta-feira",
      "Sexta-feira",
      "Sábado",
    ];
    return dias[data.getDay()];
  }

  return data.toLocaleDateString("pt-BR", {
    day: "2-digit",
    month: "2-digit",
    year: "numeric",
  });
}

function ehMesmoDia(d1Iso: string, d2Iso: string): boolean {
  if (!d1Iso || !d2Iso) return false;
  const d1 = new Date(d1Iso);
  const d2 = new Date(d2Iso);
  return (
    d1.getFullYear() === d2.getFullYear() &&
    d1.getMonth() === d2.getMonth() &&
    d1.getDate() === d2.getDate()
  );
}

interface ChatMessageListProps {
  mensagens: MensagemChatItem[];
  userId?: string;
  ehGrupo: boolean;
  nomeDestinatario: string;
  loadingMensagens: boolean;
  temMaisAntigas: boolean;
  carregandoAntigas: boolean;
  scrollTrigger: number;
  onCarregarAntigas: () => Promise<void>;
  onAbrirLightbox: (url: string) => void;
  onReenviar: (msg: MensagemChatItem) => void;
}

/**
 * Lista memoizada de mensagens do Chat.
 * Isolada do campo de digitação (`ChatComposer`) para evitar re-renderização
 * da lista inteira a cada caractere digitado.
 */
export const ChatMessageList = memo(function ChatMessageList({
  mensagens,
  userId,
  ehGrupo,
  nomeDestinatario,
  loadingMensagens,
  temMaisAntigas,
  carregandoAntigas,
  scrollTrigger,
  onCarregarAntigas,
  onAbrirLightbox,
  onReenviar,
}: ChatMessageListProps) {
  const containerRef = useRef<HTMLDivElement | null>(null);
  const endRef = useRef<HTMLDivElement | null>(null);
  const preservandoScrollRef = useRef<{ scrollHeight: number; scrollTop: number } | null>(null);
  const ultimaMsgIdRef = useRef<string | null>(null);

  // Restaura a posição de scroll após carregar mensagens mais antigas
  useEffect(() => {
    if (preservandoScrollRef.current && containerRef.current) {
      const { scrollHeight: prevHeight, scrollTop: prevTop } = preservandoScrollRef.current;
      const novaAltura = containerRef.current.scrollHeight;
      containerRef.current.scrollTop = prevTop + (novaAltura - prevHeight);
      preservandoScrollRef.current = null;
      return;
    }

    const ultimaId = mensagens[mensagens.length - 1]?.id ?? null;
    if (!ultimaId || ultimaId === ultimaMsgIdRef.current) return;
    ultimaMsgIdRef.current = ultimaId;

    const el = containerRef.current;
    if (!el) return;
    const distanciaDoFundo = el.scrollHeight - el.scrollTop - el.clientHeight;
    // Só rola suavemente dentro do próprio container (nunca rola a janela externa/WebView)
    if (distanciaDoFundo < 220 || el.scrollTop === 0) {
      el.scrollTo({ top: el.scrollHeight, behavior: "smooth" });
    }
  }, [mensagens]);

  // Força scroll ao fundo quando o usuário troca de conversa ou envia uma mensagem
  useEffect(() => {
    if (scrollTrigger > 0 && containerRef.current) {
      containerRef.current.scrollTo({
        top: containerRef.current.scrollHeight,
        behavior: "smooth",
      });
    }
  }, [scrollTrigger]);

  const handleCarregarAntigas = async () => {
    if (carregandoAntigas || !temMaisAntigas) return;
    if (containerRef.current) {
      preservandoScrollRef.current = {
        scrollHeight: containerRef.current.scrollHeight,
        scrollTop: containerRef.current.scrollTop,
      };
    }
    await onCarregarAntigas();
  };

  return (
    <div
      ref={containerRef}
      className="flex-1 min-h-0 p-3 sm:p-5 overflow-y-auto space-y-4 max-w-full"
    >
      {loadingMensagens ? (
        <div className="p-8 text-center text-bat-text-muted text-xs">
          Carregando mensagens...
        </div>
      ) : mensagens.length === 0 ? (
        <div className="p-12 text-center text-bat-text-muted text-xs">
          <span className="text-3xl block mb-2">💬</span>
          Envie a primeira mensagem, foto ou áudio para {nomeDestinatario}!
        </div>
      ) : (
        <>
          {temMaisAntigas && (
            <div className="flex justify-center pb-2">
              <button
                type="button"
                onClick={handleCarregarAntigas}
                disabled={carregandoAntigas}
                className="rounded-full border border-bat-border bg-bat-bg-card px-4 py-1.5 text-[11px] font-semibold text-bat-text-secondary hover:border-bat-gold-400/50 hover:text-bat-gold-400 transition-colors cursor-pointer disabled:opacity-50"
              >
                {carregandoAntigas
                  ? "Carregando mensagens anteriores..."
                  : "↑ Carregar mensagens anteriores"}
              </button>
            </div>
          )}

          {mensagens.map((msg, index) => {
            const souEu = msg.remetente_id === userId;
            const msgAnterior = index > 0 ? mensagens[index - 1] : null;
            const mudouDia = !msgAnterior || !ehMesmoDia(msgAnterior.enviado_em, msg.enviado_em);

            return (
              <div key={msg.id} className="w-full">
                {mudouDia && (
                  <div className="flex justify-center my-4 sticky top-1 z-10 select-none">
                    <span className="text-[11px] font-semibold tracking-wide text-bat-text-muted bg-bat-bg-card/95 border border-bat-border/70 px-3.5 py-1 rounded-full shadow-md backdrop-blur-md">
                      {formatarDataWhatsApp(msg.enviado_em)}
                    </span>
                  </div>
                )}

                <div className={`flex flex-col my-1.5 ${souEu ? "items-end" : "items-start"}`}>
                  <div className="flex items-end gap-2 max-w-[88%] sm:max-w-[78%]">
                    {!souEu && (
                      <div className="w-7 h-7 rounded-lg bg-bat-bg-tertiary border border-bat-border flex items-center justify-center text-xs font-bold text-bat-gold-400 flex-shrink-0 overflow-hidden mb-0.5">
                        {msg.remetente?.avatar_url ? (
                          <img
                            src={msg.remetente.avatar_url}
                            alt=""
                            loading="lazy"
                            className="w-full h-full object-cover"
                          />
                        ) : (
                          msg.remetente?.apelido?.[0]?.toUpperCase() || "S"
                        )}
                      </div>
                    )}

                    <div
                      className={`px-4 py-2.5 rounded-2xl text-xs sm:text-sm leading-relaxed max-w-full shadow-md transition-all ${
                        souEu
                          ? "bg-gradient-to-br from-bat-gold-400 via-bat-gold-400 to-amber-400 text-black font-medium rounded-br-xs shadow-bat-gold-400/15"
                          : "bg-bat-bg-card/95 border border-bat-border/80 text-bat-text rounded-bl-xs shadow-black/20"
                      }`}
                    >
                      {!souEu && ehGrupo && (
                        <p className="text-[10px] font-bold text-bat-gold-400 mb-1">
                          {msg.remetente?.apelido || "Soldado"}
                        </p>
                      )}

                      {msg.tipo === "texto" && (
                        <p className="whitespace-pre-wrap break-words">{msg.conteudo}</p>
                      )}

                      {msg.tipo === "audio" && msg.midia_url && (
                        <AudioMensagemPlayer
                          src={msg.midia_url}
                          duracao={msg.duracao_segundos}
                          souEu={souEu}
                        />
                      )}

                      {msg.tipo === "imagem" && msg.midia_url && (
                        <div className="space-y-1.5">
                          <img
                            src={msg.midia_url}
                            alt="Foto anexada"
                            loading="lazy"
                            decoding="async"
                            onClick={() => onAbrirLightbox(msg.midia_url || "")}
                            className="max-h-60 rounded-xl object-cover cursor-zoom-in hover:opacity-95 transition-opacity"
                          />
                          {msg.conteudo && msg.conteudo !== "Foto enviada" && (
                            <p className="mt-1 whitespace-pre-wrap break-words">{msg.conteudo}</p>
                          )}
                        </div>
                      )}

                      <div
                        className={`flex items-center justify-end gap-1.5 mt-1 text-[10px] font-mono select-none ${
                          souEu ? "text-black/70 font-semibold" : "text-bat-text-muted"
                        }`}
                      >
                        <span>
                          {new Date(msg.enviado_em).toLocaleTimeString("pt-BR", {
                            hour: "2-digit",
                            minute: "2-digit",
                          })}
                        </span>
                        {souEu && (
                          <>
                            {msg._otimista ? (
                              <span className="inline-block w-2.5 h-2.5 rounded-full border border-black/40 border-t-transparent animate-spin ml-0.5" />
                            ) : msg._erroEnvio ? (
                              <button
                                type="button"
                                onClick={() => onReenviar(msg)}
                                className="inline-flex items-center gap-1 rounded bg-red-900/25 px-1.5 py-0.5 text-[10px] font-bold text-red-900 hover:bg-red-900/40 cursor-pointer"
                                title="Clique para tentar reenviar"
                              >
                                ⚠️ Reenviar
                              </button>
                            ) : (
                              <span
                                className={`font-black ml-0.5 text-xs ${msg.lida ? "text-black drop-shadow-xs" : "text-black/50"}`}
                                title={msg.lida ? "Lida pelo destinatário" : "Entregue"}
                              >
                                {msg.lida ? "✓✓" : "✓"}
                              </span>
                            )}
                          </>
                        )}
                      </div>
                    </div>
                  </div>
                </div>
              </div>
            );
          })}
        </>
      )}
      <div ref={endRef} />
    </div>
  );
});
