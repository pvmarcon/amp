# GEMINI.md — Diretrizes do Projeto `amp`

Este repositório contém o **amp**, um cliente Android nativo em Jetpack Compose para **Navidrome / OpenSubsonic**. Siga estas diretrizes em todas as sessões:

## 1. Design System & Skills Obrigatórias
- **Sempre leia [`DESIGN.md`](DESIGN.md)** antes de criar ou modificar qualquer tela, componente, token de cor, tipografia, animação ou texto PT-BR.
- **Consulte as skills instaladas** sempre que a tarefa envolver design, UI/UX, performance em Compose ou revisão de qualidade:
  - `.agents/skills/apple-design/SKILL.md`
  - `.agents/skills/ui-ux-pro-max/.claude/skills/ui-ux-pro-max/SKILL.md`
  - `.agents/skills/android-skills/jetpack-compose/jetpack-compose-performance/SKILL.md`
  - `.agents/skills/code-quality-gate/SKILL.md`

## 2. Arquitetura & Qualidade
- **Separação de camadas**: mantenha fronteiras estritas entre `ui` (Compose + ViewModels UDF), `domain` (modelos/contratos) e `data` (cliente OpenSubsonic, Media3, cache local, Modo Demo, GitHub Releases). A UI nunca chama rede ou banco diretamente.
- **Tema Dinâmico (`DynamicAlbumTheme`)**: extraia cores via AndroidX Palette fora da main thread com cache e clamping WCAG `>= 4.5:1` (fallback `#FA2D48` / `#FC3C44`). Aplique cor dinâmica apenas nos pontos permitidos em `DESIGN.md`.
- **Performance Compose**: exija `key` primitivo e `contentType` em todo `LazyColumn`/`LazyRow`/`LazyVerticalGrid`, e defira leituras de estado frequentes para Draw/Layout (`graphicsLayer {}`, `offset {}`, `drawBehind {}`).
- **Copywriting & Acessibilidade**: textos em PT-BR (sentence case, verbos no infinitivo, vocabulário padronizado de `DESIGN.md`), alvos de toque `>= 48.dp`, contraste `>= 4.5:1` e `contentDescription` em todo controle de ícone.

## 3. Testabilidade & Modo Demo
- Adicione `Modifier.testTag` em todo elemento interativo seguindo a convenção de `DESIGN.md`.
- Mantenha o **Modo Demo** atualizado e funcional para qualquer fluxo novo, garantindo validação sem servidor externo.
- Escreva e execute testes unitários (`./gradlew testDebugUnitTest`) para lógica de domínio, clamping de cores, parser LRC, ViewModels e atualizações in-app.

## 4. Extensibilidade (Offline & Transcoding — Fase 3)
- Mantenha a resolução de fonte de áudio desacoplada (stream remoto vs. arquivo offline local) e os parâmetros de transcodificação (`format`, `maxBitRate`) centralizados na camada de dados/preferências.
- Preserve o espaço reservado para ações e indicadores de Download na UI de álbuns, playlists e faixas, evitando retrabalho na Fase 3.

## 5. Quality Gate AI-Native & Commits Modulares
- Siga `.agents/skills/code-quality-gate/SKILL.md`: agentes executores registram alterações em `.changes/<escopo>.md` (ou `CHANGES.md` solo); o orquestrador/revisor audita `.changes/*.md` + `git diff` antes de criar **commits modulares** e limpa os manifestos efêmeros após o commit.

