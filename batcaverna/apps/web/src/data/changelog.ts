import type { ReleaseItem } from '@batcaverna/types';

/**
 * VERSÃO ATUAL DA PLATAFORMA BATCAVERNA
 * Esta é a ÚNICA constante de referência da versão do aplicativo web.
 */
export const CURRENT_APP_VERSION = '3.12.0';

/**
 * HISTÓRICO CANÔNICO DE ATUALIZAÇÕES DA BATCAVERNA
 * Organizado estritamente em ordem decrescente (da versão mais recente para a mais antiga).
 *
 * Taxonomia de Classificação:
 * - 'maior': Muda o 1º número da esquerda (vX.0.0) -> ⭐ Maior Atualização (Salto de geração)
 * - 'grande': Muda o número do meio (v3.X.0) -> 🚀 Grande Atualização (Grandes módulos e arsenais)
 * - 'atualizacao': Muda o 3º número da direita (v3.5.X) -> ⚡ Atualização (Novos recursos notáveis)
 * - 'pequena': Muda o 3º número da direita (v3.5.X) -> 🛠️ Pequena Atualização (Ajustes, design, correções)
 */
export const CHANGELOG_HISTORY: ReleaseItem[] = [
  {
    versao: '3.12.0',
    dataLancamento: '2026-12-31T08:52:00-03:00',
    titulo: 'Arsenais Oficiais Completos: IME (2008–2026) e EAM (2020–2026)',
    resumo:
      'Grande expansão do Banco de Questões da BatCaverna! Adicionamos 915 questões oficiais reais com gabarito definitivo e 287 figuras, gráficos, circuitos e tirinhas em alta definição para o IME e a EAM, ultrapassando a marca de 5.000 questões ativas na plataforma.',
    destaque: true,
    impacto: 'minor',
    classificacao: 'grande',
    alteracoes: [
      {
        id: 'banco-ime-2008-2026',
        tipo: 'novo',
        titulo: 'Acervo Oficial IME 1ª Fase (2008–2026) — 621 Questões + 233 Figuras',
        descricao:
          '16 provas objetivas oficiais do Instituto Militar de Engenharia (Matemática, Física e Química) com fórmulas em LaTeX, gabaritos definitivos pós-recursos e 233 figuras, circuitos, diagramas físicos e estruturas orgânicas recortadas em alta definição.',
        tag: 'IME',
      },
      {
        id: 'banco-eam-2020-2026',
        tipo: 'novo',
        titulo: 'Acervo Oficial EAM (2020–2026) — 294 Questões + 54 Figuras',
        descricao:
          '6 provas oficiais da Escola de Aprendizes-Marinheiros (Português, Matemática, Física, Química e Inglês) com textos-base integrais, gabaritos definitivos e 54 figuras, tirinhas, charges, gráficos e tabelas oficiais.',
        tag: 'EAM',
      },
      {
        id: 'simulado-eam-calibrado',
        tipo: 'melhoria',
        titulo: 'Simulado Oficial da EAM Calibrado pelo Edital Real',
        descricao:
          'O bloco de Ciências do Simulado Oficial da EAM agora segue a divisão exata cobrada pela Marinha nas provas oficiais: 10 questões de Física e 5 de Química, junto com 15 de Português, 15 de Matemática e 5 de Inglês.',
        tag: 'Simulados',
      },
    ],
  },
  {
    versao: '3.11.1',
    dataLancamento: '2026-12-27T16:48:00-03:00',
    titulo: 'Mini-Perfil no Ranking, Foto & Banner Reais, Anti-Farm e Ajustes Mobile',
    resumo:
      'Atualização de polimento e fidelidade entre o site e o app Android: agora seu banner e fotos de perfil aparecem corretamente no Perfil e no Ranking, tocar em qualquer estudante no Ranking abre o Mini-Perfil completo, o cronômetro segue a proteção anti-farm real do site e corrigimos o posicionamento do player Dynamic Island, o Chat e o Suporte no celular.',
    destaque: true,
    impacto: 'patch',
    classificacao: 'atualizacao',
    alteracoes: [
      {
        id: 'app-mini-perfil-fotos-banner',
        tipo: 'novo',
        titulo: 'Mini-Perfil Nativo no Ranking + Fotos e Banner Reais no App',
        descricao:
          'Toque em qualquer estudante no Ranking ou no Radar de Estudos para abrir o Mini-Perfil completo com banner, foto, patente, insígnias, concursos alvo e botões de Adicionar Amigo ou Conversar. Também corrigimos a exibição de fotos e banners salvos no Perfil e no Dock.',
        tag: 'Perfil & Ranking',
      },
      {
        id: 'app-antifarm-cronometro-estudo',
        tipo: 'melhoria',
        titulo: 'Proteção Anti-Farm Real no Cronômetro do App',
        descricao:
          'Alinhamos o rastreamento de tempo de estudo do app Android às mesmas regras justas do site: o tempo só conta automaticamente em telas reais de estudo com atividade ativa, pausando ao sair da tela, ficar 2 minutos ocioso ou minimizar o aplicativo.',
        tag: 'Estudo Justo',
      },
      {
        id: 'fix-dynamic-island-chat-suporte-mobile',
        tipo: 'correcao',
        titulo: 'Correção do Dynamic Island, Tela do Chat e Suporte no Celular',
        descricao:
          'Ancoramos o Dynamic Island corretamente no topo logo abaixo da barra do aplicativo, eliminamos a tela preta ao abrir conversas no Chat no celular, aprimoramos a navegação do Suporte no mobile e corrigimos a barra de progresso de XP e a Projeção de Nota.',
        tag: 'Estabilidade Mobile',
      },
    ],
  },
  {
    versao: '3.11.0',
    dataLancamento: '2026-12-27T14:40:00-03:00',
    titulo: 'Novo Visual do App Android, Dock Flutuante, Paridade Total & Notificações Nativas',
    resumo:
      'Grande evolução do aplicativo Android da BatCaverna: nova barra inferior flutuante em cápsula com animação deslizante fluida e todas as seções da plataforma, logo oficial e identidade alinhada ao site, módulos nativos de Revisões Espaçadas, Caderno de Erros, Bizus e Cronômetro de Estudo ao vivo, notificações nativas no celular quando amigos começam a estudar e salvamento de senhas pela Conta Google.',
    destaque: false,
    impacto: 'minor',
    classificacao: 'grande',
    alteracoes: [
      {
        id: 'app-floating-pill-dock-identidade',
        tipo: 'novo',
        titulo: 'Dock Flutuante em Cápsula com Animação Spring & Logo Oficial',
        descricao:
          'Substituímos a barra fixa por um dock flutuante moderno com indicador deslizante animado, avatar no Perfil, contador de revisões, rolagem horizontal com acesso a todas as seções da plataforma e correção definitiva do desalinhamento de texto nas abas. A tela de abertura, o login e o cabeçalho agora exibem a logo oficial da BatCaverna.',
        tag: 'Visual & UX Android',
      },
      {
        id: 'app-paridade-web-modulos-nativos',
        tipo: 'novo',
        titulo: 'Revisões Espaçadas, Caderno de Erros, Bizus & Histórico de Simulados no App',
        descricao:
          'Chegaram ao aplicativo Android as telas nativas completas de Revisões Espaçadas (SRS), Caderno de Erros com Raio-X e anotações pessoais, Bizus com favoritos, Cronômetro de Estudo com Radar do Esquadrão ao vivo, Histórico de Simulados contra a nota de corte, filtros avançados com contestação de gabarito e capas oficiais dos 9 concursos.',
        tag: 'Paridade Mobile',
      },
      {
        id: 'app-notificacoes-nativas-android',
        tipo: 'novo',
        titulo: 'Notificações Nativas no Celular (Android 13+)',
        descricao:
          'Agora você recebe alertas diretamente na barra de notificações do Android quando amigos entram em combate nos estudos ou chegam avisos importantes, com canais configuráveis e ação rápida "Entrar em Combate" ao tocar na notificação.',
        tag: 'Notificações Nativas',
      },
      {
        id: 'app-google-password-manager',
        tipo: 'melhoria',
        titulo: 'Salvamento e Preenchimento de Senhas pela Conta Google',
        descricao:
          'Integrado ao Gerenciador de Senhas do Google e Autofill do Android: ao entrar ou criar conta, você pode salvar seu e-mail e senha na sua Conta Google para preencher tudo automaticamente nas próximas visitas.',
        tag: 'Login & Praticidade',
      },
    ],
  },
  {
    versao: '3.10.2',
    dataLancamento: '2026-12-27T10:30:00-03:00',
    titulo: 'App Android 100% Nativo (Fase 1) & Blindagem Geral de Segurança',
    resumo:
      'Estreia do novo aplicativo Android nativo da BatCaverna construído em Kotlin e Jetpack Compose — muito mais rápido, com navegação por abas nativa, zoom com pinça nas figuras das provas e feedback tátil — além de uma rodada completa de reforço de segurança nas contas, sessões e APIs.',
    destaque: false,
    impacto: 'minor',
    classificacao: 'atualizacao',
    alteracoes: [
      {
        id: 'app-android-nativo-fase1',
        tipo: 'novo',
        titulo: 'Novo Aplicativo Android 100% Nativo (Kotlin + Jetpack Compose)',
        descricao:
          'O aplicativo deixou de ser apenas um espelhamento do site e agora traz telas nativas fluidas para Login/Cadastro, Dashboard, Banco de Questões com zoom por pinça e vibração tátil, Simulados cronometrados com TRI, Ranking, Concursos e Perfil com sessão criptografada no aparelho.',
        tag: 'App Android Nativo',
      },
      {
        id: 'blindagem-sessao-seguranca',
        tipo: 'melhoria',
        titulo: 'Blindagem Avançada de Conta, Sessões e Privacidade',
        descricao:
          'Reforçamos a proteção dos cookies de sessão, rotação automática de tokens, validação de origem nas requisições, proteção extra contra conteúdo malicioso em figuras e atualização das bibliotecas centrais da plataforma.',
        tag: 'Segurança & Privacidade',
      },
    ],
  },
  {
    versao: '3.10.1',
    dataLancamento: '2026-12-26T11:25:00-03:00',
    titulo: 'Navegação Ultra-Estável, Dashboard Realista & Chat Otimizado',
    resumo:
      'Correção definitiva do erro ao trocar de página após estudar, projeção de nota de corte e conselhos 100% baseados em dados reais (com estados vazios honestos para quem está começando), avisos amigáveis para concursos em preparação e otimização completa do Chat com paginação e digitação fluida.',
    destaque: false,
    impacto: 'patch',
    classificacao: 'pequena',
    alteracoes: [
      {
        id: 'fix-navegacao-sessao-estudo',
        tipo: 'correcao',
        titulo: 'Correção do Erro ao Trocar de Página & Ganho de Velocidade',
        descricao:
          'Eliminamos o conflito no rastreador de sessão de estudo que causava lentidão e exibia a tela "Tentar Novamente" ao sair de Questões/Simulados/Trilhas para o Dashboard ou Chat, além de adicionar cancelamento automático de requisições pendentes e recuperação inteligente pós-deploy.',
        tag: 'Estabilidade & Performance',
      },
      {
        id: 'dashboard-nota-corte-realista',
        tipo: 'melhoria',
        titulo: 'Dashboard e Projeção de Nota de Corte Mais Realistas',
        descricao:
          'Quem ainda não resolveu suas primeiras 15 questões em um concurso agora vê um estado inicial transparente com barra de progresso em vez de estimativas fictícias, além de conselhos alinhados ao histórico real de questões, simulados e revisões.',
        tag: 'Dashboard & Diagnóstico',
      },
      {
        id: 'chat-paginacao-performance',
        tipo: 'melhoria',
        titulo: 'Chat Mais Rápido com Paginação e Reenvio em Falha',
        descricao:
          'Isolamos o campo de digitação da lista de mensagens (zero travamentos ao digitar no celular), adicionamos carregamento de mensagens anteriores com preservação do scroll, trava contra envio duplicado e botão para reenviar em caso de queda de conexão.',
        tag: 'Chat & Squad',
      },
      {
        id: 'concursos-em-construcao-limpeza',
        tipo: 'correcao',
        titulo: 'Avisos Amigáveis para Concursos em Preparação & Limpeza Interna',
        descricao:
          'Concursos cujo banco oficial de questões ainda está em construção exibem aviso claro de "Em breve" sem telas quebradas, e removemos bibliotecas e arquivos não utilizados para deixar a plataforma mais leve.',
        tag: 'Concursos & Otimização',
      },
    ],
  },
  {
    versao: '3.10.0',
    dataLancamento: '2026-12-25T21:20:00-03:00',
    titulo: 'Arsenal Completo EsPCEx (1.196 Questões + 250 Figuras Reais) & Turbo de Velocidade',
    resumo:
      'Grande reforço no Banco de Questões: chegaram todas as 12 provas oficiais da EsPCEx (2015 a 2026) com 1.196 questões oficiais verificadas, 250 gráficos, mapas, circuitos e imagens reais com zoom em tela cheia e remoção das antigas questões genéricas. Além disso, aplicamos um pacote completo de otimização de velocidade, estabilidade e correções em toda a plataforma.',
    destaque: true,
    impacto: 'major',
    classificacao: 'grande',
    alteracoes: [
      {
        id: 'banco-espcex-2015-2026',
        tipo: 'novo',
        titulo: '1.196 Questões Oficiais da EsPCEx (2015–2026)',
        descricao:
          'Todas as 12 provas oficiais da EsPCEx (1º e 2º dia) foram integradas com texto-base completo, enunciados, alternativas e gabarito oficial definitivo em Português (239), Matemática (239), Geografia (144), Química (144), Inglês (144), Física (143) e História (143), substituindo integralmente as antigas questões genéricas.',
        tag: 'EsPCEx & Banco de Questões',
      },
      {
        id: 'figuras-reais-lightbox-zoom',
        tipo: 'novo',
        titulo: '250 Figuras, Gráficos e Mapas Reais com Zoom em Tela Cheia',
        descricao:
          'As questões com gráficos, funções, circuitos, mapas e tirinhas agora exibem imagens reais recortadas em alta nitidez (WebP ultraleve) no Banco de Questões, Simulados, Caderno de Erros e Revisões — basta clicar na figura para ampliar em tela cheia.',
        tag: 'Figuras & Visualização',
      },
      {
        id: 'turbo-velocidade-performance',
        tipo: 'melhoria',
        titulo: 'Plataforma Mais Rápida e Responsiva',
        descricao:
          'Otimizamos o carregamento de fontes, reduzimos o tráfego de dados das listagens, paralelizamos consultas no servidor, eliminamos requisições duplicadas de notificações e adicionamos novos índices no banco para respostas muito mais rápidas.',
        tag: 'Velocidade & Performance',
      },
      {
        id: 'correcoes-perfil-simulado-matematica',
        tipo: 'correcao',
        titulo: 'Correções em Simulados, Fórmulas Matemáticas, Perfil & Segurança',
        descricao:
          'Corrigido o contador de questões resolvidas no Perfil, a revisão pós-simulado com alternativas e figuras, o filtro por dia de prova e blocos oficiais da EsPCEx, a renderização de valores monetários (R$) e matrizes em fórmulas matemáticas, além de reforços gerais de segurança no site e no app Android.',
        tag: 'Estabilidade & Segurança',
      },
    ],
  },
  {
    versao: '3.9.0',
    dataLancamento: '2026-11-24T22:00:00-03:00',
    titulo: 'Chute Consciente, Flashcards no Caderno, Modo Zen & Retomada na Nuvem',
    resumo:
      'Evolução tática no treino de questões e simulados: agora acertos no chute vão automaticamente para sua Revisão Espaçada e Caderno de Erros, o Caderno ganhou modo Flashcards e status SRS em tempo real, Simulados contam com Sprint Tático (5 questões/10 min) e retomada automática na nuvem, além do Modo Zen anti-distração e melhorias no Player e Ranking.',
    destaque: true,
    impacto: 'major',
    classificacao: 'grande',
    alteracoes: [
      {
        id: 'chute-consciente-srs',
        tipo: 'novo',
        titulo: 'Chute Consciente Integrado à Revisão Espaçada',
        descricao:
          'Marque "Chutei / Incerteza" ao responder no Banco de Questões: mesmo se acertar a letra, a questão entra no ciclo de revisão espaçada e aparece no seu Caderno de Erros para consolidar o conteúdo de verdade.',
        tag: 'Banco de Questões & Revisões',
      },
      {
        id: 'flashcards-status-caderno',
        tipo: 'novo',
        titulo: 'Modo Flashcards e Status SRS no Caderno de Erros',
        descricao:
          'Pratique seus erros no novo modal interativo de Flashcards (enunciado na frente e resposta no verso), acompanhe os selos da Revisão Espaçada em cada item e abra exatamente a questão desejada no Banco.',
        tag: 'Caderno de Erros',
      },
      {
        id: 'sprint-tatico-nuvem-simulado',
        tipo: 'novo',
        titulo: 'Sprint Tático, Retomada na Nuvem & Refazer Erros da Prova',
        descricao:
          'Novo treino rápido de 5 questões em 10 minutos no Dashboard e Simulados, botão para refazer na hora apenas os erros da prova recém-finalizada e recuperação automática em nuvem se fechar o app no meio do simulado.',
        tag: 'Simulados',
      },
      {
        id: 'modo-zen-meta-semanal',
        tipo: 'novo',
        titulo: 'Modo Zen Imersivo & Meta Semanal de Questões',
        descricao:
          'Ative o Modo Zen durante questões ou simulados para ocultar barras laterais e manter foco máximo, e configure sua meta semanal de questões com barra de acompanhamento em Progresso.',
        tag: 'Foco & Progresso',
      },
      {
        id: 'player-ranking-revisoes-fix',
        tipo: 'correcao',
        titulo: 'Ajustes no Player, Questão do Dia, Revisões & Velocidade',
        descricao:
          'Corrigido o fim de fila quando o modo repetir está desligado, liberação de capas no player, sincronização com YouTube, importação paralela de playlists do Spotify, link direto da Questão do Dia, contadores das revisões e cache inteligente no Ranking.',
        tag: 'Estabilidade & Velocidade',
      },
    ],
  },
  {
    versao: '3.8.0',
    dataLancamento: '2026-11-23T20:35:00-03:00',
    titulo: 'Novo Caderno de Erros, Central de Suporte Privada, Modo Playlist & Leitura Confortável',
    resumo:
      'Grande evolução na experiência de estudo: Caderno de Erros completamente transformado em um cockpit de diagnóstico dos seus pontos fracos, abertura imersiva de playlists com capas dedicadas, nova Central de Suporte 100% privada com protocolo exclusivo, conforto visual no texto base das questões e otimização no chat.',
    destaque: true,
    impacto: 'major',
    classificacao: 'grande',
    alteracoes: [
      {
        id: 'caderno-erros-cockpit',
        tipo: 'novo',
        titulo: 'Diagnóstico Inteligente no Caderno de Erros',
        descricao:
          'O Caderno de Erros agora funciona como uma central de superação: veja exatamente as matérias e assuntos onde você mais erra, gráficos de vulnerabilidade e atalhos para treinar e eliminar cada falha.',
        tag: 'Caderno de Erros',
      },
      {
        id: 'central-suporte-privada',
        tipo: 'novo',
        titulo: 'Central de Suporte e Tickets 100% Privada',
        descricao:
          'Canal de atendimento exclusivo entre você e o Comando. Cada chamado conta com número de protocolo individual (#TKT), acompanhamento de respostas em tempo real e opção de marcar como resolvido.',
        tag: 'Suporte & Atendimento',
      },
      {
        id: 'playlists-estilo-abertura',
        tipo: 'novo',
        titulo: 'Playlists com Capa e Visualização Imersiva',
        descricao:
          'Agora você pode abrir suas playlists para conferir todas as faixas com arte de capa individual, adicionar foto de capa personalizada à playlist e navegar de maneira fluida e organizada.',
        tag: 'Música & Foco',
      },
      {
        id: 'texto-base-leitura-agradavel',
        tipo: 'melhoria',
        titulo: 'Leitura Confortável do Texto Base',
        descricao:
          'Textos de apoio e interpretação com tipografia ampliada para evitar o cansaço visual em questões longas, com opção inteligente de recolher/expandir para não ocupar a tela.',
        tag: 'Banco de Questões & Simulados',
      },
      {
        id: 'chat-visual-e-desempenho',
        tipo: 'melhoria',
        titulo: 'Chat Mais Rápido e Visual Renovado',
        descricao:
          'Visual aprimorado nas conversas com amigos e esquadrões, balões mais nítidos e sistema inteligente de sincronização que consome menos dados e bateria.',
        tag: 'Comunicação',
      },
      {
        id: 'feedback-novo-formato',
        tipo: 'melhoria',
        titulo: 'Acompanhamento de Feedbacks e Sugestões',
        descricao:
          'Interface renovada para enviar e acompanhar suas ideias, relatos e depoimentos com status de leitura e visualização prévia em tempo real.',
        tag: 'Plataforma',
      },
      {
        id: 'dynamic-island-refinado',
        tipo: 'melhoria',
        titulo: 'Dynamic Island e Controles de Áudio',
        descricao:
          'Design mais refinado dos controles no player do topo, mantendo o visual tático e responsivo para celular e computador.',
        tag: 'Interface & Design',
      },
    ],
  },
  {
    versao: '3.7.5',
    dataLancamento: '2026-11-05T15:20:00-03:00',
    titulo: 'Treino Focado em Pontos Fracos, Boletim de Desempenho & Filtros Inteligentes',
    resumo:
      'Superação de pontos fracos com modo de treino direcionado no Banco de Questões, sincronização automática de filtros por assunto e concurso, e novo Boletim de Desempenho com taxa de aproveitamento, diagnóstico pedagógico e gabarito explicadinho inline.',
    destaque: true,
    impacto: 'minor',
    classificacao: 'atualizacao',
    alteracoes: [
      {
        id: 'treino-focado-ponto-fraco',
        tipo: 'novo',
        titulo: 'Modo de Treino Focado no Ponto Fraco',
        descricao:
          'Ao clicar para resolver questões de um assunto fraco no radar, o Banco de Questões agora ativa um modo de treino exclusivo com banner de acompanhamento, contagem de questões disponíveis daquele assunto no concurso e botão para encerramento de sessão com diagnóstico.',
        tag: 'Radar & Questões',
      },
      {
        id: 'boletim-desempenho-sessao',
        tipo: 'novo',
        titulo: 'Boletim de Desempenho e Revisão Detalhada',
        descricao:
          'Novo relatório pós-treino exibindo a taxa de aproveitamento no assunto, status de superação do ponto fraco, tempo total e XP de combate ganho, além do detalhamento de cada questão com acesso direto ao gabarito comentado passo a passo.',
        tag: 'Pedagogia & Análise',
      },
      {
        id: 'correcao-filtros-radar-questoes',
        tipo: 'correcao',
        titulo: 'Sincronização Precisa dos Filtros de Assunto',
        descricao:
          'Correção na transmissão de parâmetros da URL para o Banco de Questões, garantindo que o concurso, a matéria e o assunto específico sejam aplicados imediatamente sem carregar questões desnecessárias.',
        tag: 'Banco de Questões',
      },
    ],
  },
  {
    versao: '3.7.4',
    dataLancamento: '2026-10-31T22:00:00-03:00',
    titulo: 'Simulados Modelo Real de Concurso, TRI por Área & Blindagem no Suporte',
    resumo:
      'Reestruturação completa dos simulados com fidelidade absoluta aos editais de cada concurso (ENEM Dia 1/Dia 2, EEAR 96/48 questões, ESA e militares), cálculo do TRI calibrado por área de conhecimento, navegador agrupado e blindagem de segurança no suporte a tickets.',
    destaque: true,
    impacto: 'minor',
    classificacao: 'atualizacao',
    alteracoes: [
      {
        id: 'simulados-modelo-oficial-concursos',
        tipo: 'novo',
        titulo: 'Fidelidade Absoluta aos Editais dos Concursos',
        descricao:
          'Simulados estruturados estritamente pelo modelo real da banca: ENEM dividido em Dia 1 (45 Linguagens com as 5 primeiras de Inglês + 45 Humanas) e Dia 2 (45 Natureza + 45 Matemática), EEAR com opções de prova completa (96 questões, 24 de cada) e reduzida (48 questões, 12 de cada), além de quotas oficiais para ESA, EsPCEx, EPCAR, Colégio Naval e demais escolas.',
        tag: 'Simulados & Editais',
      },
      {
        id: 'tri-enem-calibrado-por-area',
        tipo: 'melhoria',
        titulo: 'Balanceamento de Dificuldade e TRI por Área de Conhecimento',
        descricao:
          'A proporção de questões fáceis, médias e difíceis para a régua do TRI agora é processada de forma independente por área do conhecimento no ENEM, impedindo distorções na curva de proficiência e mantendo as quotas exatas de cada matéria.',
        tag: 'Pedagogia & TRI',
      },
      {
        id: 'navegador-tatico-blocos',
        tipo: 'melhoria',
        titulo: 'Navegador de Questões por Área Oficial',
        descricao:
          'Durante a execução do simulado, o mapa de questões e o cabeçalho tático exibem a área de conhecimento ativa e organizam o salto rápido entre os blocos oficiais da prova.',
        tag: 'UX & Simulados',
      },
      {
        id: 'suporte-blindagem-seguranca',
        tipo: 'correcao',
        titulo: 'Blindagem e Isolamento Estrito no Atendimento',
        descricao:
          'Verificação de autenticação reforçada no banco de dados e proteção total contra enumeração (IDOR) na Central de Suporte, garantindo isolamento absoluto e privacidade de cada chamado.',
        tag: 'Segurança & Privacidade',
      },
    ],
  },
  {
    versao: '3.7.3',
    dataLancamento: '2026-10-30T18:35:00-03:00',
    titulo: 'Dynamic Island Foco Puro: Cronômetro Ativo & Experiência Minimalista sem Widgets',
    resumo:
      'Aprimoramento do Dynamic Island com contagem e avanço contínuo do cronômetro da música, eliminação total do player flutuante no canto e operação do motor de áudio 100% invisível em segundo plano.',
    destaque: true,
    impacto: 'patch',
    classificacao: 'pequena',
    alteracoes: [
      {
        id: 'dynamic-island-cronometro-ativo',
        tipo: 'correcao',
        titulo: 'Cronômetro & Progresso Ativos no Dynamic Island',
        descricao:
          'Correção do cronômetro congelado: o tempo decorrido e a barra de progresso agora avançam segundo a segundo com precisão milimétrica, sincronizados à duração real da música.',
        tag: 'Player & UI',
      },
      {
        id: 'remocao-widget-canto-player',
        tipo: 'melhoria',
        titulo: 'Foco Visual Exclusivo no Dynamic Island',
        descricao:
          'Remoção completa do mini-player flutuante do canto da tela. O áudio do YouTube toca em segundo plano de forma 100% invisível, mantendo o ambiente de estudo limpo e focado.',
        tag: 'Design & UX',
      },
    ],
  },
  {
    versao: '3.7.2',
    dataLancamento: '2026-10-30T17:58:00-03:00',
    titulo: 'Motor YouTube Global Desacoplado, Resolução de Faixas Privadas & Criação Ágil de Playlists',
    resumo:
      'Solução definitiva para reprodução de áudio e vídeo do YouTube sem engasgos ou pausas em segundo plano, desacoplamento do iframe para o AppShell com Picture-in-Picture moderno, isolamento estrito de músicas pessoais por usuário e criação instantânea de playlists a partir da busca do YouTube.',
    destaque: true,
    impacto: 'patch',
    classificacao: 'pequena',
    alteracoes: [
      {
        id: 'motor-youtube-global-appshell',
        tipo: 'correcao',
        titulo: 'Motor Global de Reprodução do YouTube',
        descricao:
          'O iframe do YouTube foi migrado para o AppShell com persistência em todas as rotas privadas. Fim dos bloqueios de autoplay ou interrupção do áudio por reconciliação do React ou throttling do navegador.',
        tag: 'Áudio & Estudo',
      },
      {
        id: 'isolamento-privacidade-musicas',
        tipo: 'melhoria',
        titulo: 'Privacidade Rigorosa do Acervo Pessoal',
        descricao:
          'Limpeza de faixas genéricas sem dono e garantia de que cada música importada pertence exclusivamente à conta do aluno, sem jamais vazar para outros estudantes.',
        tag: 'Privacidade',
      },
      {
        id: 'playlists-instantaneas-youtube',
        tipo: 'novo',
        titulo: 'Criar Playlists no Modal do YouTube',
        descricao:
          'Agora é possível criar novas playlists instantaneamente direto nos resultados de busca do YouTube ou no menu do acervo, organizando trilhas de estudo com 1 clique.',
        tag: 'Playlists',
      },
    ],
  },
  {
    versao: '3.7.1',
    dataLancamento: '2026-10-29T21:55:00-03:00',
    titulo: 'Trilha Sonora Turbo: Player YouTube Contínuo, Biblioteca Pessoal Privada & Criador de Playlists',
    resumo:
      'Reformulação completa da Central de Música da BatCaverna: áudio contínuo sem travamentos ou pausas em navegadores e WebView, isolamento de privacidade total no acervo pessoal de cada aluno, sincronização automática de playlists públicas do Spotify com o YouTube e novo gestor ágil de playlists de estudo.',
    destaque: true,
    impacto: 'patch',
    classificacao: 'pequena',
    alteracoes: [
      {
        id: 'player-youtube-continuo',
        tipo: 'correcao',
        titulo: 'Reprodução Contínua sem Congelamento',
        descricao:
          'Eliminação do throttling de renderização em Chromium e Android WebView: áudio do YouTube toca continuamente em segundo plano sem pausas enquanto o aluno estuda, com suporte a Shorts, vídeos ao vivo e opção de mini-player flutuante para assistir ao clipe.',
        tag: 'Player & Áudio',
      },
      {
        id: 'acervo-privado-aluno',
        tipo: 'novo',
        titulo: 'Acervo de Músicas Privado & Pessoal',
        descricao:
          'Agora cada estudante possui sua própria biblioteca isolada: as músicas importadas por você ficam visíveis exclusivamente na sua conta, além de manter o acesso às faixas clássicas de foco da BatCaverna.',
        tag: 'Privacidade & Estudo',
      },
      {
        id: 'criador-playlists-agil',
        tipo: 'novo',
        titulo: 'Gestor Ágil de Playlists de Foco',
        descricao:
          'Crie playlists personalizadas para cada momento de estudo diretamente do acervo, da busca do YouTube ou do card da playlist, com seleção rápida e remoção de faixas.',
        tag: 'Playlists',
      },
      {
        id: 'importador-spotify-turbo',
        tipo: 'melhoria',
        titulo: 'Importação Inteligente do Spotify',
        descricao:
          'Ao colar o link de uma playlist pública do Spotify, o sistema localiza automaticamente as versões completas no YouTube para tocar cada faixa na íntegra sem cortes.',
        tag: 'Integrações',
      },
    ],
  },
  {
    versao: '3.7.0',
    dataLancamento: '2026-10-29T20:30:00-03:00',
    titulo: 'Simulados Multidias Calibrados, Motor TRI Oficial (INEP) & Filtro de Questões Inéditas',
    resumo:
      'Grande evolução na engine de simulados da BatCaverna: Separação fidedigna dos dias de prova em concursos com etapas distintas (ENEM Dia 1 e Dia 2, Colégio Naval Dia 1 e Dia 2, EFOMM e EsPCEx), cálculo de proficiência por Teoria de Resposta ao Item (TRI) oficial com modelo logístico 3PL e termômetro de coerência pedagógica, além de seletor inteligente de questões inéditas para eliminar repetições.',
    destaque: true,
    impacto: 'minor',
    classificacao: 'grande',
    alteracoes: [
      {
        id: 'simulado-multidias-enem',
        tipo: 'novo',
        titulo: 'Divisão Multidias Calibrada por Concurso',
        descricao:
          'Separação rigorosa das matérias de cada dia de prova oficial: ENEM Dia 1 (45 Humanas + 45 Linguagens) e ENEM Dia 2 (45 Matemática + 45 Natureza: Física, Química e Biologia) sem vazamento ou mistura de disciplinas, além de suporte aos 2 dias de Colégio Naval, EFOMM e EsPCEx.',
        tag: 'Simulados & Editais',
      },
      {
        id: 'motor-tri-enem-inep',
        tipo: 'novo',
        titulo: 'Motor TRI Oficial (Teoria de Resposta ao Item - 3PL)',
        descricao:
          'Implementação do algoritmo logístico de 3 parâmetros (discriminação, dificuldade e acerto ao acaso) calibrado nas escalas reais do INEP. Inclui análise de coerência pedagógica de Guttman, penalizando acertos erráticos por chute e valorizando a consistência do candidato.',
        tag: 'Inteligência de Estudo',
      },
      {
        id: 'filtro-questoes-ineditas',
        tipo: 'novo',
        titulo: 'Modo Questões Inéditas sem Repetição',
        descricao:
          'Opção "✨ Apenas questões inéditas" na tela de configuração do simulado, consultando o histórico de resolução do aluno e priorizando apenas itens que ele nunca realizou antes.',
        tag: 'Customização',
      },
      {
        id: 'diagnostico-tri-desempenho',
        tipo: 'melhoria',
        titulo: 'Painel de Diagnóstico TRI & Coerência Pedagógica',
        descricao:
          'Após finalizar o simulado, visualização detalhada da nota TRI por área do conhecimento (Matemática, Natureza, Humanas e Linguagens), medição de coerência e gráficos de evolução.',
        tag: 'Resultados & Métricas',
      },
    ],
  },
  {
    versao: '3.6.1',
    dataLancamento: '2026-10-29T19:00:00-03:00',
    titulo: 'Simulados Reais por Concurso & Balanceamento Inteligente Anti-Monopólio',
    resumo:
      'Evolução completa do motor de simulados da BatCaverna: Provas oficiais reais calibradas especificamente para cada banca (EEAR, ESA, EPCAr, Colégio Naval, EFOMM, EsPCEx, ENEM, EAM), descarte da redação para foco total na prova objetiva cronometrada, motor matemático de balanceamento com regra anti-monopólio que garante a presença de fáceis, médias e difíceis, controle total de dificuldade pelo estudante e diagnóstico de desempenho revelado exclusivamente após o término.',
    destaque: true,
    impacto: 'minor',
    classificacao: 'atualizacao',
    alteracoes: [
      {
        id: 'simulados-formato-real-bancas',
        tipo: 'novo',
        titulo: 'Simulado Real com Formato Oficial de Cada Banca',
        descricao:
          'Calibração exata das provas oficiais de cada concurso: EEAR (96 questões em 4h20min), ESA (50 questões em 4h00min), EPCAr (48 questões em 5h20min), Colégio Naval (90 questões em 5h00min), EFOMM (80 questões em 4h00min), EsPCEx (100 questões em 4h30min) e ENEM (90 questões em 5h00min ou Maratona de 180 questões). A redação é descartada no simulado para garantir foco 100% nas questões objetivas sob tempo de prova real.',
        tag: 'Simulados & Editais',
      },
      {
        id: 'motor-balanceamento-antimonopolio',
        tipo: 'novo',
        titulo: 'Motor de Balanceamento Anti-Monopólio',
        descricao:
          'Algoritmo matemático que garante que o sistema nunca selecione apenas questões fáceis, apenas médias ou apenas difíceis. Distribuição padrão de concurso (~30% Fácil, ~50% Médio e ~20% Difícil) assegurando que todas as faixas de complexidade estejam representadas.',
        tag: 'Inteligência de Estudo',
      },
      {
        id: 'configuracao-dificuldade-aluno',
        tipo: 'melhoria',
        titulo: 'Configurabilidade Total de Dificuldade pelo Aluno',
        descricao:
          'Seletor intuitivo permitindo escolher entre o Balanceamento Real da Banca (recomendado), Foco em Fáceis (aquecimento/agilidade), Foco em Médias (padrão de corte), Foco em Difíceis (critério de desempate) ou Dosagem Manual via sliders de porcentagem.',
        tag: 'Customização',
      },
      {
        id: 'blindagem-diagnostico-pos-prova',
        tipo: 'melhoria',
        titulo: 'Blindagem de Gabarito & Diagnóstico Pós-Prova Aprofundado',
        descricao:
          'Gabarito 100% oculto durante o exame com indicadores neutros no mapa de questões. Após a entrega da prova, o aluno visualiza análise gráfica de acertos por dificuldade, desempenho por matéria, comparação com a nota de corte histórica e resolução passo a passo comentada.',
        tag: 'Resultados & Métricas',
      },
    ],
  },
  {
    versao: '3.6.0',
    dataLancamento: '2026-10-19T18:25:00-03:00',
    titulo: 'Arsenal de Redação Militar, Metas Oficiais, Áudio Clássico & Dynamic Island',
    resumo:
      'Grande evolução na BatCaverna: Novos Temas Oficiais e Bizus de Conectivos para Redação Militar (ESA, EsPCEx, AFA, EPCAR, CN), Metas de Corte e Critérios Oficiais dos Concursos Militares, Streaming de Música Clássica de domínio público para foco profundo, Dynamic Island reposicionada no topo mobile e blindagem de alta estabilidade.',
    destaque: true,
    impacto: 'minor',
    classificacao: 'grande',
    alteracoes: [
      {
        id: 'redacao-militar-temas-conectivos',
        tipo: 'novo',
        titulo: 'Arsenal de Redação Militar & Bizus de Conectivos',
        descricao:
          'Adição de 11 temas oficiais recentes das Forças Armadas (ESA, EsPCEx, AFA, EPCAR e Colégio Naval), seletor com chips de bancas, contador em tempo real com validação de 4 parágrafos e guia tático interativo de conectivos e macroestrutura dissertativa.',
        tag: 'Redação Militar',
      },
      {
        id: 'metas-corte-oficiais-concursos',
        tipo: 'melhoria',
        titulo: 'Metas de Corte & Critérios Oficiais dos Concursos',
        descricao:
          'Atualização e calibração das notas de corte e regras eliminatórias por matéria com base nos editais mais recentes: ESA (Masc vs Fem, mínimo 50% e redação 5.0), EEAR (BCT vs Não-BCT, média 5.0), EsPCEx, AFA, EPCAR, Colégio Naval, EFOMM, EAM, IME, ITA e ENEM.',
        tag: 'Metas & Concursos',
      },
      {
        id: 'musica-classica-streaming-playlists',
        tipo: 'melhoria',
        titulo: 'Player de Áudio Clássico & Criação Rápida de Playlists',
        descricao:
          'Inserção de 10 faixas de música clássica para estudo em alta definição (Bach, Beethoven, Debussy, Chopin) via streaming nativo HTML5 sem bloqueios de terceiros, sincronização instantânea na aba de playlists e criação ágil de playlist direto pelo menu da música.',
        tag: 'Música & Foco',
      },
      {
        id: 'dynamic-island-mobile-topo',
        tipo: 'melhoria',
        titulo: 'Dynamic Island no Topo da Tela Mobile',
        descricao:
          'Reposicionamento da Ilha Dinâmica para o topo da tela em dispositivos móveis, eliminando sobreposições com a barra de navegação inferior e oferecendo modo minimizado compacto sem obstruir os menus.',
        tag: 'Interface & Mobile',
      },
      {
        id: 'blindagem-anti-pausa-banco',
        tipo: 'melhoria',
        titulo: 'Alta Disponibilidade & Estabilidade Contínua',
        descricao:
          'Otimização profunda de performance e conectividade com o banco de dados em nuvem, garantindo disponibilidade 24/7 ininterrupta para seus estudos.',
        tag: 'Estabilidade',
      },
    ],
  },
  {
    versao: '3.5.0',
    dataLancamento: '2026-10-10T21:30:00-03:00',
    titulo: 'Caderno de Erros Impecável, Filtro por Assuntos & Booster 1.2x',
    resumo:
      'Evolução tática com reconstrução total do Caderno de Erros (comparativo de respostas e correção KaTeX), filtro de questões por assunto dinâmico, Booster 1.2x com temporizador de foco em dupla e arsenal de Bizus com tags do ENEM.',
    destaque: false,
    impacto: 'minor',
    classificacao: 'grande',
    alteracoes: [
      {
        id: 'caderno-erros-impecavel-comparativo',
        tipo: 'melhoria',
        titulo: 'Caderno de Erros Impecável & Comparativo Visual',
        descricao:
          'Visualização direta da resposta que você errou versus o gabarito oficial em verde, atalho para refazer a questão no banco e correção definitiva de expressões matemáticas com KaTeX.',
        tag: 'Caderno & Erros',
      },
      {
        id: 'filtro-questoes-por-assunto',
        tipo: 'novo',
        titulo: 'Filtro Dinâmico de Questões por Assunto',
        descricao:
          'Agora você pode filtrar questões de qualquer matéria por seus assuntos específicos com contagem de questões em tempo real, permitindo treino cirúrgico nas suas maiores dificuldades.',
        tag: 'Banco de Questões',
      },
      {
        id: 'booster-1-2x-amigos-temporizador',
        tipo: 'novo',
        titulo: 'Booster 1.2x de Esquadrão com Temporizador',
        descricao:
          'Estudar em dupla com seus amigos agora concede +20% de XP (1.2x) com um temporizador tático de 60 minutos por sessão, incentivando sessões intensivas e prevenindo farm infinito.',
        tag: 'Sincronia & XP',
      },
      {
        id: 'bizus-taticos-enem-tags',
        tipo: 'novo',
        titulo: 'Arsenal de Bizus Táticos com Tags do ENEM',
        descricao:
          'Adição de 10 novos bizus descontraídos e fáceis de memorizar (TRI, Escala, Crase, Conversão km/h, Bhaskara rápido, Redação nota 1000) e pílulas de palavras-chave rápidas.',
        tag: 'Bizus & Dicas',
      },
      {
        id: 'suporte-musica-admin-melhorias',
        tipo: 'melhoria',
        titulo: 'Reconstrução do Suporte e Melhorias de Música e Admin',
        descricao:
          'Suporte reformulado no formato de chat militar moderno, termo "Adicionar" intuitivo para músicas e playlists, e painel de moderação com contestações de gabarito simplificadas.',
        tag: 'Plataforma & UX',
      },
    ],
  },
  {
    versao: '3.4.0',
    dataLancamento: '2026-10-09T20:30:00-03:00',
    titulo: 'Trilha Sonora Tática, Chat Datado & Blindagem de Segurança',
    resumo:
      'Integração musical completa com importação de playlists do Spotify e busca no YouTube, novo chat militar com histórico datado, fluxo de recuperação visual de conta e blindagem total de segurança.',
    destaque: false,
    impacto: 'minor',
    classificacao: 'grande',
    alteracoes: [
      {
        id: 'trilha-sonora-spotify-youtube',
        tipo: 'novo',
        titulo: 'Arsenal Musical: Importação do Spotify e Busca no YouTube',
        descricao:
          'Agora você pode importar suas playlists públicas do Spotify ou pesquisar qualquer música no YouTube diretamente pelo app e adicionar à sua playlist pessoal da BatCaverna.',
        tag: 'Música & Foco',
      },
      {
        id: 'chat-militar-datado',
        tipo: 'melhoria',
        titulo: 'Chat Militar com Mensagens Datadas',
        descricao:
          'Novo agrupamento cronológico de mensagens com separadores de data e horário refinados para facilitar o acompanhamento dos estudos com seus colegas de esquadrão.',
        tag: 'Chat & Squad',
      },
      {
        id: 'recuperacao-senha-aprimorada',
        tipo: 'melhoria',
        titulo: 'Recuperação Visual de Senha com Alerta Anti-Spam',
        descricao:
          'Interface aprimorada com logotipo oficial da BatCaverna, orientações claras de entrega na caixa de Spam e envio seguro de códigos numéricos de 6 dígitos sem expor dados no título.',
        tag: 'Acesso & Segurança',
      },
      {
        id: 'blindagem-appsec-sessao',
        tipo: 'melhoria',
        titulo: 'Blindagem de Sessão e Hardening Mobile',
        descricao:
          'Rotação contínua de refresh tokens (RFC 6749) com detecção de reuso, comunicação restrita a conexões criptografadas e isolamento de navegação no aplicativo.',
        tag: 'Segurança Tática',
      },
    ],
  },
  {
    versao: '3.3.2',
    dataLancamento: '2026-10-09T17:40:00-03:00',
    titulo: 'Blindagem de Acesso & Recuperação Tática de Credenciais',
    resumo:
      'Novo fluxo seguro de recuperação de conta para os alunos, entrega instantânea de tokens e códigos de autorização via e-mail oficial com layout temático da BatCaverna e melhorias na visibilidade de senhas.',
    destaque: false,
    impacto: 'patch',
    classificacao: 'atualizacao',
    alteracoes: [
      {
        id: 'recuperacao-senha-alunos',
        tipo: 'novo',
        titulo: 'Recuperação Tática de Conta e Senha',
        descricao:
          'Os alunos agora podem redefinir suas credenciais de forma rápida e segura: basta informar o e-mail cadastrado para receber um link de uso único e um código numérico de 6 dígitos de alta segurança.',
        tag: 'Segurança',
      },
      {
        id: 'emails-oficiais-batcaverna',
        tipo: 'melhoria',
        titulo: 'Notificações e E-mails Militares Tematizados',
        descricao:
          'E-mails transacionais com o brasão oficial da BatCaverna, modo escuro tático, botões de ação com destaque e avisos automáticos de segurança sempre que uma credencial for atualizada.',
        tag: 'Comunicação',
      },
      {
        id: 'alternancia-olho-senha',
        tipo: 'melhoria',
        titulo: 'Alternância de Visibilidade de Senha',
        descricao:
          'Botão integrado de exibir/ocultar senha com ícone tático em todas as telas de autenticação e redefinição para total precisão na digitação.',
        tag: 'Interface / UX',
      },
    ],
  },
  {
    versao: '3.3.1',
    dataLancamento: '2026-10-08T21:40:00-03:00',
    titulo: 'Sistema de Classificação Tática de Lançamentos',
    resumo:
      'Padronização de insígnias para cada porte de atualização: Maior Atualização (vX.0.0), Grande Atualização (v3.X.0), Atualização e Pequena Atualização (v3.5.X), com guia explicativo integrado.',
    destaque: false,
    impacto: 'patch',
    classificacao: 'pequena',
    alteracoes: [
      {
        id: 'taxonomia-lancamentos',
        tipo: 'novo',
        titulo: 'Selos de Classificação de Lançamento',
        descricao:
          'Cada versão agora conta com identificação clara de porte: Maior Atualização (exclusivo para mudanças de geração no 1º número), Grande Atualização (número central), Atualização e Pequena Atualização (último dígito).',
        tag: 'Design / UX',
      },
      {
        id: 'guia-taxonomia-versoes',
        tipo: 'melhoria',
        titulo: 'Guia Interativo de Versões',
        descricao:
          'Painel informativo demonstrando a hierarquia das versões (v3.5.4) para os alunos acompanharem a evolução do sistema.',
        tag: 'Plataforma',
      },
    ],
  },
  {
    versao: '3.3.0',
    dataLancamento: '2026-10-08T21:00:00-03:00',
    titulo: 'Central de Novidades & Sistema Inteligente de Versões',
    resumo:
      'Lançamento da página oficial de Novidades, detecção automática de melhorias perdidas para soldados que retornam à base e unificação global do controle de versões.',
    destaque: true,
    impacto: 'minor',
    classificacao: 'grande',
    alteracoes: [
      {
        id: 'novidades-page',
        tipo: 'novo',
        titulo: 'Página Dedicada /novidades',
        descricao:
          'Linha do tempo tática completa com filtros por tipo (Novos recursos, Melhorias, Correções), busca em tempo real e visualização de datas relativas.',
        tag: 'Plataforma',
      },
      {
        id: 'missed-updates-modal',
        tipo: 'novo',
        titulo: 'Detector de Atualizações Perdidas',
        descricao:
          'Se você esteve fora da BatCaverna por dias ou pulou várias versões, a plataforma detecta automaticamente e apresenta um resumo tático do que você perdeu sem interromper seus simulados.',
        tag: 'UX / Retenção',
      },
      {
        id: 'unified-version-engine',
        tipo: 'melhoria',
        titulo: 'Sincronização Unificada de Versão',
        descricao:
          'Eliminação de discrepâncias de versão entre o portal Web, o APK Android e as tabelas do banco de dados, com validação semântica semver.',
        tag: 'Core / Infra',
      },
      {
        id: 'nav-indicator-badge',
        tipo: 'melhoria',
        titulo: 'Selo Visual Indicador no Menu',
        descricao:
          'Aviso sutil e elegante na barra de navegação alertando quando há um novo lote de melhorias disponíveis.',
        tag: 'Navegação',
      },
    ],
  },
  {
    versao: '3.2.4',
    dataLancamento: '2026-10-08T18:00:00-03:00',
    titulo: 'Diagramas Geométricos Vetoriais & Estabilidade Matemática',
    resumo:
      'Renderização de figuras geométricas fiéis para EPCAR e Colégio Naval, suporte completo a KaTeX nas alternativas e blindagem contra erros de navegação rápida.',
    destaque: false,
    impacto: 'patch',
    classificacao: 'atualizacao',
    alteracoes: [
      {
        id: 'diagramas-geometricos',
        tipo: 'novo',
        titulo: 'Diagramas Geométricos SVG Nativos',
        descricao:
          'Geração e exibição de diagramas geométricos fiéis em SVG para questões que exigem análise visual (como o paralelogramo da EPCAR e figuras de geometria plana).',
        tag: 'Questões',
      },
      {
        id: 'katex-alternativas',
        tipo: 'melhoria',
        titulo: 'Formatação Matemática em Alternativas',
        descricao:
          'Todas as opções de resposta (A, B, C, D, E) agora contam com parser matemático robusto, exibindo frações, raízes e vetores com fidelidade tipográfica.',
        tag: 'Matemática',
      },
      {
        id: 'fix-mathtext-red-text',
        tipo: 'correcao',
        titulo: 'Correção de Erro KaTeX e Texto Vermelho',
        descricao:
          'Eliminado o bug em que enunciados com cifrão monetário ou notação mista quebravam o parser e exibiam textos vermelhos ou rótulos indefinidos.',
        tag: 'Correção',
      },
      {
        id: 'fix-fast-nav-reload',
        tipo: 'correcao',
        titulo: 'Recarregamento Suave na Troca Rápida de Abas',
        descricao:
          'Ajuste nos Error Boundaries e no debounce de navegação para impedir congelamento de tela ao alternar rapidamente entre abas da plataforma.',
        tag: 'Estabilidade',
      },
    ],
  },
  {
    versao: '3.2.3',
    dataLancamento: '2026-10-07T19:30:00-03:00',
    titulo: 'Otimização de Infraestrutura Edge & Roteamento São Paulo',
    resumo:
      'Migração das rotas de borda para o datacenter de São Paulo (gru1), reduzindo a latência para estudantes de todo o Brasil.',
    destaque: false,
    impacto: 'patch',
    classificacao: 'pequena',
    alteracoes: [
      {
        id: 'infra-edge-gru1',
        tipo: 'melhoria',
        titulo: 'Latência Reduzida (Datacenter GRU1)',
        descricao:
          'Configuração de servidor edge dedicada no Brasil, diminuindo o tempo de resposta em requisições de questões e autenticação em até 40%.',
        tag: 'Performance',
      },
      {
        id: 'cache-inteligente',
        tipo: 'melhoria',
        titulo: 'Cache Tático Stale-While-Revalidate',
        descricao:
          'Estatísticas e listagens estáticas com entrega instantânea e revalidação assíncrona em background.',
        tag: 'Performance',
      },
      {
        id: 'guardiao-health',
        tipo: 'novo',
        titulo: 'Guardião de Integridade & Rota Health',
        descricao:
          'Monitoramento ativo de saúde dos serviços essenciais com verificação contínua do banco Supabase.',
        tag: 'Segurança',
      },
    ],
  },
  {
    versao: '3.2.2',
    dataLancamento: '2026-10-06T15:00:00-03:00',
    titulo: 'Otimização de Banco de Dados & Índices de Busca',
    resumo:
      'Criação de índices compostos no PostgreSQL para filtros instantâneos no banco de questões e no caderno de erros.',
    destaque: false,
    impacto: 'patch',
    classificacao: 'pequena',
    alteracoes: [
      {
        id: 'sql-indices-banco',
        tipo: 'melhoria',
        titulo: 'Índices Estratégicos no Supabase',
        descricao:
          'Consultas por concurso, disciplina, assunto e ano calibradas para carregar sem engasgos mesmo com milhares de questões.',
        tag: 'Banco de Dados',
      },
      {
        id: 'fix-hash-conteudo',
        tipo: 'correcao',
        titulo: 'Desduplicação Estrita de Questões',
        descricao:
          'Tratamento preventivo contra duplicidade em migrações e sincronizações manuais do banco.',
        tag: 'Correção',
      },
    ],
  },
  {
    versao: '3.2.1',
    dataLancamento: '2026-10-05T14:00:00-03:00',
    titulo: 'Novos Ícones Nativos do Aplicativo & Favicon Web',
    resumo:
      'Padronização de alta fidelidade visual do ícone do morcego dourado no app Android, telas de início e abas dos navegadores.',
    destaque: false,
    impacto: 'patch',
    classificacao: 'pequena',
    alteracoes: [
      {
        id: 'mobile-icons-hd',
        tipo: 'melhoria',
        titulo: 'Ícones Nativos Android em Alta Definição',
        descricao:
          'Atualização de todos os mipmaps (mdpi, hdpi, xhdpi, xxhdpi, xxxhdpi) com fundo escuro militar e contraste ouro 24k.',
        tag: 'Mobile',
      },
      {
        id: 'web-favicon-refresh',
        tipo: 'melhoria',
        titulo: 'Favicon e Metadados do Navegador',
        descricao:
          'Aba do navegador estilizada com o emblema oficial da BatCaverna.',
        tag: 'Design',
      },
    ],
  },
  {
    versao: '3.2.0',
    dataLancamento: '2026-10-04T22:00:00-03:00',
    titulo: 'Criptografia em Repouso & Moderação Blindada',
    resumo:
      'Implementação de segurança máxima nas conversas dos esquadrões com criptografia AES-256-GCM e inspeção contra abusos.',
    destaque: true,
    impacto: 'minor',
    classificacao: 'grande',
    alteracoes: [
      {
        id: 'chat-encryption',
        tipo: 'novo',
        titulo: 'Criptografia AES-256-GCM no Chat',
        descricao:
          'Todas as mensagens trocadas entre alunos contam com criptografia reforçada no banco de dados, protegendo a privacidade dos esquadrões.',
        tag: 'Segurança',
      },
      {
        id: 'moderacao-cifrada',
        tipo: 'melhoria',
        titulo: 'Fila de Moderação Segura',
        descricao:
          'Capacidade do painel administrativo de analisar mensagens denunciadas mesmo sob cifras criptográficas.',
        tag: 'Admin',
      },
      {
        id: 'rate-limiting',
        tipo: 'melhoria',
        titulo: 'Rate Limiting Distribuído',
        descricao:
          'Proteção contra tentativas repetitivas de força bruta em autenticação e emissão de mensagens.',
        tag: 'Segurança',
      },
    ],
  },
  {
    versao: '3.1.5',
    dataLancamento: '2026-10-02T16:30:00-03:00',
    titulo: 'Visualização de Senhas & Refinamento de Autenticação',
    resumo:
      'Inclusão obrigatória de botão de alternância de visibilidade de senha em todos os formulários da plataforma.',
    destaque: false,
    impacto: 'patch',
    classificacao: 'atualizacao',
    alteracoes: [
      {
        id: 'auth-eye-toggle',
        tipo: 'novo',
        titulo: 'Alternância de Olho para Ver Senha',
        descricao:
          'Botão tático para conferir a senha digitada nas telas de login, cadastro e redefinição de credenciais.',
        tag: 'Acessibilidade',
      },
    ],
  },
  {
    versao: '3.1.4',
    dataLancamento: '2026-10-01T17:00:00-03:00',
    titulo: 'Suporte Nativo a Fórmulas Matemáticas LaTeX com KaTeX',
    resumo:
      'Transformação dos enunciados e bizus para leitura de fórmulas matemáticas em alta fidelidade tipográfica.',
    destaque: false,
    impacto: 'patch',
    classificacao: 'atualizacao',
    alteracoes: [
      {
        id: 'katex-engine',
        tipo: 'novo',
        titulo: 'Motor KaTeX Integrado',
        descricao:
          'Renderização matemática veloz para todas as questões de exatas das Forças Armadas e ENEM.',
        tag: 'Matemática',
      },
      {
        id: 'admin-bank-questions',
        tipo: 'melhoria',
        titulo: 'Gestão Tática do Banco de Questões',
        descricao:
          'Novas ferramentas administrativas para catalogação, higienização de enunciados e remoção de itens anulados.',
        tag: 'Admin',
      },
    ],
  },
  {
    versao: '3.1.2',
    dataLancamento: '2026-09-28T19:00:00-03:00',
    titulo: 'Barra Inferior Mobile com Rolagem Livre Touch',
    resumo:
      'Navegação mobile reconstruída com drag-to-scroll suave e acesso imediato a todas as ferramentas.',
    destaque: false,
    impacto: 'patch',
    classificacao: 'pequena',
    alteracoes: [
      {
        id: 'bottom-bar-drag',
        tipo: 'melhoria',
        titulo: 'Bottom Bar Rolável com Arraste Livre',
        descricao:
          'Acesso aos 15 atalhos principais da plataforma pelo rodapé mobile sem engasgos ou cliques involuntários.',
        tag: 'Mobile',
      },
      {
        id: 'chat-no-flicker',
        tipo: 'correcao',
        titulo: 'Fim dos Tremores e Flickering no Chat',
        descricao:
          'Estabilização da janela de mensagens durante o envio de novas mensagens em tempo real.',
        tag: 'Chat',
      },
    ],
  },
  {
    versao: '3.1.0',
    dataLancamento: '2026-09-25T20:00:00-03:00',
    titulo: 'Otimizações Globais & Player de Concentração',
    resumo:
      'Aceleração no carregamento das faixas musicais, suporte a redação multi-banca e cronograma calibrado.',
    destaque: false,
    impacto: 'minor',
    classificacao: 'grande',
    alteracoes: [
      {
        id: 'music-player-fast',
        tipo: 'melhoria',
        titulo: 'Áudio Rápido no Player de Foco',
        descricao:
          'Pré-carregamento eficiente de streams de áudio lofi para estudo sem travamentos.',
        tag: 'Música',
      },
      {
        id: 'redacao-multi-banca',
        tipo: 'melhoria',
        titulo: 'Critérios Especializados de Redação',
        descricao:
          'Correção com critérios calibrados para bancas militares e matriz de competências do ENEM.',
        tag: 'Redação',
      },
    ],
  },
  {
    versao: '3.0.0',
    dataLancamento: '2026-09-20T10:00:00-03:00',
    titulo: 'BatCaverna v3.0 — Era dos Esquadrões & Combate Conjunto',
    resumo:
      'Salto de geração da plataforma com Sincronia de Esquadrão, Radar de Soldados ao Vivo e novas conquistas.',
    destaque: true,
    impacto: 'major',
    classificacao: 'maior',
    alteracoes: [
      {
        id: 'squad-sync-xp',
        tipo: 'novo',
        titulo: 'Sincronia de Esquadrão (+10% XP)',
        descricao:
          'Bônus multiplicador de experiência em sessões simultâneas de estudo com amigos adicionados.',
        tag: 'Gamificação',
      },
      {
        id: 'radar-soldados-live',
        tipo: 'novo',
        titulo: 'Radar de Soldados ao Vivo na Dashboard',
        descricao:
          'Visualização tática em tempo real dos companheiros de farda que estão em combate na plataforma.',
        tag: 'Dashboard',
      },
      {
        id: 'insignia-fundador-6',
        tipo: 'novo',
        titulo: 'Insígnia de Fundador Nível 6',
        descricao:
          'Reconhecimento visual com borda dourada pulsante para os pioneiros da plataforma.',
        tag: 'Conquistas',
      },
      {
        id: 'mobile-mic-audio',
        tipo: 'melhoria',
        titulo: 'Permissões Nativas de Áudio no APK',
        descricao:
          'Compatibilidade com comandos de voz e reprodução contínua em segundo plano no Android.',
        tag: 'Mobile',
      },
    ],
  },
];
