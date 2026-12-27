"use client";

import { useState, useEffect, useRef, useCallback, useMemo } from "react";
import Link from "next/link";
import { fetchWithAuth, useAuthStore } from "@/stores/auth-store";
import { AdicionarAmigoModal } from "@/components/AdicionarAmigoModal";
import { uploadAudioChat } from "@/lib/upload-audio";
import { NovoGrupoModal } from "@/components/chat/NovoGrupoModal";
import {
  ChatMessageList,
  type MensagemChatItem,
} from "@/components/chat/ChatMessageList";
import {
  ChatComposer,
  type PayloadEnvioChat,
} from "@/components/chat/ChatComposer";
import { Skeleton } from "@/components/Skeleton";

interface Conversa {
  id: string;
  tipo?: "direta" | "grupo";
  amizade_id?: string;
  user_1_id?: string;
  user_2_id?: string;
  nome_grupo?: string;
  atualizado_em: string;
  outro_usuario: {
    id: string;
    nome: string;
    apelido: string;
    avatar_url: string | null;
    nivel_atual: number;
    ultimo_login_em: string | null;
    concurso: string | null;
  } | null;
  ultima_mensagem?: string;
  nao_lidas: number;
}

function recemVisto(iso: string | null): boolean {
  if (!iso) return false;
  return Date.now() - new Date(iso).getTime() < 10 * 60 * 1000;
}

function textoPresenca(iso: string | null): string {
  if (!iso) return "Sem registro de acesso";
  const minutos = Math.floor((Date.now() - new Date(iso).getTime()) / 60000);
  if (minutos < 10) return "Por perto agora";
  if (minutos < 60) return `Visto há ${minutos} min`;
  const horas = Math.floor(minutos / 60);
  if (horas < 24) return `Visto há ${horas}h`;
  const dias = Math.floor(horas / 24);
  if (dias === 1) return "Visto ontem";
  if (dias < 30) return `Visto há ${dias} dias`;
  return "Sem entrar há mais de um mês";
}

function formatarPreviaMensagem(msg?: string): string {
  if (!msg) return "Inicie a conversa...";
  if (msg.startsWith("aes256gcm$") || msg.startsWith("aes256")) {
    return "💬 Mensagem de texto";
  }
  return msg;
}

const LIMITE_PAGINA_MENSAGENS = 40;

