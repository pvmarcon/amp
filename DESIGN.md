# DESIGN.md — Sistema de Design do `amp`

Documento autoritativo de design, experiência e implementação de UI para o **amp**, cliente Android nativo para servidores **Navidrome / OpenSubsonic** construído em **Jetpack Compose**.

> Toda criação ou alteração de interface no `amp` deve obedecer a este documento. Quando um número tiver origem nas Apple Human Interface Guidelines (HIG), ele está adaptado ao Android nativo (`dp` / `sp` / Material/TalkBack) sem diluir o princípio original.

---

## 1. Visão Estética & Inspirações

### Tese de Design
A música e a arte da capa são as protagonistas. A interface do `amp` permanece silenciosa, escura e editorial durante a navegação e a leitura, e se transforma em uma experiência atmosférica e tátil quando uma faixa está tocando.

### Inspirações
- **Feishin** (desktop): clareza estrutural, estética limpa inspirada no Apple Music, hierarquia de biblioteca sem ruído visual.
- **Apple Music (iOS)**: tipografia editorial de alto impacto, capas grandes com cantos concêntricos, player imersivo guiado pela capa e letras sincronizadas de leitura confortável.
- **Symfonium**: fluidez nativa em Android, resposta instantânea em bibliotecas extensas e transparência técnica para audiófilos (badges de codec/qualidade, fila poderosa, arquitetura pronta para offline e transcoding).

### Princípios Apple HIG Adaptados ao Android Nativo
1. **Purpose (Propósito)**: cada tela tem um único trabalho claro — navegar, descobrir ou ouvir.
2. **Agency (Autonomia)**: controle direto sobre fila, letras, busca e servidor; gestos sempre canceláveis.
3. **Responsibility (Responsabilidade)**: credenciais, status de conexão, atualizações in-app e consumo de dados comunicados com transparência.
4. **Familiarity (Familiaridade)**: navegação e gestos naturais do Android (gesto de voltar do sistema, sheets, alvos de toque `48.dp`) unidos à disciplina visual das HIG.
5. **Flexibility (Flexibilidade)**: suporte a `fontScale` (Dynamic Type), telas compactas e largas, Reduced Motion e Reduced Transparency.
6. **Simplicity (Simplicidade)**: nenhum elemento decorativo sem função; progressive disclosure em vez de telas densas.
7. **Craft (Acabamento)**: alinhamento rígido, raios concêntricos, numerais tabulares em relógios e transições orgânicas.
8. **Delight (Encantamento com contenção)**: a assinatura visual do `amp` vive em um único lugar — o `DynamicAlbumTheme` e a imersão do player — mantendo o restante da UI calmo e legível.

---

## 2. Sistema de Cores Dark-First & `DynamicAlbumTheme`

O `amp` é **Dark-First**, otimizado para telas OLED e longas sessões de escuta com baixa fadiga visual.

### 2.1 Paleta Base (Dark-First)

| Token Compose | Valor | Papel | Nota de Contraste |
| --- | --- | --- | --- |
| `AmpCanvas` | `#000000` | Fundo principal das telas (`Scaffold` / `background`) | Contraste máximo com capas e tipografia |
| `AmpSurface1` | `#1C1C1E` | Cards, células agrupadas, placeholders de capa, fallback sólido de glass | Equivalente ao `systemGray6` dark |
| `AmpSurface2` | `#2C2C2E` | Superfícies elevadas, botões secundários, itens selecionados em menus | Equivalente ao `systemGray5` dark |
| `AmpSurface3` | `#3A3A3C` | Chips ativos neutros, trilho de controles (`rgba(120, 120, 128, 0.24)`) | Equivalente ao `systemGray4` dark |
| `AmpDivider` | `rgba(255, 255, 255, 0.10)` | Divisores hairline (`1.dp` / `0.5.dp`) e bordas sutis | Apenas estrutural, nunca texto |
| `AmpTextPrimary` | `#FFFFFF` | Títulos, nomes de faixas, controles ativos | `21:1` sobre `#000000`, `17.1:1` sobre `#1C1C1E` |
| `AmpTextSecondary` | `rgba(235, 235, 245, 0.60)` | Artistas, álbuns, metadados, subtítulos | `>= 4.5:1` sobre `#000000` e `#1C1C1E` |
| `AmpTextTertiary` | `rgba(235, 235, 245, 0.38)` | Chevrons, linhas inativas de LRC, ícones decorativos, grabber (`0.16–0.38`) | **Não usar** para texto crítico que exija `>= 4.5:1` |

