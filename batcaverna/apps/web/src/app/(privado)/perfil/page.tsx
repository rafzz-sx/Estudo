"use client";

import { useState, useEffect, useRef, Suspense } from "react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { fetchWithAuth, useAuthStore } from "@/stores/auth-store";
import { calcularNivel, formatarDataHoraVersao } from "@batcaverna/utils";
import { CURRENT_APP_VERSION } from "@/data/changelog";
import { AdicionarAmigoModal } from "@/components/AdicionarAmigoModal";
import { SeletorBadges } from "@/components/SeletorBadges";
import { GaleriaBadges } from "@/components/GaleriaBadges";

function formatarTempo(seg: number): string {
  if (seg <= 0) return "0min";
  const h = Math.floor(seg / 3600);
  const m = Math.floor((seg % 3600) / 60);
  if (h >= 24) {
    const d = Math.floor(h / 24);
    const hr = h % 24;
    return hr > 0 ? `${d}d ${hr}h` : `${d}d`;
  }
  if (h > 0) return m > 0 ? `${h}h ${m}min` : `${h}h`;
  return `${m}min`;
}

const BANNER_ACCEPT = "image/png,image/jpeg,image/gif,image/webp,image/avif,video/mp4,video/webm,video/quicktime,video/x-m4v";
const AVATAR_ACCEPT = "image/png,image/jpeg,image/gif,image/webp,image/avif";
const MAX_VIDEO_SIZE = 100 * 1024 * 1024; // 100MB (vídeos no Storage)
const MAX_BANNER_IMG_SIZE = 25 * 1024 * 1024; // 25MB (imagens de banner)
const MAX_AVATAR_SIZE = 15 * 1024 * 1024; // 15MB (foto de perfil)

/** Otimiza fotos pesadas no cliente via Canvas (reduz tamanho sem perda visível) */
async function otimizarImagemCliente(file: File, maxDim = 1920, qualidade = 0.85): Promise<File> {
  if (typeof window === 'undefined' || !file.type.startsWith('image/') || file.type === 'image/gif') {
    return file;
  }
  // Se for menor que 1.5MB, não precisa reprocessar
  if (file.size <= 1.5 * 1024 * 1024) {
    return file;
  }
  return new Promise((resolve) => {
    const img = new Image();
    const url = URL.createObjectURL(file);
    img.onload = () => {
      URL.revokeObjectURL(url);
      let { width, height } = img;
      if (width <= maxDim && height <= maxDim && file.size < 2 * 1024 * 1024) {
        resolve(file);
        return;
      }
      if (width > height && width > maxDim) {
        height = Math.round((height * maxDim) / width);
        width = maxDim;
      } else if (height > maxDim) {
        width = Math.round((width * maxDim) / height);
        height = maxDim;
      }
      const canvas = document.createElement('canvas');
      canvas.width = width;
      canvas.height = height;
      const ctx = canvas.getContext('2d');
      if (!ctx) {
        resolve(file);
        return;
      }
      ctx.drawImage(img, 0, 0, width, height);
      canvas.toBlob(
        (blob) => {
          if (blob && blob.size < file.size) {
            const novoArquivo = new File([blob], file.name.replace(/\.[^.]+$/, '.webp'), {
              type: 'image/webp',
            });
            resolve(novoArquivo);
          } else {
            resolve(file);
          }
        },
        'image/webp',
        qualidade
      );
    };
    img.onerror = () => {
      URL.revokeObjectURL(url);
      resolve(file);
    };
    img.src = url;
  });
}

const TODOS_CONCURSOS = [
  { sigla: "EEAR", emoji: "✈️", nome: "Aeronáutica" },
  { sigla: "ESA", emoji: "⭐", nome: "Exército" },
  { sigla: "EAM", emoji: "⚓", nome: "Marinha" },
  { sigla: "CN", emoji: "🚢", nome: "Colégio Naval" },
  { sigla: "EPCAR", emoji: "🛩️", nome: "Cadetes do Ar" },
  { sigla: "ESPCEX", emoji: "🎖️", nome: "EsPCEx" },
  { sigla: "EFOMM", emoji: "🌊", nome: "Marinha Mercante" },
  { sigla: "IME", emoji: "🔬", nome: "Engenharia Militar" },
  { sigla: "ENEM", emoji: "📚", nome: "Exame Nacional" },
];

type TabPerfil = "visao_geral" | "amigos" | "badges" | "config";

