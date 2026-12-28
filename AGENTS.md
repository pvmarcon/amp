# AGENTS.md — Instruções para Agentes de Engenharia no `amp`

O **amp** é um cliente Android nativo em Kotlin + Jetpack Compose para servidores **Navidrome / OpenSubsonic**, com estética Dark-First, tema dinâmico pela capa do álbum (`DynamicAlbumTheme`), letras sincronizadas (LRC), Modo Demo embutido e atualizações in-app via GitHub Releases.

---

## 1. Leitura Obrigatória Antes de Alterar UI

Antes de criar ou modificar **qualquer** tela, componente Compose, cor, tipografia, animação ou texto de interface:

1. Leia [`DESIGN.md`](DESIGN.md) por completo — ele é a fonte de verdade visual, de copywriting PT-BR e de acessibilidade do projeto.
2. Consulte as skills locais relevantes conforme a tarefa:
   - **Design Apple HIG, Liquid Glass, tokens e copy PT-BR**: `.agents/skills/apple-design/SKILL.md`
   - **Revisão e refinamento de UI/UX**: `.agents/skills/ui-ux-pro-max/.claude/skills/ui-ux-pro-max/SKILL.md`
   - **Performance em Jetpack Compose**: `.agents/skills/android-skills/jetpack-compose/jetpack-compose-performance/SKILL.md`
   - **Quality Gate AI-Native & Manifesto de Mudanças**: `.agents/skills/code-quality-gate/SKILL.md`

---

## 2. Fronteiras de Arquitetura

Mantenha separação limpa entre camadas:
- **`ui` (Jetpack Compose + ViewModels)**: estado unidirecional (UDF) via `StateFlow`. Composables nunca chamam rede, banco ou ExoPlayer diretamente; recebem estado imutável/pronto e emitem lambdas de evento.
- **`domain` (modelos de domínio e contratos)**: entidades independentes de serialização da API Subsonic e de detalhes do Room/Media3.
- **`data` (repositórios, cliente OpenSubsonic/Navidrome, cache local, player Media3, GitHub Releases)**: implementa os contratos de domínio, alternando transparentemente entre servidor real e **Modo Demo**.
- **`DynamicAlbumTheme`**: extração via AndroidX Palette sempre em `Dispatchers.Default` com cache por `coverArtId` e clamping obrigatório de luminância/saturação garantindo **contraste WCAG `>= 4.5:1`**.

---

## 3. Regras Inegociáveis de UI, Acessibilidade & Performance

- **Dark-First & Camadas**: canvas `#000000`, superfícies sólidas (`#1C1C1E`, `#2C2C2E`) na Camada de Conteúdo; translucidez/glass apenas na Camada Funcional (Bottom Bar, Mini-Player, Modal Sheets) com fallback sólido para Android `< 12` e Reduced Transparency.
- **Copywriting PT-BR**: sentence case, verbos no infinitivo para ações, vocabulário padronizado de `DESIGN.md` (`Ajustes`, `Excluir`, `Favoritos`, `Fila`, `Letras`, `Conectar`, `Atualizar`).
- **Acessibilidade**: alvos de toque `>= 48.dp`, contraste `>= 4.5:1`, `contentDescription` em PT-BR em todo controle de ícone, numerais tabulares (`tnum`) em tempos e contadores.
- **Performance Compose**:
  - `key` primitivo e `contentType` obrigatórios em todo `LazyColumn`, `LazyRow` e `LazyVerticalGrid`.
  - Deferir leitura de estado frequente (scrubber, escala da capa, scroll, gradiente) para Layout/Draw (`Modifier.graphicsLayer {}`, `Modifier.offset {}`, `Modifier.drawBehind {}`).
  - Confiar no Strong Skipping Mode; não anotar modelos com coleções grandes com `@Immutable`/`@Stable`.

---

## 4. Testabilidade & Modo Demo

- **`Modifier.testTag` obrigatório** em todo elemento interativo e contêiner principal (`tela_componente_acao`, conforme `DESIGN.md`).
- **Modo Demo sempre funcional**: qualquer nova tela, aba ou recurso de reprodução deve funcionar perfeitamente no Modo Demo (sem servidor externo) para viabilizar testes rápidos, revisão visual e CI.
- **Testes unitários**: toda lógica não trivial (clamping WCAG do `DynamicAlbumTheme`, parser LRC, mapeamento OpenSubsonic, estado de ViewModels, comparação de versão/update do GitHub) deve ter cobertura em testes unitários (`./gradlew testDebugUnitTest`).

---

## 5. Ganchos de Extensibilidade (Offline & Transcoding — Fase 3)

Ao projetar modelos, repositórios, reprodução e UI, preserve os ganchos para a Fase 3 sem exigir refatoração destrutiva:
- **Resolução de mídia**: abstraia a origem da faixa (URI de stream remoto vs. arquivo local baixado) em um resolvedor/repositório de áudio dedicado, nunca acoplando URLs de rede diretamente ao `MediaItem` na camada de UI.
- **Transcodificação**: mantenha parâmetros de perfil de streaming (`format`, `maxBitRate`, diferenciação Wi-Fi vs. dados móveis) centralizados na construção da requisição de stream e nas preferências do usuário.
- **UI preparada para Offline**: mantenha o slot reservado para a ação/indicador de Download em telas de Álbum, Playlist e Faixa (conforme `DESIGN.md`), bem como a exibição de metadados de formato/qualidade (`FLAC`, `OPUS`, `MP3`).

---

## 6. Quality Gate AI-Native & Commits Modulares

Siga obrigatoriamente `.agents/skills/code-quality-gate/SKILL.md`:
- **Agentes executores**: ao finalizar alterações, registrem um manifesto estruturado em `.changes/<escopo>.md` (ou `CHANGES.md` em tarefas solo) com decisões arquiteturais, contratos alterados, tabela `Arquivo :: Símbolo :: Linhas`, invariantes/riscos e testes.
- **Orquestrador / Revisor**: antes de commitar, audite `.changes/*.md` + `git diff` contra os 6 pilares AI-Native (fronteiras limpas, baixa indireção/anti-overengineering, arquivos coesos de ~150–450 linhas, invariantes em tipos + `CancellationException` segura, conformidade com `DESIGN.md` e testes JVM).
- **Commits modulares**: sempre divida as alterações aprovadas em commits modulares por domínio/camada (Conventional Commits) e limpe `.changes/` e `CHANGES.md` ao encerrar o ciclo.