#### Cores Semânticas de Estado (Dark)
- **Accent padrão (Fallback)**: `#FA2D48` / `#FC3C44` (ícones, indicadores e foco) e `AmpAccentFill = #D9233C` (fundo de botão proeminente com texto `#FFFFFF` garantindo contraste `>= 4.5:1`).
- **Sucesso / Online**: `#30D158`
- **Alerta / Modo Demo**: `#FF9F0A`
- **Erro / Destrutivo**: `#FF453A` (ícones/texto) e `#D83B31` (fundo de botão destrutivo com texto `#FFFFFF`, contraste `>= 4.5:1`).

### 2.2 Extração Dinâmica pela Capa do Álbum (`DynamicAlbumTheme`)

A cor de destaque e a atmosfera do player são derivadas da capa em reprodução usando **AndroidX Palette** em uma coroutine `Dispatchers.Default`, com cache em memória indexado por `coverArtId`.

#### Ordem de Seleção de Swatch
1. `vibrantSwatch` (preferencial quando `population` é representativa)
2. `lightVibrantSwatch`
3. `mutedSwatch`
4. `dominantSwatch`
5. Fallback padrão (`#FA2D48` / `#FC3C44`) quando nenhuma faixa está tocando, a capa falha ao carregar ou a saturação máxima extraída é `< 0.12` (capas puramente preto/branco/cinza).

#### Regras de Clamping (Luminância & Saturação) — Contraste WCAG `>= 4.5:1` Sempre
Toda cor extraída **deve** passar por normalização em HSL + verificação de contraste relativo WCAG (`ColorUtils.calculateContrast`) antes de chegar à UI:

1. **`accentOnDark`** (ícones ativos, links, aba selecionada, texto de destaque sobre `#000000` e `#1C1C1E`):
   - Clamping de saturação `S` em `[0.45f, 0.85f]` (evita cores lavadas ou neon agressivo).
   - Ajuste iterativo de luminosidade `L` (piso típico `0.58f`, teto `0.78f`) até garantir contraste `>= 4.5:1` contra `#1C1C1E` (e, por consequência, contra `#000000`).
2. **`accentFill` e `onAccentFill`** (botões proeminentes como *Tocar*):
   - Clamping de saturação `S` em `[0.50f, 0.85f]`.
   - Calcular contraste contra `#FFFFFF` e `#000000`. Preferir `onAccentFill = #FFFFFF` ajustando `L` de `accentFill` para `<= 0.48f` até atingir `>= 4.5:1`; se o matiz for amarelo/ciano muito claro e exigir `onAccentFill = #000000`, garantir `>= 4.5:1` com `#000000`.
3. **`ambientTop` e `ambientBottom`** (gradiente de fundo do Now Playing Fullscreen e topo do Hero de Álbum):
   - `ambientTop`: `S` clamped em `[0.28f, 0.65f]`, `L` clamped em `[0.12f, 0.22f]`.
   - `ambientBottom`: `S` clamped em `[0.18f, 0.45f]`, `L` clamped em `[0.04f, 0.09f]` fundindo para `#000000`.
   - **Casos extremos cobertos**:
     - *Capa toda branca (`#FFFFFF`)*: cai no fallback escuro neutro (`#242428 -> #000000`) + accent `#FA2D48`, nunca clareando o fundo atrás de texto branco.
     - *Capa toda preta (`#000000`)*: mantém fundo `#141416 -> #000000` + accent `#FA2D48`.
     - *Capa neon saturada*: saturação e luminosidade reduzidas pelo clamping, evitando vibração cromática e perda de leitura.