function PerfilConteudo() {
  const searchParams = useSearchParams();
  const tabParam = searchParams.get("tab") as TabPerfil | null;
  const [visible, setVisible] = useState(false);
  const [tab, setTab] = useState<TabPerfil>(
    tabParam === "config" || tabParam === "amigos" || tabParam === "badges" ? tabParam : "visao_geral"
  );

  useEffect(() => {
    if (tabParam && (tabParam === "config" || tabParam === "amigos" || tabParam === "badges" || tabParam === "visao_geral")) {
      setTab(tabParam);
    }
  }, [tabParam]);
  const [editandoBio, setEditandoBio] = useState(false);
  const [salvando, setSalvando] = useState(false);
  const [msgFeedback, setMsgFeedback] = useState<string | null>(null);
  const [uploadingAvatar, setUploadingAvatar] = useState(false);
  const [uploadingBanner, setUploadingBanner] = useState(false);
  const [uploadProgress, setUploadProgress] = useState<number | null>(null);
  const [tempoTotalEstudo, setTempoTotalEstudo] = useState(0);

  // Amigos
  const [amigos, setAmigos] = useState<any[]>([]);
  const [pendentesRecebidas, setPendentesRecebidas] = useState<any[]>([]);
  const [pendentesEnviadas, setPendentesEnviadas] = useState<any[]>([]);
  const [modalAmigoAberto, setModalAmigoAberto] = useState(false);
  const [bloqueando, setBloqueando] = useState<string | null>(null);

  // Concursos favoritos e categoria escrita
  const [concursosFavoritos, setConcursosFavoritos] = useState<string[]>([]);
  const [categoriaEscrita, setCategoriaEscrita] = useState<string>("");
  const [ocultarRanking, setOcultarRanking] = useState(false);
  const [autoMsgParceria, setAutoMsgParceria] = useState(true);

  // Redefinição de Senha
  const [modalResetAberto, setModalResetAberto] = useState(false);
  const [motivoReset, setMotivoReset] = useState("");
  const [solicitandoReset, setSolicitandoReset] = useState(false);
  const [resetFeedback, setResetFeedback] = useState<{ tipo: "ok" | "erro"; msg: string } | null>(null);

  // Informações de Versão do App
  const [appInfo, setAppInfo] = useState<{ versao_atual: string; atualizado_em: string }>({
    versao_atual: CURRENT_APP_VERSION,
    atualizado_em: new Date().toISOString(),
  });

  const user = useAuthStore((state) => state.user);
  const updateUser = useAuthStore((state) => state.updateUser);

  const [bio, setBio] = useState(user?.bio || "");
  const [nome, setNome] = useState(user?.nome || "");
  const [apelido, setApelido] = useState(user?.apelido || "");
  const [avatarPreview, setAvatarPreview] = useState<string | null>(user?.avatar_url || null);
  const [bannerPreview, setBannerPreview] = useState<string | null>(user?.banner_url || null);
  const [bannerIsVideo, setBannerIsVideo] = useState(false);

  const avatarInputRef = useRef<HTMLInputElement>(null);
  const bannerInputRef = useRef<HTMLInputElement>(null);

  // 1. Carregar perfil completo
  const carregarPerfil = async () => {
    try {
      // `completo=1` traz o banner. Esta é a única tela que o exibe, e ele é
      // um data URL de até 16 MB — por isso não vem mais por padrão (o
      // AppShell pedia esta rota a cada carga de página e baixava tudo).
      const res = await fetchWithAuth("/api/usuarios/me?completo=1");
      if (res.ok) {
        const json = await res.json();
        if (json.success && json.data) {
          const d = json.data;
          setNome(d.nome || "");
          setApelido(d.apelido || "");
          setBio(d.bio || "");
          setAvatarPreview(d.avatar_url || null);
          setBannerPreview(d.banner_url || null);
          setTempoTotalEstudo(d.tempo_total_estudo || 0);

          updateUser({
            nome: d.nome,
            apelido: d.apelido,
            bio: d.bio,
            avatar_url: d.avatar_url,
            banner_url: d.banner_url,
            banner_tipo: d.banner_tipo,
            xp_total: d.xp_total,
            nivel_atual: d.nivel_atual,
            streak_dias: d.streak_dias,
            maior_combo_pessoal: d.maior_combo_pessoal,
            questoes_respondidas: d.questoes_respondidas ?? d.total_questoes_respondidas ?? 0,
            total_acertos: d.total_acertos ?? 0,
            taxa_acerto: d.taxa_acerto ?? 0,
            tempo_total_estudo: d.tempo_total_estudo ?? 0,
          });
        }
      }
    } catch (e) {
      console.warn("Erro ao buscar perfil atualizado:", e);
    }
  };

  /**
   * Corta o contato com um soldado.
   *
   * A amizade passa a `bloqueada`: some da lista, some do chat e o outro lado
   * não consegue mandar mensagem. A rota já fazia tudo isso e nunca teve um
   * botão que a chamasse.
   */
  const bloquearAmigo = async (a: any) => {
    const nome = a.usuario?.apelido ?? "este soldado";
    if (
      !window.confirm(
        `Bloquear ${nome}?\n\nVocês deixam de ser amigos e ${nome} não poderá mais te mandar mensagem.`
      )
    ) {
      return;
    }

    setBloqueando(a.amizade_id);
    try {
      const res = await fetchWithAuth(`/api/amizades/${a.amizade_id}/bloquear`, {
        method: "PUT",
      });
      const json = await res.json();

      // A mensagem segue a convenção do arquivo: string, e o prefixo "⚠️"
      // é o que a tela usa para escolher o estilo de erro.
      if (json.success) {
        setAmigos((atual) => atual.filter((x) => x.amizade_id !== a.amizade_id));
        setMsgFeedback(`🚫 ${nome} foi bloqueado.`);
      } else {
        setMsgFeedback(`⚠️ ${json.error ?? "Não consegui bloquear agora."}`);
      }
    } catch {
      setMsgFeedback("⚠️ Falha de conexão ao bloquear.");
    } finally {
      setBloqueando(null);
      setTimeout(() => setMsgFeedback(null), 4000);
    }
  };

  // 2. Carregar amigos, favoritos, categoria e versão
  const carregarDadosAdicionais = async () => {
    try {
      const [resAmigos, resFav, resCat, resPriv, resApp] = await Promise.all([
        fetchWithAuth("/api/usuarios/me/amigos"),
        fetchWithAuth("/api/usuarios/me/concursos-favoritos"),
        fetchWithAuth("/api/usuarios/me/categoria-escrita"),
        fetchWithAuth("/api/usuarios/me/privacidade/ranking"),
        fetchWithAuth("/api/app-info"),
      ]);

      if (resAmigos.ok) {
        const json = await resAmigos.json();
        if (json.success) {
          setAmigos(json.data.amigos || []);
          setPendentesRecebidas(json.data.pendentes_recebidas || []);
          setPendentesEnviadas(json.data.pendentes_enviadas || []);
        }
      }
      if (resFav.ok) {
        const json = await resFav.json();
        if (json.success) setConcursosFavoritos(json.data || []);
      }
      if (resCat.ok) {
        const json = await resCat.json();
        if (json.success) setCategoriaEscrita(json.data || "");
      }
      if (resPriv.ok) {
        const json = await resPriv.json();
        if (json.success) setOcultarRanking(json.data.ocultar_do_ranking || false);
      }
      if (resApp.ok) {
        const json = await resApp.json();
        if (json.success) setAppInfo(json.data);
      }
    } catch (e) {
      console.warn("Erro ao carregar dados complementares:", e);
    }
  };

  useEffect(() => {
    setTimeout(() => setVisible(true), 100);
    carregarPerfil();
    carregarDadosAdicionais();
  }, []);

  useEffect(() => {
    if (user) {
      if (!nome) setNome(user.nome || "");
      if (!apelido) setApelido(user.apelido || "");
      if (!bio && user.bio) setBio(user.bio);
      if (!avatarPreview && user.avatar_url) setAvatarPreview(user.avatar_url);
      if (!bannerPreview && user.banner_url) setBannerPreview(user.banner_url);
    }
  }, [user]);

  useEffect(() => {
    if (bannerPreview) {
      setBannerIsVideo(
        user?.banner_tipo === "video" ||
        bannerPreview.includes(".mp4") ||
        bannerPreview.includes(".webm") ||
        bannerPreview.includes(".mov") ||
        bannerPreview.startsWith("data:video/")
      );
    }
  }, [bannerPreview, user?.banner_tipo]);

  // Upload Foto e Banner (Upload direto ao Supabase Storage sem passar pela Vercel)
  const handleFileSelect = async (file: File, type: "avatar" | "banner") => {
    const isVideo = file.type.startsWith("video/") || /\.(mp4|webm|mov|quicktime|m4v|ogv)$/i.test(file.name);
    const isGif = file.type === "image/gif" || /\.gif$/i.test(file.name);
    const limiteMax = isVideo ? MAX_VIDEO_SIZE : type === "avatar" ? MAX_AVATAR_SIZE : MAX_BANNER_IMG_SIZE;

    if (file.size > limiteMax) {
      const limiteMb = Math.round(limiteMax / 1024 / 1024);
      setMsgFeedback(`⚠️ Arquivo muito grande! O limite para ${isVideo ? "vídeos" : "fotos"} é de ${limiteMb}MB.`);
      setTimeout(() => setMsgFeedback(null), 4500);
      return;
    }

    // Otimizar fotos no cliente para economizar banda (vídeos e gifs mantêm 100% integridade)
    const arquivoFinal = (!isVideo && !isGif) ? await otimizarImagemCliente(file) : file;
    const fallbackTipo = isVideo ? "video" : isGif ? "gif" : "imagem";

    // Preview local instantâneo via ObjectURL
    const previewUrl = URL.createObjectURL(arquivoFinal);
    if (type === "avatar") {
      setAvatarPreview(previewUrl);
      setUploadingAvatar(true);
    } else {
      setBannerPreview(previewUrl);
      setBannerIsVideo(isVideo);
      setUploadingBanner(true);
    }
    setUploadProgress(0);
    setMsgFeedback(`⏳ Preparando upload de ${type === "banner" ? (isVideo ? "vídeo (até 100MB)" : "banner") : "foto"}...`);

    try {
      // 1. Obter URL assinada para upload direto ao Storage
      const signedRes = await fetchWithAuth("/api/upload/signed-url", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          tipo: type,
          nomeArquivo: arquivoFinal.name,
          contentType: arquivoFinal.type || (isVideo ? "video/mp4" : "image/jpeg"),
        }),
      });

      const signedJson = await signedRes.json().catch(() => ({}));
      if (!signedRes.ok || !signedJson.success || !signedJson.signedUrl) {
        throw new Error(signedJson.error || "Falha ao preparar upload no storage.");
      }

      const { signedUrl, publicUrl, midiaTipo } = signedJson;
      setMsgFeedback(`⏳ Enviando ${isVideo ? "vídeo" : "arquivo"}...`);

      // 2. Upload direto ao Supabase Storage (sem limite de 4.5MB da Vercel) com barra de progresso
      await new Promise<void>((resolve, reject) => {
        const xhr = new XMLHttpRequest();
        xhr.open("PUT", signedUrl, true);
        xhr.setRequestHeader("Content-Type", arquivoFinal.type || (isVideo ? "video/mp4" : "image/jpeg"));

        xhr.upload.onprogress = (event) => {
          if (event.lengthComputable) {
            const percent = Math.round((event.loaded / event.total) * 100);
            setUploadProgress(percent);
          }
        };

        xhr.onload = () => {
          if (xhr.status >= 200 && xhr.status < 300) {
            resolve();
          } else {
            reject(new Error(`Falha no upload para o storage (HTTP ${xhr.status}).`));
          }
        };

        xhr.onerror = () => {
          reject(new Error("Erro de rede no upload para o storage."));
        };

        xhr.send(arquivoFinal);
      });

      // 3. Salvar URL definitiva no perfil do usuário
      setMsgFeedback("⏳ Concluindo atualização do perfil...");
      const patchBody =
        type === "avatar"
          ? { avatar_url: publicUrl }
          : { banner_url: publicUrl, banner_tipo: midiaTipo || fallbackTipo };

      const res = await fetchWithAuth("/api/usuarios/me", {
        method: "PATCH",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(patchBody),
      });

      const patchJson = await res.json().catch(() => ({}));
      if (!res.ok || !patchJson.success) {
        throw new Error(patchJson.error || "Erro ao salvar perfil no servidor.");
      }

      if (type === "avatar") {
        updateUser({ avatar_url: publicUrl });
        setAvatarPreview(publicUrl);
        setMsgFeedback("✓ Foto de perfil salva com sucesso!");
      } else {
        const finalTipo = midiaTipo || fallbackTipo;
        updateUser({ banner_url: publicUrl, banner_tipo: finalTipo });
        setBannerPreview(publicUrl);
        setBannerIsVideo(finalTipo === "video");
        setMsgFeedback("✓ Banner salvo com sucesso!");
      }
    } catch (err: any) {
      console.error("Erro no fluxo de upload:", err);
      setMsgFeedback(`⚠️ ${err.message || "Falha ao salvar arquivo."}`);
    } finally {
      URL.revokeObjectURL(previewUrl);
      setUploadingAvatar(false);
      setUploadingBanner(false);
      setUploadProgress(null);
      setTimeout(() => setMsgFeedback(null), 4000);
    }
  };

  // Salvar Informações de Texto
  const handleSalvarPerfil = async () => {
    setSalvando(true);
    setMsgFeedback(null);
    try {
      const [resUser, resFav, resCat, resPriv] = await Promise.all([
        fetchWithAuth("/api/usuarios/me", {
          method: "PATCH",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({
            nome,
            apelido,
            bio,
          }),
        }),
        fetchWithAuth("/api/usuarios/me/concursos-favoritos", {
          method: "PUT",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({ concursos: concursosFavoritos }),
        }),
        fetchWithAuth("/api/usuarios/me/categoria-escrita", {
          method: "PUT",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({ categoria: categoriaEscrita }),
        }),
        fetchWithAuth("/api/usuarios/me/privacidade/ranking", {
          method: "PUT",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({ ocultar_do_ranking: ocultarRanking }),
        }),
      ]);

      const json = await resUser.json();
      if (resUser.ok && json.success) {
        updateUser(json.data);
        setMsgFeedback("✓ Perfil, concursos e preferências salvas com sucesso!");
        setEditandoBio(false);
      } else {
        setMsgFeedback(`⚠️ ${json.error || "Erro ao salvar perfil"}`);
      }
    } catch {
      setMsgFeedback("⚠️ Erro de conexão ao salvar perfil");
    } finally {
      setSalvando(false);
      setTimeout(() => setMsgFeedback(null), 4000);
    }
  };

  const handleSolicitarReset = async (e: React.FormEvent) => {
    e.preventDefault();
    setSolicitandoReset(true);
    setResetFeedback(null);
    try {
      const res = await fetchWithAuth("/api/auth/solicitar-reset", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ motivo: motivoReset }),
      });
      const json = await res.json();
      if (json.success) {
        setResetFeedback({
          tipo: "ok",
          msg: json.message || "Solicitação enviada com sucesso ao administrador!",
        });
        setMotivoReset("");
      } else {
        setResetFeedback({
          tipo: "erro",
          msg: json.error || "Erro ao solicitar redefinição.",
        });
      }
    } catch {
      setResetFeedback({
        tipo: "erro",
        msg: "Falha de conexão ao enviar solicitação.",
      });
    } finally {
      setSolicitandoReset(false);
    }
  };

  // Responder Amizade (Aceitar / Recusar)
  const handleResponderAmizade = async (amizadeId: string, acao: "aceitar" | "recusar") => {
    try {
      const res = await fetchWithAuth(`/api/amizades/${amizadeId}/responder`, {
        method: "PUT",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ acao }),
      });
      if (res.ok) {
        carregarDadosAdicionais();
      }
    } catch {}
  };

  // Desfazer Amizade
  const desfazerAmizade = async (amigo: any) => {
    const apelido = amigo.usuario?.apelido || "este soldado";
    if (!confirm(`Deseja desfazer a amizade com ${apelido}? O histórico de conversas será mantido em modo leitura.`)) return;
    try {
      const res = await fetchWithAuth(`/api/amizades/${amigo.amizade_id}`, {
        method: "DELETE",
      });
      if (res.ok) {
        setAmigos((prev) => prev.filter((a) => a.amizade_id !== amigo.amizade_id));
        setMsgFeedback(`✓ Amizade com ${apelido} desfeita.`);
      } else {
        setMsgFeedback("⚠️ Erro ao desfazer amizade.");
      }
    } catch {
      setMsgFeedback("⚠️ Erro ao conectar com o servidor.");
    } finally {
      setTimeout(() => setMsgFeedback(null), 3500);
    }
  };

  // Alternar Concurso Favorito
  const toggleConcursoFavorito = (sigla: string) => {
    setConcursosFavoritos((prev) =>
      prev.includes(sigla) ? prev.filter((s) => s !== sigla) : [...prev, sigla]
    );
  };

  useEffect(() => {
    if (typeof window !== "undefined") {
      setAutoMsgParceria(localStorage.getItem("batcaverna_auto_msg_parceria") !== "false");
    }
  }, []);

  const toggleAutoMsgParceria = () => {
    const novo = !autoMsgParceria;
    setAutoMsgParceria(novo);
    if (typeof window !== "undefined") {
      localStorage.setItem("batcaverna_auto_msg_parceria", novo ? "true" : "false");
    }
  };

  const nivelInfo = calcularNivel(user?.xp_total ?? 0);
  const nivel = nivelInfo.nivel;
  const streak = user?.streak_dias ?? 0;
  const titulo = nivelInfo.titulo;
  const displayApelido = user?.apelido || apelido || "Soldado";
  const displayNome = user?.nome || nome || "";

  return (
    <div className={`transition-all duration-700 ${visible ? "opacity-100 translate-y-0" : "opacity-0 translate-y-4"}`}>
      {/* ═══ BANNER + AVATAR ═══ */}
      <div className="relative mb-16">
        {/* Banner com Tamanho Padrão e Ajuste Perfeito */}
        <div
          className="h-44 sm:h-52 rounded-2xl border border-bat-border overflow-hidden relative group cursor-pointer bg-bat-bg-card"
          onClick={() => bannerInputRef.current?.click()}
        >
          {bannerPreview && bannerIsVideo ? (
            <video
              src={bannerPreview}
              autoPlay
              loop
              muted
              playsInline
              className="w-full h-full object-cover object-center"
            />
          ) : bannerPreview ? (
            <img
              src={bannerPreview}
              alt="Banner"
              className="w-full h-full object-cover object-center transition-transform duration-500 group-hover:scale-[1.02]"
            />
          ) : (
            <div className="w-full h-full bg-gradient-to-r from-[#F5C518]/25 via-[#EAB308]/15 to-bat-bg-tertiary">
              <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_top_right,rgba(245,197,24,0.15),transparent_60%)]" />
            </div>
          )}

          {/* Overlay de upload e progresso */}
          {uploadProgress !== null ? (
            <div className="absolute inset-0 bg-black/75 flex flex-col items-center justify-center z-30 px-6">
              <span className="text-bat-gold-400 text-sm font-bold mb-2">
                Enviando banner... {uploadProgress}%
              </span>
              <div className="w-full max-w-xs bg-white/20 rounded-full h-2.5 overflow-hidden border border-bat-gold-400/30">
                <div
                  className="bg-gradient-to-r from-bat-gold-400 to-amber-500 h-full transition-all duration-150"
                  style={{ width: `${uploadProgress}%` }}
                />
              </div>
            </div>
          ) : (
            <div className="absolute inset-0 bg-black/50 opacity-0 group-hover:opacity-100 transition-opacity flex items-center justify-center z-20">
              <div className="text-center">
                <span className="text-white text-2xl block mb-1">📷</span>
                <span className="text-white text-xs font-semibold">
                  {uploadingBanner ? "Salvando Banner..." : "Trocar Banner"}
                </span>
                <span className="text-white/70 text-[10px] block mt-0.5">
                  Foto, GIF ou Vídeo (MP4/WebM/MOV até 100MB)
                </span>
              </div>
            </div>
          )}
        </div>

        <input
          ref={bannerInputRef}
          type="file"
          accept={BANNER_ACCEPT}
          className="hidden"
          onChange={(e) => {
            const file = e.target.files?.[0];
            if (file) handleFileSelect(file, "banner");
            e.target.value = "";
          }}
        />

        {/* Avatar */}
        <div className="absolute -bottom-12 left-6 flex items-end gap-4">
          <div
            className="relative w-24 h-24 sm:w-28 sm:h-28 rounded-2xl bg-bat-bg-card border-4 border-bat-bg shadow-xl overflow-hidden group cursor-pointer"
            onClick={() => avatarInputRef.current?.click()}
          >
            {avatarPreview ? (
              <img
                src={avatarPreview}
                alt="Avatar"
                className="w-full h-full object-cover"
              />
            ) : (
              <div className="w-full h-full flex items-center justify-center text-bat-gold-400 text-3xl font-bold bg-bat-bg-card">
                {displayApelido[0]?.toUpperCase() || "?"}
              </div>
            )}

            <div className="absolute inset-0 bg-black/60 opacity-0 group-hover:opacity-100 transition-opacity flex items-center justify-center rounded-2xl">
              <span className="text-white text-xs font-bold text-center px-1">
                {uploadingAvatar ? "Salvando..." : "Trocar Foto"}
              </span>
            </div>
          </div>

          <input
            ref={avatarInputRef}
            type="file"
            accept={AVATAR_ACCEPT}
            className="hidden"
            onChange={(e) => {
              const file = e.target.files?.[0];
              if (file) handleFileSelect(file, "avatar");
              e.target.value = "";
            }}
          />

          <div className="pb-1">
            <h1 className="heading text-xl sm:text-2xl text-bat-text font-bold">{displayApelido}</h1>
            <p className="text-bat-text-secondary text-sm">{displayNome}</p>
          </div>
        </div>
      </div>

      {/* Feedback de Mensagem */}
      {msgFeedback && (
        <div className={`mb-4 p-3.5 rounded-xl text-xs font-bold ${
          msgFeedback.startsWith("⚠️")
            ? "bg-bat-error/15 border border-bat-error/30 text-bat-error"
            : "bg-bat-success/15 border border-bat-success/30 text-bat-success"
        }`}>
          {msgFeedback}
        </div>
      )}

      {/* ═══ ABAS ═══ */}
      <div className="flex gap-1 bg-bat-bg-card border border-bat-border rounded-xl p-1 mb-6 w-fit flex-wrap">
        {[
          { key: "visao_geral", label: "Visão Geral" },
          { key: "amigos", label: `👥 Amigos (${amigos.length})` },
          { key: "badges", label: "Badges" },
          { key: "config", label: "Configurações" },
        ].map((t) => (
          <button
            key={t.key}
            onClick={() => setTab(t.key as TabPerfil)}
            className={`px-4 py-2 rounded-lg text-sm font-medium transition-all cursor-pointer ${
              tab === t.key ? "bg-bat-gold-400 text-black font-bold shadow-[0_0_15px_rgba(245,197,24,0.3)]" : "text-bat-text-muted hover:text-bat-text"
            }`}
          >
            {t.label}
          </button>
        ))}
      </div>

      {/* ═══ VISÃO GERAL ═══ */}
      {tab === "visao_geral" && (
        <div className="space-y-6">
          {/* Bio */}
          <div className="bg-bat-bg-card border border-bat-border rounded-2xl p-5">
            <div className="flex items-center justify-between mb-2">
              <h3 className="heading text-sm text-bat-text-secondary uppercase tracking-wider">Bio</h3>
              <button
                onClick={() => {
                  if (editandoBio) {
                    handleSalvarPerfil();
                  } else {
                    setEditandoBio(true);
                  }
                }}
                className="text-bat-gold-400 text-xs hover:underline cursor-pointer font-medium"
              >
                {editandoBio ? "Salvar Bio ⚡" : "Editar"}
              </button>
            </div>
            {editandoBio ? (
              <textarea
                value={bio || ""}
                onChange={(e) => setBio(e.target.value.slice(0, 150))}
                maxLength={150}
                className="input-field text-sm resize-none h-20"
                placeholder="Escreva sua bio de combate..."
              />
            ) : (
              <p className="text-bat-text text-sm">{bio || "Sem bio ainda. Clique em Editar para adicionar!"}</p>
            )}
            {editandoBio && <p className="text-bat-text-muted text-xs mt-1">{(bio?.length || 0)}/150</p>}
          </div>

          {/* Stats Reais */}
          <div className="grid grid-cols-2 sm:grid-cols-4 gap-4">
            <div className="bg-bat-bg-card border border-bat-border rounded-xl p-4 text-center">
              <p className="heading text-2xl text-bat-gold-400 font-bold">Nv. {nivel}</p>
              <p className="text-bat-text-muted text-xs">{titulo}</p>
            </div>
            <div className="bg-bat-bg-card border border-bat-border rounded-xl p-4 text-center">
              <p className="heading text-2xl text-bat-gold-400 font-bold">{streak}</p>
              <p className="text-bat-text-muted text-xs">Streak (dias)</p>
            </div>
            <div className="bg-bat-bg-card border border-bat-border rounded-xl p-4 text-center">
              <p className="heading text-2xl text-bat-text font-bold">
                {(user?.questoes_respondidas ?? 0).toLocaleString("pt-BR")}
              </p>
              <p className="text-bat-text-muted text-xs">Questões resolvidas</p>
            </div>
            <div className="bg-bat-bg-card border border-bat-border rounded-xl p-4 text-center">
              <p className="heading text-2xl text-bat-text font-bold">{formatarTempo(tempoTotalEstudo)}</p>
              <p className="text-bat-text-muted text-xs">Tempo Real de Estudo</p>
            </div>
          </div>

          {/* Concursos favoritos e categoria */}
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div className="bg-bat-bg-card border border-bat-border rounded-2xl p-5">
              <h3 className="heading text-sm text-bat-text-secondary uppercase tracking-wider mb-3">Concursos Alvo</h3>
              {concursosFavoritos.length === 0 ? (
                <p className="text-bat-text-muted text-sm">Nenhum concurso selecionado. Vá em Configurações para escolher seus alvos.</p>
              ) : (
                <div className="flex flex-wrap gap-2">
                  {concursosFavoritos.map((sigla) => {
                    const c = TODOS_CONCURSOS.find((x) => x.sigla === sigla);
                    return (
                      <span
                        key={sigla}
                        className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-bat-bg-secondary border border-bat-border text-bat-text text-xs font-bold"
                      >
                        <span>{c?.emoji || "🎯"}</span>
                        <span>{sigla}</span>
                      </span>
                    );
                  })}
                </div>
              )}
            </div>

            <div className="bg-bat-bg-card border border-bat-border rounded-2xl p-5">
              <h3 className="heading text-sm text-bat-text-secondary uppercase tracking-wider mb-3">Lema / Categoria Escrita</h3>
              <p className="text-bat-text text-sm font-mono text-bat-gold-400">
                {categoriaEscrita || titulo}
              </p>
            </div>

            {/* ═══ INSÍGNIAS DO MINI-PERFIL (com prévia) ═══ */}
            <div className="bg-bat-bg-card border border-bat-border rounded-2xl p-5 lg:col-span-2">
              <h3 className="heading text-sm text-bat-text-secondary uppercase tracking-wider mb-1">
                Insígnias no mini-perfil
              </h3>
              <p className="text-xs text-bat-text-muted mb-4">
                Escolha quais aparecem quando alguém clica no seu nome no ranking.
              </p>
              <SeletorBadges />
            </div>
          </div>
        </div>
      )}

      {/* ═══ ABA: AMIGOS ═══ */}
      {tab === "amigos" && (
        <div className="space-y-6">
          {/* Modal de Adicionar Amigo por Apelido */}
          <AdicionarAmigoModal
            isOpen={modalAmigoAberto}
            onClose={() => setModalAmigoAberto(false)}
            onSuccess={() => carregarDadosAdicionais()}
          />

          {/* Solicitações Recebidas Pendentes */}
          {pendentesRecebidas.length > 0 && (
            <div className="bg-bat-bg-card border border-bat-gold-400/40 rounded-2xl p-5 space-y-3 shadow-lg">
              <h3 className="heading text-sm font-bold text-bat-gold-400 uppercase tracking-wider flex items-center gap-2">
                <span>📬</span>
                <span>Solicitações de Amizade Recebidas ({pendentesRecebidas.length})</span>
              </h3>
              <div className="divide-y divide-bat-border/50">
                {pendentesRecebidas.map((req) => (
                  <div key={req.amizade_id} className="py-3 flex items-center justify-between gap-3">
                    <div className="flex items-center gap-3">
                      <div className="w-10 h-10 rounded-xl bg-bat-bg-secondary border border-bat-border flex items-center justify-center font-bold text-bat-gold-400 overflow-hidden">
                        {req.usuario?.avatar_url ? (
                          <img src={req.usuario.avatar_url} alt="" className="w-full h-full object-cover" />
                        ) : (
                          req.usuario?.apelido?.[0]?.toUpperCase() || "S"
                        )}
                      </div>
                      <div>
                        <p className="text-sm font-bold text-bat-text">{req.usuario?.apelido}</p>
                        <p className="text-xs text-bat-text-muted">Nível {req.usuario?.nivel_atual || 1}</p>
                      </div>
                    </div>

                    <div className="flex gap-2">
                      <button
                        onClick={() => handleResponderAmizade(req.amizade_id, "aceitar")}
                        className="px-3 py-1.5 rounded-lg bg-emerald-500/20 text-emerald-300 border border-emerald-500/30 text-xs font-bold hover:bg-emerald-500/30 transition-colors cursor-pointer"
                      >
                        ✓ Aceitar
                      </button>
                      <button
                        onClick={() => handleResponderAmizade(req.amizade_id, "recusar")}
                        className="px-3 py-1.5 rounded-lg bg-red-500/20 text-red-300 border border-red-500/30 text-xs font-bold hover:bg-red-500/30 transition-colors cursor-pointer"
                      >
                        ✕ Recusar
                      </button>
                    </div>
                  </div>
                ))}
              </div>
            </div>
          )}

          {/* Solicitações Enviadas Pendentes */}
          {pendentesEnviadas.length > 0 && (
            <div className="bg-bat-bg-card border border-bat-border rounded-2xl p-5 space-y-3">
              <h3 className="heading text-sm font-bold text-bat-text-muted uppercase tracking-wider flex items-center gap-2">
                <span>⏳</span>
                <span>Solicitações Enviadas ({pendentesEnviadas.length})</span>
              </h3>
              <div className="divide-y divide-bat-border/50">
                {pendentesEnviadas.map((req) => (
                  <div key={req.amizade_id} className="py-2.5 flex items-center justify-between gap-3">
                    <div className="flex items-center gap-2.5">
                      <span className="text-xs text-bat-text-muted">Para:</span>
                      <span className="text-sm font-bold text-bat-text">{req.usuario?.apelido}</span>
                    </div>
                    <span className="text-[11px] text-bat-gold-400 bg-bat-gold-400/10 px-2 py-0.5 rounded-md border border-bat-gold-400/20">
                      Aguardando resposta
                    </span>
                  </div>
                ))}
              </div>
            </div>
          )}

          {/* Lista de Amigos Confirmados */}
          <div className="bg-bat-bg-card border border-bat-border rounded-2xl p-6">
            <div className="flex justify-between items-center mb-4">
              <div>
                <h3 className="heading text-base text-bat-text font-bold">Seu Esquadrão de Amigos</h3>
                <p className="text-xs text-bat-text-secondary">Soldados com quem você pode trocar mensagens, áudios e bizus.</p>
              </div>
              <button
                onClick={() => setModalAmigoAberto(true)}
                className="btn-primary py-2 px-4 text-xs font-bold cursor-pointer"
              >
                + Adicionar por Apelido
              </button>
            </div>

            {amigos.length === 0 ? (
              <div className="p-10 text-center text-bat-text-muted text-xs">
                <span className="text-4xl block mb-2">🦇</span>
                Você ainda não adicionou nenhum amigo. Adicione soldados pelo apelido para formar seu esquadrão!
              </div>
            ) : (
              <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3">
                {amigos.map((a) => (
                  <div
                    key={a.amizade_id}
                    className="p-4 rounded-xl bg-bat-bg-primary border border-bat-border flex items-center justify-between gap-3"
                  >
                    <div className="flex items-center gap-3 min-w-0">
                      <div className="w-10 h-10 rounded-xl bg-bat-bg-secondary border border-bat-border flex items-center justify-center font-bold text-bat-gold-400 overflow-hidden flex-shrink-0">
                        {a.usuario?.avatar_url ? (
                          <img src={a.usuario.avatar_url} alt="" className="w-full h-full object-cover" />
                        ) : (
                          a.usuario?.apelido?.[0]?.toUpperCase() || "S"
                        )}
                      </div>
                      <div className="min-w-0">
                        <p className="text-sm font-bold text-bat-text truncate">{a.usuario?.apelido}</p>
                        <p className="text-xs text-bat-text-muted">Nível {a.usuario?.nivel_atual || 1}</p>
                      </div>
                    </div>

                    <div className="flex flex-shrink-0 items-center gap-1.5">
                      <Link
                        href={a.usuario?.id ? `/chat?amigo=${a.usuario.id}` : "/chat"}
                        className="p-2 rounded-xl bg-bat-gold-400/15 border border-bat-gold-400/30 text-bat-gold-400 hover:bg-bat-gold-400/25 transition-all text-xs font-bold no-underline"
                      >
                        💬 Chat
                      </Link>

                      {/* Desfazer amizade: preserva o histórico no chat e remove do esquadrão */}
                      <button
                        onClick={() => desfazerAmizade(a)}
                        className="p-2 rounded-xl border border-bat-border text-bat-text-muted hover:border-red-500/40 hover:text-red-400 transition-all text-xs font-bold cursor-pointer"
                        title={`Desfazer amizade com ${a.usuario?.apelido ?? "este soldado"}`}
                        aria-label={`Desfazer amizade com ${a.usuario?.apelido ?? "este soldado"}`}
                      >
                        ✕
                      </button>

                      {/* Bloquear */}
                      <button
                        onClick={() => bloquearAmigo(a)}
                        disabled={bloqueando === a.amizade_id}
                        className="p-2 rounded-xl border border-bat-border text-bat-text-muted hover:border-bat-error/40 hover:text-bat-error transition-all text-xs font-bold cursor-pointer disabled:opacity-40"
                        title={`Bloquear ${a.usuario?.apelido ?? "este soldado"}`}
                        aria-label={`Bloquear ${a.usuario?.apelido ?? "este soldado"}`}
                      >
                        {bloqueando === a.amizade_id ? "…" : "🚫"}
                      </button>
                    </div>
                  </div>
                ))}
              </div>
            )}
          </div>
        </div>
      )}

      {/* ═══ BADGES ═══ */}
      {/* Antes daqui saía um card fixo "Primeiro Login" e oito cadeados
          "???" gerados por `Array.from({ length: 8 })` — dado inventado, com
          a API real (`/api/usuarios/me/badges`) já em uso na aba de
          configurações logo acima. Agora é o catálogo de verdade, marcando o
          que foi conquistado e dizendo o que falta para o resto. */}
      {tab === "badges" && <GaleriaBadges />}

      {/* ═══ CONFIGURAÇÕES ═══ */}
      {tab === "config" && (
        <div className="space-y-6 max-w-2xl">
          {/* Concursos Favoritos */}
          <div className="bg-bat-bg-card border border-bat-border rounded-2xl p-5 space-y-3">
            <h3 className="heading text-sm text-bat-text-secondary uppercase tracking-wider">
              Concursos Favoritos (Alvos de Estudo)
            </h3>
            <p className="text-xs text-bat-text-muted">
              Selecione os concursos que serão destacados no seu perfil e no Mini Perfil do ranking.
            </p>
            <div className="grid grid-cols-3 sm:grid-cols-3 gap-2">
              {TODOS_CONCURSOS.map((c) => {
                const ativo = concursosFavoritos.includes(c.sigla);
                return (
                  <button
                    key={c.sigla}
                    type="button"
                    onClick={() => toggleConcursoFavorito(c.sigla)}
                    className={`p-3 rounded-xl border text-xs font-bold flex flex-col items-center gap-1 transition-all cursor-pointer ${
                      ativo
                        ? "bg-bat-gold-400/20 border-bat-gold-400 text-bat-gold-400 shadow-[0_0_10px_rgba(245,197,24,0.2)]"
                        : "bg-bat-bg-secondary border-bat-border text-bat-text-muted hover:text-bat-text"
                    }`}
                  >
                    <span className="text-lg">{c.emoji}</span>
                    <span>{c.sigla}</span>
                  </button>
                );
              })}
            </div>
          </div>

          {/* Categoria / Lema Escrito */}
          <div className="bg-bat-bg-card border border-bat-border rounded-2xl p-5 space-y-3">
            <h3 className="heading text-sm text-bat-text-secondary uppercase tracking-wider">
              Categoria / Lema Personalizado ("Escrito")
            </h3>
            <input
              type="text"
              value={categoriaEscrita}
              onChange={(e) => setCategoriaEscrita(e.target.value.slice(0, 100))}
              placeholder="Ex: Focado na AFA 2026, Caveira da Infantaria..."
              className="input-field text-sm font-mono text-bat-gold-400"
            />
          </div>

          {/* Privacidade no Ranking */}
          <div className="bg-bat-bg-card border border-bat-border rounded-2xl p-5 flex items-center justify-between gap-4">
            <div>
              <h3 className="heading text-sm text-bat-text font-bold">Ocultar do Ranking Público</h3>
              <p className="text-xs text-bat-text-muted mt-0.5">
                Se ativado, seu perfil não aparecerá na classificação geral pública da BatCaverna.
              </p>
            </div>
            <button
              type="button"
              onClick={() => setOcultarRanking(!ocultarRanking)}
              className={`w-12 h-6 rounded-full transition-colors relative cursor-pointer ${
                ocultarRanking ? "bg-bat-gold-400" : "bg-bat-border"
              }`}
            >
              <span
                className={`w-4 h-4 rounded-full bg-black absolute top-1 transition-transform ${
                  ocultarRanking ? "right-1" : "left-1"
                }`}
              />
            </button>
          </div>

          {/* Sincronia de Esquadrão & Notificações de Parceria */}
          <div className="bg-bat-bg-card border border-bat-border rounded-2xl p-5 flex items-center justify-between gap-4">
            <div>
              <div className="flex items-center gap-2">
                <span className="text-base">⚔️</span>
                <h3 className="heading text-sm text-bat-text font-bold">Mensagem Automática ao Entrar no Combate</h3>
              </div>
              <p className="text-xs text-bat-text-muted mt-1 leading-relaxed">
                Ao clicar no botão rápido &quot;Entrar no Combate Também&quot; na notificação de um amigo estudando, envia automaticamente uma mensagem de apoio e parceria na DM dele (&quot;Vamos juntos buscar a aprovação! ⚔️&quot;).
              </p>
            </div>
            <button
              type="button"
              onClick={toggleAutoMsgParceria}
              className={`w-12 h-6 rounded-full transition-colors relative cursor-pointer shrink-0 ${
                autoMsgParceria ? "bg-bat-gold-400" : "bg-bat-border"
              }`}
              title={autoMsgParceria ? "Desativar mensagem automática" : "Ativar mensagem automática"}
            >
              <span
                className={`w-4 h-4 rounded-full bg-black absolute top-1 transition-transform ${
                  autoMsgParceria ? "right-1" : "left-1"
                }`}
              />
            </button>
          </div>

          {/* Dados da Conta */}
          <div className="bg-bat-bg-card border border-bat-border rounded-2xl p-5 space-y-4">
            <h3 className="heading text-sm text-bat-text-secondary uppercase tracking-wider">Dados Pessoais</h3>
            <div className="space-y-3">
              <div>
                <label className="text-bat-text-muted text-xs block mb-1">E-mail</label>
                <input type="email" value={user?.email || ""} readOnly className="input-field text-sm opacity-60" />
              </div>
              <div>
                <label className="text-bat-text-muted text-xs block mb-1">Nome Completo</label>
                <input
                  type="text"
                  value={nome}
                  onChange={(e) => setNome(e.target.value)}
                  className="input-field text-sm"
                />
              </div>
              <div>
                <label className="text-bat-text-muted text-xs block mb-1">Apelido (Nome de Guerra Público)</label>
                <input
                  type="text"
                  value={apelido}
                  onChange={(e) => setApelido(e.target.value)}
                  className="input-field text-sm font-mono text-bat-gold-400"
                />
              </div>
            </div>

            <button
              onClick={handleSalvarPerfil}
              disabled={salvando}
              className="btn-primary mt-4 py-2.5 px-6 text-sm font-bold disabled:opacity-50"
            >
              {salvando ? "Salvando..." : "Salvar Alterações ⚡"}
            </button>
          </div>

          {/* Segurança & Redefinição de Senha */}
          <div className="bg-bat-bg-card border border-bat-border rounded-2xl p-5 space-y-4">
            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
              <div>
                <h3 className="heading text-sm text-bat-text-secondary uppercase tracking-wider flex items-center gap-2">
                  <span>🔑</span>
                  <span>Segurança & Redefinição de Senha</span>
                </h3>
                <p className="text-xs text-bat-text-muted mt-1">
                  Esqueceu ou precisa redefinir sua senha? Solicite aos administradores da BatCaverna.
                </p>
              </div>
              <button
                type="button"
                onClick={() => {
                  setModalResetAberto(!modalResetAberto);
                  setResetFeedback(null);
                }}
                className="btn-primary py-2 px-4 text-xs font-bold cursor-pointer whitespace-nowrap self-start sm:self-auto"
              >
                {modalResetAberto ? "Fechar" : "Solicitar Redefinição 🔑"}
              </button>
            </div>

            {modalResetAberto && (
              <form onSubmit={handleSolicitarReset} className="pt-3 border-t border-bat-border/50 space-y-3">
                <div>
                  <label className="text-xs text-bat-text-secondary block mb-1">
                    Motivo da solicitação (opcional)
                  </label>
                  <textarea
                    value={motivoReset}
                    onChange={(e) => setMotivoReset(e.target.value)}
                    placeholder="Ex: Não lembro a senha anterior, gostaria de trocar por segurança..."
                    rows={2}
                    className="input-field text-xs resize-none"
                  />
                </div>

                {resetFeedback && (
                  <div
                    className={`p-3 rounded-xl text-xs font-medium ${
                      resetFeedback.tipo === "ok"
                        ? "bg-emerald-500/15 border border-emerald-500/30 text-emerald-300"
                        : "bg-bat-error/15 border border-bat-error/30 text-bat-error"
                    }`}
                  >
                    {resetFeedback.msg}
                  </div>
                )}

                <div className="flex justify-end gap-2">
                  <button
                    type="submit"
                    disabled={solicitandoReset}
                    className="btn-primary py-2 px-5 text-xs font-bold disabled:opacity-50 cursor-pointer"
                  >
                    {solicitandoReset ? "Enviando..." : "Confirmar Solicitação 🚀"}
                  </button>
                </div>
              </form>
            )}
          </div>

          {/* Rodapé Dinâmico de Versão & Novidades */}
          <div className="text-center mt-6">
            <Link
              href="/novidades"
              className="inline-flex items-center gap-2 text-xs text-bat-text-muted hover:text-bat-gold-400 transition-colors no-underline group"
              title="Ver histórico de melhorias da plataforma"
            >
              <span>BatCaverna v{appInfo.versao_atual} · Atualizado em {formatarDataHoraVersao(appInfo.atualizado_em)}</span>
              <span className="font-bold text-[10px] text-bat-gold-400 group-hover:underline">Novidades →</span>
            </Link>
          </div>
        </div>
      )}
    </div>
  );
}

export default function PerfilPage() {
  return (
    <Suspense fallback={<div className="min-h-screen p-6 text-bat-text-muted flex items-center justify-center">Carregando perfil...</div>}>
      <PerfilConteudo />
    </Suspense>
  );
}
