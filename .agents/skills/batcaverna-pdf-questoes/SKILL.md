---
name: batcaverna-pdf-questoes
description: Extrai provas oficiais em PDF (digitais ou escaneadas) para o banco de questões da BatCaverna com texto base, enunciado em LaTeX, alternativas A–E, gabarito oficial definitivo e recorte otimizado de figuras/gráficos/fotos em WebP no Supabase Storage. Use sempre que o usuário enviar ou adicionar PDFs de concursos (EsPCEx, ESA, EEAR, EPCAR, CN, EFOMM, ENEM, AFA, IME, ITA) para o banco de questões.
---

# BatCaverna — Pipeline de Extração de Provas em PDF

Este skill padroniza a extração fiel de provas em PDF (tanto PDFs com camada de texto quanto PDFs escaneados como imagem) para o ecossistema da BatCaverna (`BANCO DE QUESTOES/*.txt`, imagens WebP no bucket `media` do Supabase Storage e seeds SQL em `batcaverna/supabase/seeds/`).

## 1. Pré-checagem Obrigatória (Nunca pule)
1. **Tamanho real dos arquivos:** verifique se os PDFs têm `Length > 0` (arquivos com `0 bytes` indicam falha de cópia/sincronização do OneDrive — interrompa e alerte o usuário).
2. **Inspeção estrutural com PyMuPDF (`fitz`):** para cada PDF, meça:
   - número de páginas,
   - total de caracteres de texto (`page.get_text("text")`) — `0 chars` indica PDF escaneado (exige leitura visual multimodal),
   - quantidade de imagens raster (`page.get_images(full=True)`) e desenhos vetoriais (`page.get_drawings()`),
   - modelo/versão da prova (ex.: EsPCEx `Modelo A` no 1º dia e `Modelo D` no 2º dia; VUNESP `Versão 1`).
3. **Gabarito oficial definitivo:** verifique se o gabarito definitivo pós-recursos está no final do PDF; caso não esteja, baixe o gabarito definitivo oficial correspondente exatamente ao **Modelo/Versão** daquele caderno (nunca misture gabarito de Modelo B em prova Modelo A!) e valide `100%` das questões + anulações.

## 2. Estratégia Híbrida de Extração (Máxima Precisão & Velocidade)

### A. Disciplinas de Humanas e Linguagens em PDFs digitais (`Português`, `Geografia`, `História`, `Inglês`)
- Use extração geométrica local em Python (`PyMuPDF` `page.get_text("dict")`):
  - Ordene linhas visualmente por `(round(y0, 1), x0)` — **nunca** confie na ordem crua do stream do PDF.
  - Detecte sublinhados via `page.get_drawings()` logo abaixo do span e destaque com `«...»`.
  - Suporte alternativas em 1 coluna, 2 colunas (`[A]/[C]/[E]` | `[B]/[D]` ou `[A]/[B]/[C]` | `[D]/[E]`) e 3+ colunas, além de typos tipográficos ocasionais da banca (`[D[`, `[ B]`).
  - Vincule o **TEXTO BASE integral** a **todas** as questões que se referem a ele ("Leia o texto a seguir e responda às questões X, Y e Z").
  - **Evita falsos positivos de filtro de direitos autorais** ao processar textos literários/jornalísticos diretamente no disco local.
  - Audite visualmente todas as páginas que contenham `imgs > 0`, `non_frame_draws > 15` ou palavras-chave visuais (`gráfico`, `mapa`, `figura`, `tabela`, `charge`, `cartum`, `climograma`, `pirâmide`).

### B. Disciplinas Exatas (`Matemática`, `Física`, `Química`) e PDFs Escaneados
- Use leitura visual multimodal (`read_file` com `DocumentOptions.ContentLayers=["page_image"]`, `MediaResolution="medium"` ou `"high"` para expoentes/frações pequenas) dividida em blocos de **10 a 12 questões** por matéria.
- Passe hints de imagens raster detectadas pelo PyMuPDF (coordenadas normalizadas `0..1000` `[x0, y0, x1, y1]`) para guiar a detecção sem perder gráficos vetoriais.
- Exija **LaTeX compatível com KaTeX** entre `$...$` para frações (`\frac`), raízes (`\sqrt`), expoentes, índices químicos (`\text{H}_2\text{SO}_4`), vetores (`\vec{v}`), ângulos (`90^\circ`) e conjuntos (`\mathbb{R}`).
- Quando as próprias alternativas forem figuras/gráficos/mapas, marque `figura_inclui_alternativas: true`, inclua todas as opções `[A]..[E]` dentro de `figura_bbox` e forneça textos distintos nas alternativas (`"Opção visual A (ver figura acima)"` ... `"Opção visual E (ver figura acima)"`).

## 3. Recorte Otimizado de Figuras & Upload no Supabase Storage
- Renderize cada `figura_bbox` a **220 DPI** via `page.get_pixmap(clip=clip, dpi=220, alpha=False)`.
- **Moldura dinâmica da página:** detecte o retângulo da moldura externa em `page.get_drawings()` (`width > 0.72*pw` e `height > 0.72*ph`) e faça clamp para dentro dela (`+3pt`), evitando cortar figuras largas ou capturar a borda preta da prova.
- **Layouts em L:** aplique `mask_rects` em branco sobre texto/alternativas adjacentes quando uma figura ocupa o topo direito e a base inteira (ex.: mapa + climogramas).
- **Limpeza de fiapos de borda:** remova fragmentos finos (`<= 32px` no topo/base) que toquem a borda separados por faixa branca, faça trim automático, adicione margem branca limpa de `16px`, limite a largura máxima a `1200px` e salve em **WebP** (`quality=84, method=6` — média de ~25–40 KB por imagem).
- Faça upload idempotente (`x-upsert: true`, `Cache-Control: public, max-age=31536000, immutable`) para o bucket `media` em `questoes/<concurso>/<ano>/d<dia>_q<num>.webp`.

## 4. Integração no Banco da BatCaverna
1. Gere os arquivos `.txt` oficiais em `BANCO DE QUESTOES/<concurso>-<ano>-dia<1|2>.txt` contendo:
   - cabeçalho padrão (`Concurso`, `Ano`, `Banca`, `Nº original no PDF`, `Matéria`, `Assunto`, `Dificuldade`),
   - tag `[FIGURA_URL: https://.../storage/v1/object/public/media/questoes/...]` quando houver imagem real,
   - `TEXTO BASE:` (com `[IMAGEM: ...]` + texto integral de apoio),
   - `ENUNCIADO:`, `ALTERNATIVAS:` (`A)` a `E)`) e `GABARITO OFICIAL DEFINITIVO`.
2. Rode o pipeline oficial de validação e geração de seeds:
   ```powershell
   python batcaverna/scripts/parse_questoes.py --entrada "BANCO DE QUESTOES" --saida batcaverna/scripts/out/questoes.json
   python batcaverna/scripts/auditar_gabaritos.py
   python batcaverna/scripts/gerar_seed_sql.py
   python batcaverna/scripts/checar_paridade_hash.py
   python batcaverna/scripts/checar_paridade_taxonomia.py
   ```
3. Certifique-se de que a migration `038_auditoria_seguranca_performance_e_figuras.sql` (coluna `questoes.figura_url`) esteja aplicada antes de gravar `figura_url` no banco.
4. Remova questões genéricas/placeholder (`arquivo_origem IS NULL`) do concurso quando substituídas por provas oficiais completas.