4. **Transição**: interpolar via `animateColorAsState` (`350ms`, `CubicBezierEasing(0.32f, 0.72f, 0f, 1f)`).

### 2.3 Onde a Cor Dinâmica ENTRA vs. Onde NÃO ENTRA

| Onde a cor dinâmica ENTRA | Onde a cor dinâmica NÃO ENTRA |
| --- | --- |
| Gradiente ambiente animado do **Now Playing Fullscreen** | Fundo principal (`#000000`) de Início, Biblioteca e Busca |
| Brilho/tint sutil no **Mini-Player** (`8–12%` alpha sobre a superfície) | Cards, células de lista e superfícies de leitura (`#1C1C1E`) |
| Accent de controles ativos (aba selecionada, favorito ativo, Aleatório/Repetir ativo, botão *Tocar*) | Texto primário (`#FFFFFF`) e secundário (`rgba(235,235,245,0.60)`) |
| Slider/scrubber de progresso e barra hairline do Mini-Player | Campos de texto, formulários de login e diálogos de erro |
| Destaque sutil na linha ativa das **Letras Sincronizadas (LRC)** | Badges de erro, alertas críticos ou status de sistema |
| Gradiente suave no topo do Hero de Detalhe de Álbum/Playlist | Sobreposição sobre capas de álbuns em grades |

---

## 3. Disciplina de Camadas (Content vs. Functional Layer / Liquid Glass no Android)

Seguindo a disciplina de duas camadas das Apple HIG (`materials.md`, `liquid-glass.md`), adaptada para renderização fluida em Android:

### Camada de Conteúdo (Content Layer)
- **O que vive aqui**: listas de faixas, grades de álbuns, capas, letras, metadados, resultados de busca e o canvas `#000000`.
- **Regras**:
  - Superfícies **opacas e sólidas** (`#000000`, `#1C1C1E`, `#2C2C2E`).
  - **Nunca** aplicar blur, glassmorphism ou transparência em cards de álbum, linhas de lista ou contêineres de conteúdo.
  - Capas de álbum permanecem limpas, sem badges excessivos ou sombras pesadas sobre a imagem.

### Camada Funcional (Functional Layer)
- **O que vive aqui**: **Bottom Bar flutuante**, **Mini-Player flutuante**, **Modal Bottom Sheets** (Fila, Changelog/Atualização, Menu de contexto) e controles flutuantes sobre mídia.
- **Aparência (Android 12+ / API 31+)**:
  - Preenchimento translúcido escuro: `rgba(28, 28, 30, 0.80)` (regular) ou `rgba(28, 28, 30, 0.55)` sobre gradientes escuros ricos.
  - Borda hairline de `1.dp` em `rgba(255, 255, 255, 0.12)` e realce superior sutil (`0.5.dp`, `rgba(255, 255, 255, 0.14)`).
  - Blur leve (`RenderEffect` / backdrop blur `16–24.dp`) **somente** quando não impactar 60/120fps; nunca empilhar glass sobre glass.
- **Fallback Sólido Limpo (Android < 12 e Acessibilidade)**:
  - Em Android `< 12` (API `< 31`) ou quando **Reduced Transparency** / **High Contrast** estiver ativo (ou opção in-app ativada), substituir por superfície sólida `#1C1C1E` (ou `#242426` em alto contraste) mantendo a borda hairline de `1.dp` nítida.
- **Scroll Edge Effect**: aplicar um gradiente suave de fade (`#000000` transparente -> opaco, `24–32.dp`) sob a Bottom Bar e o Mini-Player para que listas desapareçam suavemente em vez de cortar abruptamente.
- **Cor sobre a camada funcional**: ícones e rótulos são monocromáticos (`#FFFFFF` / `AmpTextSecondary`); o accent dinâmico aparece apenas no destino ativo ou indicador de progresso.