export default function ChatPage() {
  const user = useAuthStore((s) => s.user);
  const [conversas, setConversas] = useState<Conversa[]>([]);
  const [conversaAtivaId, setConversaAtivaId] = useState<string>("");
  const conversaAtivaIdRef = useRef(conversaAtivaId);
  useEffect(() => {
    conversaAtivaIdRef.current = conversaAtivaId;
  }, [conversaAtivaId]);

  const [verConversaNoCelular, setVerConversaNoCelular] = useState(false);
  const [mensagens, setMensagens] = useState<MensagemChatItem[]>([]);
  const [temMaisAntigas, setTemMaisAntigas] = useState(false);
  const [cursorAntigas, setCursorAntigas] = useState<string | null>(null);
  const [carregandoAntigas, setCarregandoAntigas] = useState(false);
  const [scrollTrigger, setScrollTrigger] = useState(0);

  const [buscaUsuario, setBuscaUsuario] = useState("");
  const [visible, setVisible] = useState(false);
  const [loadingConversas, setLoadingConversas] = useState(true);
  const [loadingMensagens, setLoadingMensagens] = useState(false);
  const [modalAmigoAberto, setModalAmigoAberto] = useState(false);
  const [modalGrupoAberto, setModalGrupoAberto] = useState(false);
  const [amigosParaGrupo, setAmigosParaGrupo] = useState<
    { id: string; apelido: string; selecionado: boolean }[]
  >([]);
  const [criandoGrupo, setCriandoGrupo] = useState(false);
  const [lightboxUrl, setLightboxUrl] = useState<string | null>(null);

  // Controle de requisições e cancelamento ao desmontar/trocar de conversa
  const pollingEmCursoRef = useRef(false);
  const abortMensagensRef = useRef<AbortController | null>(null);
  const abortConversasRef = useRef<AbortController | null>(null);

  const carregarConversas = useCallback(async (silencioso = false) => {
    if (!silencioso) setLoadingConversas(true);
    abortConversasRef.current?.abort();
    const controller = new AbortController();
    abortConversasRef.current = controller;

    try {
      const res = await fetchWithAuth("/api/chat/conversas", {
        signal: controller.signal,
      });
      if (res.ok && !controller.signal.aborted) {
        const json = await res.json();
        if (json.success && Array.isArray(json.data)) {
          const lista: Conversa[] = json.data;
          setConversas(lista);

          const urlParams =
            typeof window !== "undefined"
              ? new URLSearchParams(window.location.search)
              : null;
          const amigoTarget = urlParams?.get("amigo");

          if (amigoTarget) {
            const existente = lista.find((c) => c.outro_usuario?.id === amigoTarget);
            if (existente) {
              setConversaAtivaId(existente.id);
              setVerConversaNoCelular(true);
            } else {
              try {
                const cRes = await fetchWithAuth("/api/chat/conversas", {
                  method: "POST",
                  headers: { "Content-Type": "application/json" },
                  body: JSON.stringify({ target_user_id: amigoTarget }),
                  signal: controller.signal,
                });
                if (cRes.ok && !controller.signal.aborted) {
                  const cJson = await cRes.json();
                  if (cJson.success && cJson.data) {
                    const recRes = await fetchWithAuth("/api/chat/conversas", {
                      signal: controller.signal,
                    });
                    if (recRes.ok && !controller.signal.aborted) {
                      const recJson = await recRes.json();
                      if (recJson.success && Array.isArray(recJson.data)) {
                        setConversas(recJson.data);
                      }
                    }
                    conversaAtivaIdRef.current = cJson.data.id;
                    setConversaAtivaId(cJson.data.id);
                    setVerConversaNoCelular(true);
                  }
                }
              } catch {}
            }
          } else if (
            lista.length > 0 &&
            !conversaAtivaIdRef.current &&
            typeof window !== "undefined" &&
            window.innerWidth >= 1024
          ) {
            setConversaAtivaId(lista[0].id);
          }
        }
      }
    } catch (e: any) {
      if (e?.name !== "AbortError") {
        console.warn("Erro ao carregar conversas:", e);
      }
    } finally {
      if (!silencioso && !controller.signal.aborted) setLoadingConversas(false);
    }
  }, []);

  // Carrega a janela mais recente da conversa (40 mensagens) com suporte a
  // mesclagem sem apagar mensagens antigas já carregadas pelo usuário.
  const carregarMensagens = useCallback(async (convId: string, silencioso = false) => {
    if (!convId) return;

    // Polling silencioso não empilha sobre outro polling em curso;
    // troca explícita de conversa (silencioso === false) sempre tem prioridade e aborta a anterior.
    if (silencioso && pollingEmCursoRef.current) return;
    pollingEmCursoRef.current = true;

    if (!silencioso) {
      setLoadingMensagens(true);
      setTemMaisAntigas(false);
      setCursorAntigas(null);
    }

    abortMensagensRef.current?.abort();
    const controller = new AbortController();
    abortMensagensRef.current = controller;

    try {
      const res = await fetchWithAuth(
        `/api/chat/mensagens?conversa_id=${convId}&limite=${LIMITE_PAGINA_MENSAGENS}`,
        { signal: controller.signal }
      );
      if (res.ok && !controller.signal.aborted && conversaAtivaIdRef.current === convId) {
        const json = await res.json();
        if (json.success && Array.isArray(json.data)) {
          const novasDoServidor: MensagemChatItem[] = json.data;

          if (!silencioso) {
            setTemMaisAntigas(Boolean(json.paginacao?.tem_mais));
            setCursorAntigas(json.paginacao?.proximo_cursor ?? null);
          }

          setMensagens((atuais) => {
            if (!silencioso) {
              return novasDoServidor;
            }

            // No polling silencioso, preserva tanto mensagens antigas paginadas
            // quanto mensagens otimistas/com erro pendentes.
            const otimistas = atuais.filter((m) => m._otimista || m._erroEnvio);
            const serverIds = new Set(novasDoServidor.map((m) => m.id));
            const primeiraServidorTs = novasDoServidor[0]
              ? new Date(novasDoServidor[0].enviado_em).getTime()
              : Infinity;

            const antigasPreservadas = atuais.filter(
              (m) =>
                !m._otimista &&
                !m._erroEnvio &&
                !serverIds.has(m.id) &&
                new Date(m.enviado_em).getTime() < primeiraServidorTs
            );

            const pendentes = otimistas.filter((otimista) => {
              if (serverIds.has(otimista.id)) return false;
              const jaChegou = novasDoServidor.some((servidor) => {
                if (servidor.remetente?.id !== otimista.remetente?.id) return false;
                if (servidor.tipo !== otimista.tipo) return false;
                const diffTempo = Math.abs(
                  new Date(servidor.enviado_em).getTime() -
                    new Date(otimista.enviado_em).getTime()
                );
                if (diffTempo > 60000) return false;
                if (otimista.tipo === "texto") return servidor.conteudo === otimista.conteudo;
                return (
                  servidor.midia_url === otimista.midia_url ||
                  (diffTempo < 30000 && servidor.conteudo === otimista.conteudo)
                );
              });
              return !jaChegou;
            });

            const combinado = [...antigasPreservadas, ...novasDoServidor, ...pendentes];

            // Evita re-render quando nada mudou
            if (
              combinado.length === atuais.length &&
              combinado[combinado.length - 1]?.id === atuais[atuais.length - 1]?.id &&
              combinado[combinado.length - 1]?.lida === atuais[atuais.length - 1]?.lida
            ) {
              return atuais;
            }
            return combinado;
          });

          if (!silencioso) {
            setScrollTrigger((n) => n + 1);
          }
        }
      }
    } catch (e: any) {
      if (e?.name !== "AbortError") {
        console.warn("Erro ao carregar mensagens:", e);
      }
    } finally {
      if (abortMensagensRef.current === controller) {
        pollingEmCursoRef.current = false;
        setLoadingMensagens(false);
      }
    }
  }, []);

  // Paginação reversa: carrega lote anterior de mensagens ao clicar no botão do topo
  const carregarMensagensAntigas = useCallback(async () => {
    const convId = conversaAtivaIdRef.current;
    if (!convId || !cursorAntigas || carregandoAntigas) return;

    setCarregandoAntigas(true);
    try {
      const res = await fetchWithAuth(
        `/api/chat/mensagens?conversa_id=${convId}&limite=${LIMITE_PAGINA_MENSAGENS}&antes_de=${encodeURIComponent(
          cursorAntigas
        )}`
      );
      if (res.ok && conversaAtivaIdRef.current === convId) {
        const json = await res.json();
        if (json.success && Array.isArray(json.data)) {
          const loteAntigo: MensagemChatItem[] = json.data;
          setTemMaisAntigas(Boolean(json.paginacao?.tem_mais));
          setCursorAntigas(json.paginacao?.proximo_cursor ?? null);

          if (loteAntigo.length > 0) {
            setMensagens((atuais) => {
              const existentes = new Set(atuais.map((m) => m.id));
              const novasUnicas = loteAntigo.filter((m) => !existentes.has(m.id));
              return [...novasUnicas, ...atuais];
            });
          }
        }
      }
    } catch (e) {
      console.warn("Erro ao carregar mensagens anteriores:", e);
    } finally {
      setCarregandoAntigas(false);
    }
  }, [cursorAntigas, carregandoAntigas]);

  // Controle de atividade para polling adaptativo
  const ultimaAtividadeRef = useRef(Date.now());
  const registrarAtividade = useCallback(() => {
    ultimaAtividadeRef.current = Date.now();
  }, []);

  useEffect(() => {
    const onInteracao = () => {
      ultimaAtividadeRef.current = Date.now();
    };
    window.addEventListener("keydown", onInteracao, { passive: true });
    window.addEventListener("touchstart", onInteracao, { passive: true });
    return () => {
      window.removeEventListener("keydown", onInteracao);
      window.removeEventListener("touchstart", onInteracao);
    };
  }, []);

  useEffect(() => {
    setVisible(true);
    carregarConversas();
    return () => {
      abortConversasRef.current?.abort();
      abortMensagensRef.current?.abort();
    };
  }, [carregarConversas]);

  useEffect(() => {
    if (!conversaAtivaId) return;

    carregarMensagens(conversaAtivaId, false);

    let timeoutId: ReturnType<typeof setTimeout>;
    let ativo = true;

    const executarLoop = () => {
      if (!ativo) return;
      if (typeof document !== "undefined" && document.visibilityState === "visible") {
        const ocioso = Date.now() - ultimaAtividadeRef.current > 35000;
        const proximoIntervalo = ocioso ? 15000 : 5000;
        carregarMensagens(conversaAtivaId, true);
        timeoutId = setTimeout(executarLoop, proximoIntervalo);
      } else {
        timeoutId = setTimeout(executarLoop, 35000);
      }
    };

    timeoutId = setTimeout(executarLoop, 5000);

    const onVisibilidade = () => {
      if (document.visibilityState === "visible") {
        ultimaAtividadeRef.current = Date.now();
        carregarMensagens(conversaAtivaId, true);
        carregarConversas(true);
      }
    };

    document.addEventListener("visibilitychange", onVisibilidade);

    return () => {
      ativo = false;
      clearTimeout(timeoutId);
      document.removeEventListener("visibilitychange", onVisibilidade);
      abortMensagensRef.current?.abort();
    };
  }, [conversaAtivaId, carregarMensagens, carregarConversas]);

  useEffect(() => {
    const timer = setInterval(() => {
      if (document.visibilityState === "visible") carregarConversas(true);
    }, 30000);
    return () => clearInterval(timer);
  }, [carregarConversas]);

  const conversaAtiva = useMemo(
    () => conversas.find((c) => c.id === conversaAtivaId),
    [conversas, conversaAtivaId]
  );

  // Envio otimista + upload em segundo plano + tratamento de erro
  const enviarParaServidor = useCallback(
    async (
      convId: string,
      tempId: string,
      tipoMsg: "texto" | "audio" | "imagem",
      conteudoMsg: string,
      midiaPreviewUrl: string | null,
      audioBlob: Blob | null,
      duracaoMsg: number
    ) => {
      try {
        let finalMidiaUrl = midiaPreviewUrl;
        let finalDuracao = duracaoMsg;

        if (tipoMsg === "audio" && audioBlob) {
          const uploadRes = await uploadAudioChat(audioBlob, fetchWithAuth, duracaoMsg);
          finalMidiaUrl = uploadRes.publicUrl;
          if (uploadRes.duracao > 0) finalDuracao = uploadRes.duracao;
        }

        const res = await fetchWithAuth("/api/chat/mensagens", {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({
            conversa_id: convId,
            tipo: tipoMsg,
            conteudo: conteudoMsg,
            midia_url: finalMidiaUrl,
            duracao_segundos: finalDuracao,
          }),
        });

        if (res.ok) {
          const json = await res.json();
          if (json.success && json.data) {
            if (midiaPreviewUrl?.startsWith("blob:")) {
              URL.revokeObjectURL(midiaPreviewUrl);
            }
            setMensagens((prev) => {
              const existeTemp = prev.some((m) => m.id === tempId);
              if (existeTemp) {
                return prev.map((m) => (m.id === tempId ? json.data : m));
              }
              if (!prev.some((m) => m.id === json.data.id)) {
                return [...prev, json.data];
              }
              return prev;
            });
            return;
          }
          throw new Error(json?.error || "Erro ao salvar mensagem.");
        }

        const errJson = await res.json().catch(() => ({}));
        throw new Error(errJson?.error || "Falha ao enviar mensagem.");
      } catch (err) {
        console.error("Erro ao enviar mensagem:", err);
        setMensagens((prev) =>
          prev.map((m) =>
            m.id === tempId ? { ...m, _otimista: false, _erroEnvio: true } : m
          )
        );
      }
    },
    []
  );

  const handleEnviarMensagem = useCallback(
    async (payload: PayloadEnvioChat) => {
      const convId = conversaAtivaIdRef.current;
      if (!convId) return;

      const tempId = `temp-${Date.now()}-${Math.random().toString(36).slice(2, 6)}`;
      const msgOtimista: MensagemChatItem = {
        id: tempId,
        conversa_id: convId,
        remetente_id: user?.id || "",
        conteudo: payload.conteudo,
        tipo: payload.tipo,
        midia_url: payload.midiaPreviewUrl,
        duracao_segundos: payload.duracaoSegundos,
        enviado_em: new Date().toISOString(),
        remetente: {
          id: user?.id || "",
          apelido: user?.apelido || "Você",
          avatar_url: user?.avatar_url || null,
        },
        _otimista: true,
        _audioBlob: payload.audioBlob,
      };

      setMensagens((prev) => [...prev, msgOtimista]);
      setScrollTrigger((n) => n + 1);

      setConversas((prev) =>
        prev.map((c) =>
          c.id === convId
            ? {
                ...c,
                ultima_mensagem:
                  payload.tipo === "audio"
                    ? "🎤 Áudio"
                    : payload.tipo === "imagem"
                    ? "📷 Foto"
                    : payload.conteudo,
              }
            : c
        )
      );

      await enviarParaServidor(
        convId,
        tempId,
        payload.tipo,
        payload.conteudo,
        payload.midiaPreviewUrl,
        payload.audioBlob,
        payload.duracaoSegundos
      );
    },
    [user?.id, user?.apelido, user?.avatar_url, enviarParaServidor]
  );

  const handleReenviarMensagem = useCallback(
    (msg: MensagemChatItem) => {
      setMensagens((prev) =>
        prev.map((m) =>
          m.id === msg.id ? { ...m, _otimista: true, _erroEnvio: false } : m
        )
      );
      enviarParaServidor(
        msg.conversa_id,
        msg.id,
        msg.tipo,
        msg.conteudo || "",
        msg.midia_url || null,
        msg._audioBlob || null,
        msg.duracao_segundos || 1
      );
    },
    [enviarParaServidor]
  );

  const handleAbrirLightbox = useCallback((url: string) => {
    if (url) setLightboxUrl(url);
  }, []);

  const conversasFiltradas = useMemo(() => {
    const termo = buscaUsuario.toLowerCase();
    if (!termo) return conversas;
    return conversas.filter((c) => {
      if (c.tipo === "grupo") {
        return (c.nome_grupo || "").toLowerCase().includes(termo);
      }
      return (
        (c.outro_usuario?.apelido || "").toLowerCase().includes(termo) ||
        (c.outro_usuario?.nome || "").toLowerCase().includes(termo)
      );
    });
  }, [conversas, buscaUsuario]);

  const abrirModalGrupo = async () => {
    setCriandoGrupo(false);
    try {
      const res = await fetchWithAuth("/api/usuarios/me/amigos");
      const json = await res.json();
      if (json.success && json.data) {
        const rawList = Array.isArray(json.data) ? json.data : json.data.amigos || [];
        const amigos = rawList
          .map((a: any) => {
            const u = a.usuario || a.amigo || a;
            const usuarioObj = Array.isArray(u) ? u[0] : u;
            return {
              id: usuarioObj?.id,
              apelido: usuarioObj?.apelido || usuarioObj?.nome || "Soldado",
              selecionado: false,
            };
          })
          .filter((a: any) => Boolean(a.id));
        setAmigosParaGrupo(amigos);
      }
    } catch {}
    setModalGrupoAberto(true);
  };

  const criarGrupo = async (nome: string) => {
    const selecionados = amigosParaGrupo.filter((a) => a.selecionado).map((a) => a.id);
    if (selecionados.length === 0) {
      alert("Selecione pelo menos 1 amigo para o grupo!");
      return;
    }
    setCriandoGrupo(true);
    try {
      const res = await fetchWithAuth("/api/chat/grupos", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ nome, participante_ids: selecionados }),
      });
      const json = await res.json();
      if (json.success) {
        setModalGrupoAberto(false);
        await carregarConversas();
        if (json.data?.conversa_id) {
          setConversaAtivaId(json.data.conversa_id);
          setVerConversaNoCelular(true);
        }
      } else {
        alert(json.error || "Erro ao criar grupo");
      }
    } catch {
      alert("Erro de conexão ao criar grupo");
    } finally {
      setCriandoGrupo(false);
    }
  };

  const nomeDestinatarioAtivo =
    conversaAtiva?.tipo === "grupo"
      ? conversaAtiva.nome_grupo || "grupo"
      : conversaAtiva?.outro_usuario?.apelido || "amigo";

  return (
    <div
      className={`space-y-6 transition-all duration-500 ${
        visible ? "opacity-100 translate-y-0" : "opacity-0 translate-y-4"
      }`}
    >
      <AdicionarAmigoModal
        isOpen={modalAmigoAberto}
        onClose={() => setModalAmigoAberto(false)}
        onSuccess={() => carregarConversas()}
      />

      <NovoGrupoModal
        aberto={modalGrupoAberto}
        onClose={() => setModalGrupoAberto(false)}
        amigos={amigosParaGrupo}
        onToggleAmigo={(id) => {
          setAmigosParaGrupo((prev) =>
            prev.map((a) => (a.id === id ? { ...a, selecionado: !a.selecionado } : a))
          );
        }}
        onCriarGrupo={criarGrupo}
        criando={criandoGrupo}
      />

      {lightboxUrl && (
        <div
          className="fixed inset-0 z-50 bg-black/90 flex items-center justify-center p-4 cursor-zoom-out animate-in fade-in"
          onClick={() => setLightboxUrl(null)}
        >
          <img
            src={lightboxUrl}
            alt="Foto expandida"
            className="max-w-full max-h-[90vh] rounded-2xl object-contain shadow-2xl"
          />
        </div>
      )}

      {/* Cabeçalho */}
      <div
        className={`flex flex-col sm:flex-row sm:items-center justify-between gap-4 ${
          verConversaNoCelular ? "hidden lg:flex" : "flex"
        }`}
      >
        <div className="flex items-center gap-3">
          <Link
            href="/dashboard"
            className="flex items-center justify-center w-9 h-9 rounded-xl bg-bat-bg-secondary border border-bat-border hover:border-[#F5C518]/40 hover:text-[#F5C518] text-bat-text-muted transition-all no-underline text-lg"
            title="Voltar para a Dashboard"
          >
            ←
          </Link>
          <h1 className="heading text-2xl sm:text-3xl text-bat-text">Chat</h1>
        </div>

        <div className="flex gap-2 self-start sm:self-auto">
          <button
            onClick={abrirModalGrupo}
            className="py-2.5 px-4 text-xs font-bold flex items-center gap-2 cursor-pointer shadow-lg rounded-xl bg-bat-bg-secondary border border-bat-border hover:border-bat-gold-400/40 text-bat-text transition-all"
          >
            <span>⚔️</span>
            <span>+ Novo Grupo</span>
          </button>
          <button
            onClick={() => setModalAmigoAberto(true)}
            className="btn-primary py-2.5 px-4 text-xs font-bold flex items-center gap-2 cursor-pointer shadow-lg"
          >
            <span>👥</span>
            <span>+ Adicionar Amigo</span>
          </button>
        </div>
      </div>

      {/* Painel do Chat */}
      <div
        className={`bg-bat-bg-card border border-bat-border rounded-2xl overflow-hidden grid grid-cols-1 grid-rows-1 lg:grid-cols-12 shadow-2xl w-full max-w-full ${
          verConversaNoCelular
            ? "h-[calc(100dvh-10.5rem)] lg:h-[750px] lg:min-h-[600px]"
            : "min-h-[540px] lg:h-[750px]"
        }`}
      >
        {/* Coluna Esquerda: Lista de Conversas */}
        <div
          className={`lg:col-span-4 border-r border-bat-border flex-col bg-bat-bg-card/70 w-full max-w-full overflow-hidden ${
            verConversaNoCelular ? "hidden lg:flex" : "flex"
          }`}
        >
          <div className="p-4 border-b border-bat-border/50">
            <div className="relative">
              <input
                type="text"
                placeholder="Buscar amigo por apelido..."
                value={buscaUsuario}
                onChange={(e) => setBuscaUsuario(e.target.value)}
                className="w-full bg-bat-bg-primary border border-bat-border rounded-xl px-4 py-2.5 text-xs text-bat-text placeholder:text-bat-text-muted focus:border-bat-gold-400/60 focus:outline-none transition-all"
              />
              <span className="absolute right-3 top-2.5 text-xs text-bat-text-muted">🔍</span>
            </div>
          </div>

          <div className="flex-1 overflow-y-auto divide-y divide-bat-border/30">
            {loadingConversas ? (
              <div className="p-3 space-y-2">
                {[1, 2, 3, 4, 5].map((n) => (
                  <div
                    key={n}
                    className="flex items-center gap-3 p-3 rounded-xl bg-bat-bg-secondary/30"
                  >
                    <Skeleton variant="circular" width={40} height={40} />
                    <div className="flex-1 space-y-2">
                      <Skeleton variant="text" width="65%" height={14} />
                      <Skeleton variant="text" width="40%" height={10} />
                    </div>
                  </div>
                ))}
              </div>
            ) : conversasFiltradas.length === 0 ? (
              <div className="p-8 text-center text-bat-text-muted text-xs">
                <span className="text-3xl block mb-3">👥</span>
                <p className="font-bold text-bat-text mb-1">Nenhuma conversa ainda</p>
                <p className="mb-4">
                  O chat é desbloqueado exclusivamente entre amigos confirmados.
                </p>
                <button
                  onClick={() => setModalAmigoAberto(true)}
                  className="btn-primary inline-block py-2.5 px-5 text-xs font-bold cursor-pointer"
                >
                  + Conectar Soldado por Apelido ⚡
                </button>
              </div>
            ) : (
              conversasFiltradas.map((conv) => {
                const ativa = conv.id === conversaAtivaId;
                return (
                  <button
                    key={conv.id}
                    onClick={() => {
                      conversaAtivaIdRef.current = conv.id;
                      setConversaAtivaId(conv.id);
                      setVerConversaNoCelular(true);
                      setConversas((prev) =>
                        prev.map((c) => (c.id === conv.id ? { ...c, nao_lidas: 0 } : c))
                      );
                    }}
                    className={`w-full p-4 flex items-center gap-3 text-left transition-all cursor-pointer ${
                      ativa
                        ? "bg-bat-gold-400/10 border-l-4 border-bat-gold-400"
                        : "hover:bg-bat-bg-tertiary/40"
                    }`}
                  >
                    <div className="relative flex-shrink-0">
                      <div className="w-12 h-12 rounded-xl bg-bat-bg-tertiary border border-bat-border flex items-center justify-center font-bold text-bat-gold-400 text-base overflow-hidden">
                        {conv.tipo === "grupo" ? (
                          <span className="text-xl">⚔️</span>
                        ) : conv.outro_usuario?.avatar_url ? (
                          <img
                            src={conv.outro_usuario.avatar_url}
                            alt=""
                            loading="lazy"
                            className="w-full h-full object-cover"
                          />
                        ) : (
                          (conv.outro_usuario?.apelido || "?")[0]?.toUpperCase()
                        )}
                      </div>
                      {conv.tipo !== "grupo" &&
                        conv.outro_usuario &&
                        recemVisto(conv.outro_usuario.ultimo_login_em) && (
                          <span
                            className="absolute -bottom-0.5 -right-0.5 flex h-3.5 w-3.5"
                            title="Por perto agora"
                          >
                            <span className="animate-ping absolute inline-flex h-full w-full rounded-full bg-emerald-400 opacity-75" />
                            <span className="relative inline-flex rounded-full h-3.5 w-3.5 bg-emerald-500 border-2 border-bat-bg-card" />
                          </span>
                        )}
                    </div>

                    <div className="flex-1 min-w-0">
                      <div className="flex items-center justify-between gap-1 mb-1">
                        <span className="text-sm font-semibold text-bat-text truncate">
                          {conv.tipo === "grupo"
                            ? conv.nome_grupo
                            : conv.outro_usuario?.apelido || "..."}
                        </span>
                        {conv.tipo === "grupo" ? (
                          <span className="text-[10px] px-1.5 py-0.5 rounded bg-bat-bg-primary text-emerald-400 border border-emerald-400/20 font-bold">
                            GRUPO
                          </span>
                        ) : conv.outro_usuario ? (
                          <span className="text-[10px] px-1.5 py-0.5 rounded bg-bat-bg-primary text-bat-gold-400 border border-bat-gold-400/20 font-mono">
                            Nv. {conv.outro_usuario.nivel_atual}
                          </span>
                        ) : null}
                      </div>
                      <p className="text-xs text-bat-text-muted truncate">
                        {formatarPreviaMensagem(conv.ultima_mensagem)}
                      </p>
                    </div>

                    {conv.nao_lidas > 0 && (
                      <span className="w-5 h-5 rounded-full bg-bat-gold-400 text-[10px] font-bold text-black flex items-center justify-center flex-shrink-0">
                        {conv.nao_lidas}
                      </span>
                    )}
                  </button>
                );
              })
            )}
          </div>
        </div>

        {/* Coluna Direita: Thread + Compositor Isolado */}
        <div
          className={`lg:col-span-8 flex-col h-full min-h-0 bg-bat-bg-primary/40 w-full max-w-full overflow-hidden ${
            verConversaNoCelular ? "flex" : "hidden lg:flex"
          }`}
        >
          {conversaAtiva ? (
            <>
              {/* Header da Conversa */}
              <div className="p-3 sm:p-4 border-b border-bat-border flex items-center justify-between gap-2 bg-bat-bg-card/80 shrink-0">
                <div className="flex items-center gap-3 min-w-0">
                  <button
                    onClick={() => setVerConversaNoCelular(false)}
                    className="lg:hidden shrink-0 w-9 h-9 rounded-xl bg-bat-bg-secondary border border-bat-border text-bat-text-muted hover:text-bat-gold-400 hover:border-bat-gold-400/40 transition-all cursor-pointer"
                    aria-label="Voltar para a lista de conversas"
                  >
                    ←
                  </button>
                  <div className="relative shrink-0">
                    <div className="w-10 h-10 rounded-xl bg-bat-bg-tertiary border border-bat-border flex items-center justify-center font-bold text-bat-gold-400 overflow-hidden">
                      {conversaAtiva.tipo === "grupo" ? (
                        <span className="text-lg">⚔️</span>
                      ) : conversaAtiva.outro_usuario?.avatar_url ? (
                        <img
                          src={conversaAtiva.outro_usuario.avatar_url}
                          alt=""
                          className="w-full h-full object-cover"
                        />
                      ) : (
                        (conversaAtiva.outro_usuario?.apelido || "?")[0]?.toUpperCase()
                      )}
                    </div>
                    {conversaAtiva.tipo !== "grupo" &&
                      conversaAtiva.outro_usuario &&
                      recemVisto(conversaAtiva.outro_usuario.ultimo_login_em) && (
                        <span
                          className="absolute -bottom-0.5 -right-0.5 flex h-3 w-3"
                          title="Por perto agora"
                        >
                          <span className="animate-ping absolute inline-flex h-full w-full rounded-full bg-emerald-400 opacity-75" />
                          <span className="relative inline-flex rounded-full h-3 w-3 bg-emerald-500 border-2 border-bat-bg-card" />
                        </span>
                      )}
                  </div>
                  <div className="min-w-0">
                    <div className="flex items-center gap-2">
                      <h3 className="text-sm font-bold text-bat-text truncate">
                        {nomeDestinatarioAtivo}
                      </h3>
                      {conversaAtiva.tipo !== "grupo" && conversaAtiva.outro_usuario?.nome && (
                        <span className="text-[10px] text-bat-text-muted truncate hidden sm:inline">
                          ({conversaAtiva.outro_usuario.nome})
                        </span>
                      )}
                    </div>
                    {conversaAtiva.tipo === "grupo" ? (
                      <p className="text-[11px] text-emerald-400 font-semibold">
                        ⚔️ Grupo de Estudo
                      </p>
                    ) : conversaAtiva.outro_usuario ? (
                      <p className="text-[11px] text-bat-text-secondary flex items-center gap-1.5 truncate">
                        <span
                          className={`w-2 h-2 rounded-full shrink-0 ${
                            recemVisto(conversaAtiva.outro_usuario.ultimo_login_em)
                              ? "bg-emerald-400"
                              : "bg-bat-text-muted"
                          }`}
                        />
                        {textoPresenca(conversaAtiva.outro_usuario.ultimo_login_em)} · Nível{" "}
                        {conversaAtiva.outro_usuario.nivel_atual}
                        {conversaAtiva.outro_usuario.concurso
                          ? ` · ${conversaAtiva.outro_usuario.concurso}`
                          : ""}
                      </p>
                    ) : null}
                  </div>
                </div>

                <div className="hidden sm:flex items-center gap-2 shrink-0">
                  <span
                    className="text-xs text-bat-text-muted bg-bat-bg-primary px-3 py-1 rounded-lg border border-bat-border"
                    title="As conversas são privadas entre vocês dois, mas a moderação da BatCaverna pode acessá-las ao apurar uma denúncia."
                  >
                    🔒 Conversa privada · sujeita à moderação
                  </span>
                </div>
              </div>

              {/* Lista Memoizada (zero re-renders ao digitar) */}
              <ChatMessageList
                mensagens={mensagens}
                userId={user?.id}
                ehGrupo={conversaAtiva.tipo === "grupo"}
                nomeDestinatario={nomeDestinatarioAtivo}
                loadingMensagens={loadingMensagens}
                temMaisAntigas={temMaisAntigas}
                carregandoAntigas={carregandoAntigas}
                scrollTrigger={scrollTrigger}
                onCarregarAntigas={carregarMensagensAntigas}
                onAbrirLightbox={handleAbrirLightbox}
                onReenviar={handleReenviarMensagem}
              />

              {/* Compositor Isolado com Trava Anti-Duplo-Clique */}
              <ChatComposer
                conversaId={conversaAtiva.id}
                placeholderDestinatario={nomeDestinatarioAtivo}
                onEnviar={handleEnviarMensagem}
                onRegistrarAtividade={registrarAtividade}
              />
            </>
          ) : (
            <div className="flex-1 flex flex-col items-center justify-center gap-3 p-8 text-center text-bat-text-muted">
              <p className="text-sm">Selecione uma conversa para iniciar o chat.</p>
              <button
                onClick={() => setVerConversaNoCelular(false)}
                className="lg:hidden px-4 py-2 rounded-xl bg-bat-bg-secondary border border-bat-border text-xs font-bold text-bat-gold-400 cursor-pointer"
              >
                ← Voltar às conversas
              </button>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
