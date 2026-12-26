"use client";

import { memo, useEffect, useRef, useState, type ChangeEvent, type FormEvent } from "react";
import { formatarTempoAudio } from "@/components/chat/AudioMensagemPlayer";

export interface PayloadEnvioChat {
  tipo: "texto" | "audio" | "imagem";
  conteudo: string;
  midiaPreviewUrl: string | null;
  audioBlob: Blob | null;
  duracaoSegundos: number;
}

interface ChatComposerProps {
  conversaId: string;
  placeholderDestinatario: string;
  onEnviar: (payload: PayloadEnvioChat) => Promise<void>;
  onRegistrarAtividade: () => void;
}

/**
 * Compositor isolado do Chat (`React.memo`).
 * Mantém o estado de digitação, mídia e microfone totalmente isolados da
 * lista de mensagens e da barra lateral — zero re-renders na lista ao digitar,
 * com trava anti-duplo-clique integrada.
 */
export const ChatComposer = memo(function ChatComposer({
  conversaId,
  placeholderDestinatario,
  onEnviar,
  onRegistrarAtividade,
}: ChatComposerProps) {
  const [textoMensagem, setTextoMensagem] = useState("");
  const [enviando, setEnviando] = useState(false);
  const enviandoLockRef = useRef(false);

  // Áudio: gravação e prévia
  const [gravandoAudio, setGravandoAudio] = useState(false);
  const [tempoGravacao, setTempoGravacao] = useState(0);
  const [audioUrlPreview, setAudioUrlPreview] = useState<string | null>(null);
  const [previewTocando, setPreviewTocando] = useState(false);
  const [previewTempoAtual, setPreviewTempoAtual] = useState(0);
  const [erroMicrofone, setErroMicrofone] = useState<string | null>(null);

  const previewAudioRef = useRef<HTMLAudioElement | null>(null);
  const mediaRecorderRef = useRef<MediaRecorder | null>(null);
  const audioChunksRef = useRef<Blob[]>([]);
  const audioBlobRef = useRef<Blob | null>(null);
  const previewUrlCriadaRef = useRef<string | null>(null);
  const gravacaoTimerRef = useRef<ReturnType<typeof setInterval> | null>(null);

  // Imagem
  const [imagemPreview, setImagemPreview] = useState<string | null>(null);
  const fileInputRef = useRef<HTMLInputElement>(null);
  const audioFileInputRef = useRef<HTMLInputElement>(null);

  // Cleanup ao desmontar ou trocar de conversa
  useEffect(() => {
    return () => {
      if (gravacaoTimerRef.current) clearInterval(gravacaoTimerRef.current);
      if (mediaRecorderRef.current && mediaRecorderRef.current.state !== "inactive") {
        try {
          mediaRecorderRef.current.stop();
        } catch {}
      }
      if (previewUrlCriadaRef.current) {
        URL.revokeObjectURL(previewUrlCriadaRef.current);
        previewUrlCriadaRef.current = null;
      }
    };
  }, [conversaId]);

  const iniciarGravacaoAudio = async () => {
    setErroMicrofone(null);

    if (typeof window === "undefined" || !navigator?.mediaDevices?.getUserMedia) {
      setErroMicrofone("Gravação de áudio não suportada neste navegador ou ambiente inseguro (requer HTTPS).");
      return;
    }

    let stream: MediaStream | null = null;
    try {
      try {
        stream = await navigator.mediaDevices.getUserMedia({
          audio: {
            echoCancellation: true,
            noiseSuppression: true,
            autoGainControl: true,
            channelCount: 1,
            sampleRate: 24000,
          },
        });
      } catch {
        stream = await navigator.mediaDevices.getUserMedia({ audio: true });
      }

      const codecs = [
        "audio/webm;codecs=opus",
        "audio/webm",
        "audio/mp4",
        "audio/aac",
        "audio/ogg;codecs=opus",
        "",
      ];
      const mimeType =
        codecs.find((c) => !c || (typeof MediaRecorder !== "undefined" && MediaRecorder.isTypeSupported(c))) || "";

      let mediaRecorder: MediaRecorder;
      try {
        const options: MediaRecorderOptions = { audioBitsPerSecond: 28000 };
        if (mimeType) options.mimeType = mimeType;
        mediaRecorder = new MediaRecorder(stream, options);
      } catch {
        try {
          const options: MediaRecorderOptions = {};
          if (mimeType) options.mimeType = mimeType;
          mediaRecorder = new MediaRecorder(stream, options);
        } catch {
          mediaRecorder = new MediaRecorder(stream);
        }
      }

      mediaRecorderRef.current = mediaRecorder;
      audioChunksRef.current = [];

      mediaRecorder.ondataavailable = (e) => {
        if (e.data && e.data.size > 0) audioChunksRef.current.push(e.data);
      };

      mediaRecorder.onstop = () => {
        const rawMime = mediaRecorder.mimeType || mimeType || "audio/webm";
        const tipoBlob = rawMime.split(";")[0].trim() || "audio/webm";
        const audioBlob = new Blob(audioChunksRef.current, { type: tipoBlob });
        audioBlobRef.current = audioBlob;

        if (previewUrlCriadaRef.current) {
          URL.revokeObjectURL(previewUrlCriadaRef.current);
          previewUrlCriadaRef.current = null;
        }

        const objectUrl = URL.createObjectURL(audioBlob);
        previewUrlCriadaRef.current = objectUrl;
        setAudioUrlPreview(objectUrl);
        setPreviewTempoAtual(0);
        setPreviewTocando(false);

        if (stream) {
          stream.getTracks().forEach((track) => track.stop());
        }
      };

      mediaRecorder.start();
      setGravandoAudio(true);
      setTempoGravacao(0);

      if (gravacaoTimerRef.current) clearInterval(gravacaoTimerRef.current);
      gravacaoTimerRef.current = setInterval(() => {
        setTempoGravacao((prev) => prev + 1);
      }, 1000);
    } catch (err: any) {
      if (stream) stream.getTracks().forEach((track) => track.stop());
      let msg = "Permissão para microfone não concedida ou dispositivo indisponível.";
      if (err?.name === "NotAllowedError" || err?.name === "PermissionDeniedError") {
        msg = "O navegador bloqueou o acesso ao microfone. Libere o microfone nas permissões do site e tente novamente.";
      } else if (err?.name === "NotFoundError" || err?.name === "DevicesNotFoundError") {
        msg = "Nenhum microfone encontrado ou conectado ao seu dispositivo.";
      } else if (err?.name === "NotReadableError") {
        msg = "O microfone já está em uso por outro aplicativo.";
      }
      setErroMicrofone(msg);
    }
  };

  const pararGravacaoAudio = () => {
    if (gravacaoTimerRef.current) {
      clearInterval(gravacaoTimerRef.current);
      gravacaoTimerRef.current = null;
    }
    if (mediaRecorderRef.current && gravandoAudio) {
      try {
        if (mediaRecorderRef.current.state !== "inactive") {
          mediaRecorderRef.current.stop();
        }
      } catch {}
      setGravandoAudio(false);
    }
  };

  const togglePlayPreview = () => {
    if (!previewAudioRef.current) return;
    if (previewTocando) {
      previewAudioRef.current.pause();
      setPreviewTocando(false);
    } else {
      previewAudioRef.current
        .play()
        .then(() => setPreviewTocando(true))
        .catch(() => setPreviewTocando(false));
    }
  };

  const cancelarAudio = () => {
    if (previewAudioRef.current) previewAudioRef.current.pause();
    if (previewUrlCriadaRef.current) {
      URL.revokeObjectURL(previewUrlCriadaRef.current);
      previewUrlCriadaRef.current = null;
    }
    audioBlobRef.current = null;
    setPreviewTocando(false);
    setPreviewTempoAtual(0);
    setAudioUrlPreview(null);
    setTempoGravacao(0);
  };

  const handleSelecionarFoto = (e: ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (file) {
      if (file.size > 10 * 1024 * 1024) {
        alert("A imagem deve ter no máximo 10MB.");
        return;
      }
      const reader = new FileReader();
      reader.onload = (ev) => setImagemPreview(ev.target?.result as string);
      reader.readAsDataURL(file);
    }
    e.target.value = "";
  };

  const handleSelecionarAudioArquivo = (e: ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (file) {
      if (file.size > 20 * 1024 * 1024) {
        alert("O arquivo de áudio deve ter no máximo 20MB.");
        return;
      }
      if (previewUrlCriadaRef.current) {
        URL.revokeObjectURL(previewUrlCriadaRef.current);
        previewUrlCriadaRef.current = null;
      }
      audioBlobRef.current = file;
      const objectUrl = URL.createObjectURL(file);
      previewUrlCriadaRef.current = objectUrl;
      setAudioUrlPreview(objectUrl);
      setErroMicrofone(null);

      try {
        const tempAudio = new Audio(objectUrl);
        tempAudio.onloadedmetadata = () => {
          if (tempAudio.duration && !isNaN(tempAudio.duration)) {
            setTempoGravacao(Math.round(tempAudio.duration));
          } else {
            setTempoGravacao(1);
          }
        };
      } catch {
        setTempoGravacao(1);
      }
      e.target.value = "";
    }
  };

  const handleSubmit = async (e?: FormEvent) => {
    if (e) e.preventDefault();
    // Proteção estrita contra duplo-clique / disparo concorrente
    if (enviandoLockRef.current) return;

    const audioBlob = audioBlobRef.current;
    const currentAudioPreview = audioUrlPreview;
    const currentImagemPreview = imagemPreview;
    const currentTexto = textoMensagem.trim();

    const ehAudio = Boolean(currentAudioPreview || audioBlob);
    const ehImagem = !ehAudio && Boolean(currentImagemPreview);
    const ehTexto = !ehAudio && !ehImagem && Boolean(currentTexto);

    if (!ehAudio && !ehImagem && !ehTexto) return;

    const tipo: "audio" | "imagem" | "texto" = ehAudio ? "audio" : ehImagem ? "imagem" : "texto";
    const conteudo =
      tipo === "audio"
        ? "Mensagem de áudio"
        : tipo === "imagem"
        ? currentTexto || "Foto enviada"
        : currentTexto;

    const payload: PayloadEnvioChat = {
      tipo,
      conteudo,
      midiaPreviewUrl: currentAudioPreview || currentImagemPreview || null,
      audioBlob: audioBlob || null,
      duracaoSegundos: tempoGravacao || 1,
    };

    // Trava curta contra clique duplo + limpeza instantânea para UX fluida
    enviandoLockRef.current = true;
    setEnviando(true);
    setTextoMensagem("");
    if (previewAudioRef.current) previewAudioRef.current.pause();
    setPreviewTocando(false);
    setPreviewTempoAtual(0);
    setAudioUrlPreview(null);
    setImagemPreview(null);
    setTempoGravacao(0);
    audioBlobRef.current = null;
    // Transfere responsabilidade da ObjectURL para a mensagem otimista
    previewUrlCriadaRef.current = null;

    try {
      await onEnviar(payload);
    } finally {
      setTimeout(() => {
        enviandoLockRef.current = false;
        setEnviando(false);
      }, 180);
    }
  };

  return (
    <>
      {/* Previews de áudio */}
      {audioUrlPreview && (
        <div className="p-3 sm:p-3.5 bg-bat-bg-secondary border-t border-bat-border flex flex-col sm:flex-row items-stretch sm:items-center justify-between gap-3 shrink-0 animate-fade-in">
          <div className="flex items-center gap-3 min-w-0 flex-1">
            <audio
              ref={previewAudioRef}
              src={audioUrlPreview}
              onTimeUpdate={() => {
                if (previewAudioRef.current) {
                  setPreviewTempoAtual(previewAudioRef.current.currentTime);
                }
              }}
              onEnded={() => {
                setPreviewTocando(false);
                setPreviewTempoAtual(0);
              }}
              preload="metadata"
              className="hidden"
            />

            <button
              type="button"
              onClick={togglePlayPreview}
              className="w-9 h-9 sm:w-10 sm:h-10 rounded-full bg-bat-gold-400 text-black flex items-center justify-center shrink-0 font-bold shadow-md hover:scale-105 active:scale-95 transition-all cursor-pointer"
              title={previewTocando ? "Pausar" : "Reproduzir prévia"}
            >
              <span className="text-xs sm:text-sm pl-0.5">{previewTocando ? "⏸" : "▶"}</span>
            </button>

            <div className="flex-1 min-w-0">
              <div className="flex items-center justify-between text-[11px] mb-1">
                <span className="text-bat-text font-semibold flex items-center gap-1.5 truncate">
                  <span>🎤</span>
                  <span>Áudio gravado</span>
                </span>
                <span className="text-bat-gold-400 font-mono font-bold text-xs shrink-0 ml-2">
                  {formatarTempoAudio(previewTempoAtual)} / {formatarTempoAudio(tempoGravacao || 1)}
                </span>
              </div>

              <div
                onClick={(e) => {
                  const total = tempoGravacao || 1;
                  if (!previewAudioRef.current || total <= 0) return;
                  const rect = e.currentTarget.getBoundingClientRect();
                  const pos = Math.max(0, Math.min(1, (e.clientX - rect.left) / rect.width));
                  previewAudioRef.current.currentTime = pos * total;
                  setPreviewTempoAtual(previewAudioRef.current.currentTime);
                }}
                className="w-full bg-bat-bg-card h-2 sm:h-2.5 rounded-full overflow-hidden cursor-pointer border border-bat-border/80 relative"
              >
                <div
                  className="bg-bat-gold-400 h-full rounded-full transition-all duration-75"
                  style={{
                    width: `${Math.min(100, Math.max(0, (previewTempoAtual / (tempoGravacao || 1)) * 100))}%`,
                  }}
                />
              </div>
            </div>
          </div>

          <div className="flex items-center justify-end gap-2 shrink-0 pt-1 sm:pt-0">
            <button
              type="button"
              onClick={cancelarAudio}
              className="py-2 px-3 text-xs text-red-400 hover:text-red-300 hover:bg-red-500/10 rounded-xl transition-all cursor-pointer font-semibold border border-transparent hover:border-red-500/20"
            >
              🗑️ Descartar
            </button>
            <button
              type="button"
              disabled={enviando}
              onClick={() => handleSubmit()}
              className="btn-primary py-2 px-4 sm:px-5 text-xs font-bold flex items-center gap-1.5 shadow-lg active:scale-95 transition-all cursor-pointer disabled:opacity-50"
            >
              <span>{enviando ? "Enviando..." : "Enviar Áudio"}</span>
              <span>⚡</span>
            </button>
          </div>
        </div>
      )}

      {/* Preview de imagem */}
      {imagemPreview && (
        <div className="p-3 bg-bat-bg-secondary border-t border-bat-border flex items-center justify-between gap-3 shrink-0">
          <div className="flex items-center gap-3">
            <img
              src={imagemPreview}
              alt="Preview"
              className="w-14 h-14 rounded-xl object-cover border border-bat-border"
            />
            <span className="text-xs text-bat-text">Foto selecionada para envio</span>
          </div>
          <button
            type="button"
            onClick={() => setImagemPreview(null)}
            className="text-xs text-bat-error hover:underline cursor-pointer"
          >
            Remover
          </button>
        </div>
      )}

      {/* Aviso de microfone */}
      {erroMicrofone && (
        <div className="mx-3 sm:mx-4 mb-3 p-3.5 bg-bat-bg-secondary border-2 border-bat-gold-400/60 rounded-2xl shadow-2xl text-xs text-bat-text shrink-0">
          <div className="flex items-start justify-between gap-3">
            <div className="space-y-2">
              <h4 className="font-bold text-bat-gold-400 text-sm">🎙️ Permissão para Microfone</h4>
              <p className="text-bat-text-secondary text-xs leading-relaxed">{erroMicrofone}</p>
              <div className="flex flex-wrap items-center gap-2 pt-1">
                <button
                  type="button"
                  onClick={() => audioFileInputRef.current?.click()}
                  className="btn-primary py-2 px-3 text-xs font-bold flex items-center gap-1.5 cursor-pointer"
                >
                  <span>📁</span>
                  <span>Enviar Arquivo (.mp3, .m4a)</span>
                </button>
                <button
                  type="button"
                  onClick={() => {
                    setErroMicrofone(null);
                    iniciarGravacaoAudio();
                  }}
                  className="py-2 px-3 rounded-xl bg-bat-bg-card border border-bat-border hover:border-bat-gold-400/40 text-bat-text text-xs font-medium cursor-pointer"
                >
                  🔄 Tentar Novamente
                </button>
              </div>
            </div>
            <button
              type="button"
              onClick={() => setErroMicrofone(null)}
              className="text-bat-text-muted hover:text-white text-sm p-1 cursor-pointer"
              aria-label="Fechar aviso"
            >
              ✕
            </button>
          </div>
        </div>
      )}

      {/* Formulário principal */}
      <form
        onSubmit={handleSubmit}
        style={{ paddingBottom: "max(0.65rem, env(safe-area-inset-bottom))" }}
        className="p-2 sm:p-4 border-t border-bat-border bg-bat-bg-card/95 flex items-center gap-1.5 sm:gap-2 w-full max-w-full overflow-hidden shrink-0"
      >
        <input
          ref={fileInputRef}
          type="file"
          accept="image/png,image/jpeg,image/webp,image/gif"
          className="hidden"
          onChange={handleSelecionarFoto}
        />
        <input
          ref={audioFileInputRef}
          type="file"
          accept="audio/*,.mp3,.wav,.m4a,.ogg,.opus,.aac,.webm"
          className="hidden"
          onChange={handleSelecionarAudioArquivo}
        />

        <button
          type="button"
          onClick={() => fileInputRef.current?.click()}
          className="w-9 h-9 sm:w-10 sm:h-10 shrink-0 p-0 rounded-xl bg-bat-bg-primary border border-bat-border text-bat-text-muted hover:text-bat-gold-400 hover:border-bat-gold-400/40 transition-all flex items-center justify-center text-sm cursor-pointer"
          title="Enviar Foto"
        >
          📷
        </button>

        <button
          type="button"
          onClick={() => audioFileInputRef.current?.click()}
          className="w-9 h-9 sm:w-10 sm:h-10 shrink-0 p-0 rounded-xl bg-bat-bg-primary border border-bat-border text-bat-text-muted hover:text-bat-gold-400 hover:border-bat-gold-400/40 transition-all flex items-center justify-center text-sm cursor-pointer"
          title="Enviar Arquivo de Áudio (.mp3, .m4a)"
        >
          🎵
        </button>

        {gravandoAudio ? (
          <button
            type="button"
            onClick={pararGravacaoAudio}
            className="shrink-0 py-2 px-2.5 sm:px-4 rounded-xl bg-bat-error text-white text-xs font-bold animate-pulse flex items-center gap-1 cursor-pointer"
          >
            <span>⏹️</span>
            <span className="hidden sm:inline">Parar</span>
            <span>({tempoGravacao}s)</span>
          </button>
        ) : (
          <button
            type="button"
            onClick={iniciarGravacaoAudio}
            className="w-9 h-9 sm:w-10 sm:h-10 shrink-0 p-0 rounded-xl bg-bat-bg-primary border border-bat-border text-bat-text-muted hover:text-bat-gold-400 hover:border-bat-gold-400/40 transition-all flex items-center justify-center text-sm cursor-pointer"
            title="Gravar Áudio com Microfone"
          >
            🎤
          </button>
        )}

        <input
          type="text"
          placeholder={`Mensagem para ${placeholderDestinatario}...`}
          value={textoMensagem}
          onChange={(e) => {
            setTextoMensagem(e.target.value);
            onRegistrarAtividade();
          }}
          className="min-w-0 flex-1 bg-bat-bg-primary border border-bat-border focus:border-bat-gold-400/80 rounded-xl px-3.5 sm:px-4 py-2.5 sm:py-3 text-xs sm:text-sm text-bat-text placeholder:text-bat-text-muted focus:outline-none transition-all shadow-inner"
        />

        <button
          type="submit"
          disabled={enviando || (!textoMensagem.trim() && !imagemPreview && !audioUrlPreview)}
          className="btn-primary shrink-0 min-w-[42px] h-10 sm:h-11 sm:px-6 py-2 sm:py-3 text-xs sm:text-sm font-bold disabled:opacity-40 disabled:cursor-not-allowed flex items-center justify-center gap-1.5 shadow-lg active:scale-95 transition-all cursor-pointer"
          title="Enviar Mensagem"
        >
          <span className="hidden sm:inline">{enviando ? "..." : "Enviar"}</span>
          <span className="text-sm">⚡</span>
        </button>
      </form>
    </>
  );
});