---

## 4. Tipografia, Espaçamento & Raios Concêntricos

### 4.1 Escala Tipográfica (`sp` no Jetpack Compose)

Baseada na escala Apple Dynamic Type (`Large default`), mapeada 1:1 para `sp` no Compose usando a fonte sans-serif nativa do sistema (`FontFamily.SansSerif`) para máxima legibilidade e respeito automático ao `fontScale` do Android. **Nunca** usar pesos `Thin`, `ExtraLight` ou `Light` em textos menores que `20.sp`.

| Estilo | Weight | Size (`sp`) | Line Height (`sp`) | Letter Spacing | Uso no `amp` |
| --- | --- | --- | --- | --- | --- |
| `Large Title` | Bold | `34.sp` | `41.sp` | `-0.02.em` | Títulos principais de aba (*Início*, *Biblioteca*, *Busca*) |
| `Title 1` | Bold | `28.sp` | `34.sp` | `-0.02.em` | Título de álbum, artista ou playlist no Hero |
| `Title 2` | Bold | `22.sp` | `28.sp` | `-0.015.em` | Títulos de seção (*Tocados recentemente*), título da faixa no Now Playing |
| `Title 3` | SemiBold | `20.sp` | `25.sp` | `-0.01.em` | Subseções, linha ativa nas Letras Sincronizadas (LRC) |
| `Headline` | SemiBold | `17.sp` | `22.sp` | `0.em` | Botões primários, títulos de sheet, cabeçalhos de grupo |
| `Body` | Regular | `17.sp` | `22.sp` | `0.em` | Título da faixa em listas, texto principal, campos de formulário |
| `Callout` | Regular | `16.sp` | `21.sp` | `0.em` | Nome do artista no Now Playing, subtítulos destacados |
| `Subhead` | Regular | `15.sp` | `20.sp` | `0.em` | Artista/álbum em linhas secundárias, título no Mini-Player |
| `Footnote` | Regular | `13.sp` | `18.sp` | `0.em` | Duração de faixas, metadados (ano, gênero, contagem), subtítulo no Mini-Player |
| `Caption 1` | Medium | `12.sp` | `16.sp` | `+0.01.em` | Rótulos da Bottom Bar, timestamps do scrubber |
| `Caption 2` | SemiBold | `11.sp` | `13.sp` | `+0.02.em` | Badges técnicos (`FLAC`, `OPUS`, `24-bit / 96 kHz`) — **piso mínimo absoluto (`11.sp`)** |

- **Numerais Tabulares (`fontFeatureSettings = "tnum"`)**: obrigatórios em todos os contadores de tempo (`01:24`, `-03:12`), números de faixa (`01`, `12`) e taxas de bits (`1411 kbps`) para evitar deslocamento horizontal durante atualizações.

### 4.2 Escala de Espaçamento
- Escala estrita em múltiplos de 4: **`4, 8, 12, 16, 20, 24, 32 dp`**.
- **Margens laterais**: `16.dp` em telas padrão (compactas) e `20.dp` em telas largas ou cabeçalhos editoriais.
- **Espaçamento entre seções**: `24.dp` a `32.dp`.
- **Espaçamento entre itens de lista**: `8.dp` a `12.dp` de padding vertical por linha (altura mínima de linha `56.dp`).

### 4.3 Raios Concêntricos
- Escala base: **`10.dp`** (miniaturas, badges, inputs), **`14.dp`** (cards de álbum, botões primários, Mini-Player), **`22.dp`** (Modal Bottom Sheets, capa no Now Playing, cards hero) e **`CircleShape` (pill)** para chips, barras de busca e botões circulares de transporte.
- **Regra de Concentricidade**: sempre que um elemento arredondado estiver dentro de um contêiner arredondado, calcular:
  ```kotlin
  val innerRadius = (outerRadius - padding).coerceAtLeast(0.dp)
  ```
  *Exemplo*: Mini-Player com `outerRadius = 14.dp` e `padding = 6.dp` -> miniatura da capa com `innerRadius = 8.dp`; Card hero com `outerRadius = 22.dp` e `padding = 8.dp` -> capa interna com `14.dp`.

---

## 5. Arquitetura de Telas & Componentes-Chave

### 5.1 Onboarding / Conectar Servidor
- Tela limpa e direta sobre `#000000`, sem carrosséis promocionais desnecessários.
- **Formulário de conexão Navidrome / OpenSubsonic**:
  - Campos com **rótulos visíveis acima do campo** (placeholder serve apenas como dica de formato, ex.: `https://musica.exemplo.com`):
    - *Endereço do servidor* (`KeyboardType.Uri`)
    - *Usuário* (`KeyboardType.Text`)
    - *Senha* (`KeyboardType.Password`, nunca pré-preenchida, toggle de visibilidade com `48.dp`)
  - Validação dinâmica clara e feedback inline no botão **Conectar** (spinner discreto durante autenticação).
- **Modo Demo (obrigatório para avaliação e testes sem servidor)**:
  - Botão secundário claro abaixo do formulário: **Explorar no modo demo**.
  - Ativa um repositório local curado com álbuns, capas, faixas reproduzíveis e letras LRC sincronizadas, permitindo testar toda a UI, `DynamicAlbumTheme` e controles do player imediatamente.
  - Enquanto ativo, exibe um indicador discreto em *Ajustes* com ação direta para *Conectar servidor*.

### 5.2 Navegação Principal
- **Bottom Bar flutuante** (Camada Funcional):
  - 3 destinos de primeiro nível com ícones preenchidos no estado selecionado e rótulos curtos de uma palavra: **Início**, **Biblioteca**, **Busca**.
  - Nunca esconder ou desabilitar abas; abas navegam e nunca disparam ações destrutivas.
  - **Ajustes** acessível por botão de ícone (`48.dp`) no canto superior direito de *Início* e *Biblioteca*.
- **Mini-Player persistente** (Camada Funcional):
  - Flutua `8.dp` acima da Bottom Bar com margem lateral de `12.dp`, raio `14.dp` e altura de `60.dp`.
  - Exibe capa (`44.dp`, raio concêntrico `8.dp`), título (`Subhead` SemiBold, 1 linha), artista (`Footnote`, 1 linha), botão **Tocar/Pausar** (`48.dp`) e **Próxima** (`48.dp`).
  - Barra de progresso hairline (`2.dp`) na borda inferior usando `accentOnDark`.
  - Gestos: toque expande para o Now Playing; arraste horizontal suave troca para faixa anterior/próxima.

### 5.3 Início
- Cabeçalho `Large Title` (*Início*) com atalho para *Ajustes*.
- Banner discreto de atualização in-app no topo somente quando houver nova release no GitHub.
- Seções horizontais (`LazyRow`, espaçamento `12.dp`, cards quadrados com capa `152.dp`, raio `14.dp`, título `Subhead` e artista `Footnote`):
  1. **Tocados recentemente**
  2. **Adicionados recentemente**
  3. **Mais ouvidos**
  4. **Mixes e álbuns aleatórios** (com ação discreta *Atualizar* para sortear novamente)

### 5.4 Biblioteca
- Cabeçalho `Large Title` (*Biblioteca*) + barra de segmentação limpa em pills/chips horizontais: **Álbuns**, **Artistas**, **Músicas**, **Playlists**, **Gêneros**.
- Cabeçalho editorial da categoria com contagem total, botão de ordenação discreto (ex.: *Recentes*, *A–Z*, *Artista*) e par de ações rápidas:
  - **Tocar** (botão preenchido com `accentFill` / `onAccentFill`, raio `14.dp`)
  - **Aleatório** (botão secundário `AmpSurface2` com texto `#FFFFFF`, raio `14.dp`)
- Grades de álbuns em `LazyVerticalGrid` (2 colunas em telas compactas, adaptável em telas largas) e listas de faixas com divisores hairline insetados após a miniatura.

### 5.5 Detalhe de Álbum / Artista / Playlist
- **Hero**:
  - Gradiente suave no topo derivado da capa (usando `ambientTop -> #000000`).
  - Capa quadrada generosa (`220–240.dp`, raio `14.dp`) + Título (`Title 1`), Artista clicável (`Callout`, cor `accentOnDark`), metadados (`Footnote`: ano, gênero, número de faixas, duração total).
  - **Badge de qualidade de áudio** (`Caption 2` em pill `AmpSurface2` + borda hairline): ex.: `FLAC • 16-bit / 44.1 kHz`, `OPUS`, `MP3 320 kbps`.
- **Barra de Ações**:
  - **Tocar** + **Aleatório** + ícone **Favoritar** + **slot reservado para botão de Download / Disponível offline (Fase 3)** (mantido no contrato de layout para evitar retrabalho quando o motor offline entrar).
- **Lista de Faixas**:
  - Número da faixa em largura fixa com numerais tabulares (`tnum`), título (`Body`), artista (quando compilação/playlist), duração (`Footnote`, `tnum`) e menu de opções (`...`, `48.dp`).
  - Faixa em reprodução destacada com `accentOnDark` + indicador visual de estado (nunca apenas cor).

### 5.6 Now Playing (Fullscreen)
- **Fundo**: gradiente vertical/radial animado derivado da capa (`ambientTop -> ambientBottom -> #000000`), respeitando clamping de luminância.
- **Topo**: grabber central para arrastar e minimizar, contexto da origem (*Tocando de "Nome do Álbum"*) e botão de opções (`...`).
- **Arte da Capa**:
  - Capa grande quadrada (raio `22.dp`, sombra suave) com micro-escala vinculada ao estado de reprodução: **`0.88f` pausado -> `1.0f` tocando** via `graphicsLayer {}`.
- **Metadados & Ação rápida**: título (`Title 2`), artista (`Callout`, `AmpTextSecondary`) e botão **Favoritar** (`48.dp`).
- **Scrubber**:
  - Barra interativa com área de toque >= `48.dp` de altura, trilha preenchida em `#FFFFFF` (ou `accentOnDark` quando em destaque) e handle suave ao arrastar.
  - Abaixo da trilha: tempo decorrido à esquerda (`tnum`), **badge de formato** centralizado (`FLAC`, `OPUS`, `MP3`, bitrate) e tempo restante negativo (`-02:41`, `tnum`) à direita.
- **Controles de Transporte**:
  - **Anterior** (`48.dp`), **Tocar / Pausar** central (`64.dp`, destaque sólido), **Próxima** (`48.dp`), além de **Aleatório** e **Repetir** com estado ativo visível (cor + ponto indicador sob o ícone).
- **Alternância de Modos (barra inferior do player)**:
  - **Letras Sincronizadas (LRC)**: lista rolável com centralização automática da linha ativa (`Title 3` Bold `#FFFFFF` com realce sutil da cor dinâmica), linhas futuras/passadas em `rgba(235, 235, 245, 0.38)`, toque em qualquer verso faz seek imediato; fallback elegante para letras não sincronizadas ou estado vazio (*"Letra indisponível para esta faixa"*).
  - **Fila Interativa**: lista com seção *Tocando agora* e *A seguir*, suporte a reordenação por drag handle, remoção por swipe e ação *Limpar fila*.

### 5.7 Atualizações In-App (GitHub Releases)
- **Banner discreto**: exibido no topo da tela *Início* (ou em *Ajustes*) apenas quando a versão mais recente publicada no GitHub Releases for superior à instalada. Nunca usar diálogo bloqueante ao abrir o app.
- **Modal Bottom Sheet de Atualização** (Camada Funcional, raio `22.dp`, grabber visível):
  - Título (*Nova versão disponível*), número da versão (`vX.Y.Z`), notas de versão (changelog legível em markdown simples).
  - Botão primário **Atualizar** e secundário **Agora não**.
  - Durante o download: barra de progresso **determinada** (`0%–100%`, `tnum`) + tamanho baixado, mantendo o player funcionando normalmente.
  - Ao concluir: aciona o instalador nativo do Android (`FileProvider` + intent de instalação de APK) com orientação clara caso a permissão de instalar fontes desconhecidas ainda não tenha sido concedida.

---

## 6. Motion & Micro-interações

- **Curva padrão**: `val AmpEase = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)`.
- **Durações**:
  - Transições de navegação, troca de cor `DynamicAlbumTheme` e alternância de modos do player: **`280–380ms`**.
  - Feedback tátil de botões, favoritos e chips: **`150–200ms`**.
- **Spring Physics (gestos físicos)**:
  - Expansão **Mini-Player -> Now Playing Fullscreen** e micro-escala da capa (`0.88f <-> 1.0f`): `spring(dampingRatio = 0.82f, stiffness = 380f)`.
  - Toda transição gestual deve ser **cancelável** no meio do movimento.
- **Respeito a Reduced Motion**:
  - Verificar `Settings.Global.ANIMATOR_DURATION_SCALE == 0f` (exposto via `LocalReducedMotion`).
  - Quando ativo: desabilitar morphing, parallax e springs; usar crossfade curto (`<= 150ms`) ou troca instantânea.
- **Haptics**: usar `LocalHapticFeedback` com parcimônia em ações confirmatórias (favoritar faixa, soltar item reordenado na fila, atingir extremidade do scrubber).

---

## 7. Copywriting PT-BR

Baseado em `references/pt-br-copy.md` e `writing.md`:

### Regras Gerais
- **Sentence case** em todos os títulos, botões, abas, menus e alertas (apenas a primeira palavra e nomes próprios em maiúscula). Ex.: *"Tocados recentemente"*, *"Tentar novamente"*, *"Explorar no modo demo"*.
- **Verbos no infinitivo** para botões de ação (`Conectar`, `Tocar`, `Atualizar`, `Excluir`, `Salvar`, `Adicionar à fila`). Usar particípio apenas para estado finalizado (`Concluído`).
- **Curto e direto**: evitar pronomes possessivos desnecessários (*"Favoritos"* em vez de *"Seus favoritos"*), gírias (*"Bora lá!"*) ou rótulos vagos (*"Clique aqui"*, *"OK"* para ações destrutivas).

### Vocabulário Padronizado (um único termo em todo o app)

| Conceito | Termo oficial no `amp` | Evitar |
| --- | --- | --- |
| Configurações do app | **Ajustes** | Configurações, Opções |
| Deletar item | **Excluir** | Apagar, Deletar |
| Músicas curtidas | **Favoritos** | Seus favoritos, Curtidas |
| Lista de reprodução atual | **Fila** | Próximas, Playlist atual |
| Letra da música | **Letras** | Lyrics, Legendas |
| Login no servidor | **Conectar** / **Desconectar** | Logar, Fazer login, Sair |
| Update de versão | **Atualizar** | Fazer update, Baixar nova versão |
| Reprodução aleatória | **Aleatório** | Shuffle, Misturar |
| Abas principais | **Início**, **Biblioteca**, **Busca** | Home, Pesquisar |
| Erro recuperável | **Tentar novamente** | Recarregar, Retry |

### Mensagens de Erro & Estados Vazios
- **Erros**: informar o que aconteceu e o próximo passo, sem culpar o usuário e sem códigos técnicos crus.
  - *Exemplo*: *"Não foi possível conectar ao servidor. Verifique o endereço e sua conexão e tente novamente."*
  - *Exemplo*: *"Não foi possível baixar a atualização. Tente novamente em instantes."*
- **Estados vazios**: descrever o estado e oferecer a ação seguinte.
  - *Exemplo*: *"Nenhum resultado para \"termo\". Tente outro artista, álbum ou faixa."*

---

## 8. Acessibilidade & Performance em Jetpack Compose

### 8.1 Acessibilidade (Crítico — Sem Exceções)
- **Alvos de toque**: todo controle interativo deve ter área de toque mínima de **`48.dp × 48.dp`** (mesmo quando o ícone visual tem `24.dp`).
- **Contraste**: todo texto legível deve manter contraste **`>= 4.5:1`** (incluindo cores produzidas pelo `DynamicAlbumTheme`).
- **Screen readers (TalkBack)**:
  - `contentDescription` descritivo em PT-BR obrigatório em todo `IconButton`, capa clicável e controle de mídia (ex.: *"Pausar"*, *"Próxima faixa"*, *"Adicionar aos favoritos"*).
  - Usar `Modifier.semantics(mergeDescendants = true)` em linhas de faixa e cards para leitura contínua.
  - Ícones puramente decorativos devem usar `contentDescription = null`.
- **Redundância visual**: nunca comunicar estado apenas por cor (ex.: faixa atual exibe ícone de reprodução + cor; modo repetir exibe ícone + marcador).
- **Testabilidade (`Modifier.testTag`)**: **obrigatório** em todo elemento interativo e contêiner principal, seguindo o padrão `tela_componente_acao` em `snake_case`:
  - Navegação: `nav_tab_home`, `nav_tab_library`, `nav_tab_search`
  - Onboarding: `onboarding_url_input`, `onboarding_user_input`, `onboarding_password_input`, `onboarding_connect_button`, `onboarding_demo_button`
  - Mini-Player: `mini_player_container`, `mini_player_play_pause`, `mini_player_next`
  - Now Playing: `now_playing_scrubber`, `now_playing_play_pause`, `now_playing_lyrics_toggle`, `now_playing_queue_toggle`, `now_playing_favorite_button`
  - Atualizações: `update_banner`, `update_sheet_confirm_button`

### 8.2 Performance em Jetpack Compose
- **`key` e `contentType` obrigatórios** em todo `LazyColumn`, `LazyRow` e `LazyVerticalGrid`:
  - `key` sempre primitivo (`String`, `Long`, `Int` — ex.: `track.id`, `album.id`).
  - `contentType` sempre informado (ex.: `"track_row"`, `"album_card"`, `"section_header"`) para maximizar reúso de composição.
- **Deferir leitura de estado frequente para fases de Layout/Draw**:
  - Animações de escala da capa, alpha, progresso do scrubber, parallax e gradiente ambiente devem ler estado dentro de `Modifier.graphicsLayer { ... }`, `Modifier.offset { ... }` ou `Modifier.drawBehind { ... }` — **nunca** disparando recomposição por frame.
- **Leituras limpas em listas**:
  - Resolver `CompositionLocal`s (ex.: `LocalDensity`, `LocalHapticFeedback`, `LocalDynamicAlbumColors`) no contêiner pai e passar como parâmetro para itens lazy quando necessário.
  - Usar `itemsIndexed` em vez de `list.indexOf(item)`.
  - Evitar `BoxWithConstraints` dentro de itens lazy e evitar `onGloballyPositioned` para posicionar elementos flutuantes.
- **Estabilidade pragmática**: confiar no **Strong Skipping Mode** do Compose; não adicionar `@Immutable`/`@Stable` em modelos que contenham coleções grandes (`List`, `Set`, `Map`) nem substituir `kotlin.collections.List` por `ImmutableList` sem evidência de benchmark.
- **Imagens (Coil)**: sempre fornecer tamanho alvo explícito ou `ContentScale.Crop` com cache de disco/memória habilitado e placeholder sólido `AmpSurface1` (`#1C1C1E`), evitando decodificação de bitmaps gigantes na UI thread.
