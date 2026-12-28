---
name: code-quality-gate
description: AI-Native Maker-Checker workflow and code quality gate for multi-agent development. Executors log structured change manifests in .changes/<scope>.md (or CHANGES.md) with symbols, line ranges, architecture decisions, and invariants; the orchestrator or reviewer audits them against AI-Native engineering criteria (layer boundaries, low indirection, context-sized files, type-enforced invariants, coroutine safety, Compose performance) before modular commits and cleans up ephemeral logs afterward.
---

# Code Quality Gate — Fluxo AI-Native (Maker-Checker)

Esta skill padroniza o ciclo **Execução → Manifesto de Mudanças → Revisão de Qualidade → Commits Modulares** para projetos desenvolvidos por múltiplos agentes em paralelo.

Ela prioriza práticas **otimizadas para agentes de IA (AI-Native)** somadas à engenharia pragmática — em vez de abstrações burocráticas criadas apenas para memória humana.

---

## 1. Quando Usar

- **Modo Executor (Writer):** Todo agente que criar ou modificar código-fonte deve registrar suas alterações ao final da tarefa, antes de devolver controle ao orquestrador.
- **Modo Quality Gate (Reviewer / Orquestrador):** Antes de criar commits, o orquestrador (ou agente revisor dedicado) lê todos os manifestos em `.changes/*.md` (e `CHANGES.md`, se existir), cruza com `git diff` e aprova ou solicita ajustes cirúrgicos.

---

## 2. Onde Escrever (Zero Colisão em Paralelo)

- **Execução paralela (múltiplos agentes):** cada agente escreve exclusivamente em seu arquivo próprio:
  - `.changes/<escopo>.md` (ex.: `.changes/player.md`, `.changes/offline.md`, `.changes/ui-library.md`).
- **Execução solo (1 agente):** pode escrever diretamente em `CHANGES.md` na raiz do repositório.
- Ambos (`CHANGES.md` e `.changes/`) estão no `.gitignore`: são **efêmeros por ciclo de commit** e devem ser removidos/limpos pelo orquestrador imediatamente após os commits modulares serem concluídos.

---

## 3. Template Obrigatório do Manifesto (Modo Executor)

Use formato **estruturado, conciso e escaneável** (sem prosa longa):

```markdown
# Escopo: <nome-curto-do-escopo>
- **Agente / Papel:** <ex.: Audio Engine Engineer>
- **Commit sugerido:** `<tipo>(<escopo>): <resumo imperativo>`

## Objetivo & Decisões de Arquitetura
- <1 a 3 bullets curtos: o que foi resolvido, por que esta abordagem foi escolhida, patterns aplicados>

## Contratos Alterados
- <interfaces, modelos de domínio, rotas ou assinaturas públicas criadas/modificadas; ou "Nenhum">

## Mapa de Alterações (Arquivo :: Símbolo :: Linhas)
| Arquivo | Símbolo | Linhas | Mudança |
|---|---|---|---|
| `path/Arquivo.kt` | `Classe.metodo()` | `L42–L98` | <descrição objetiva em 1 frase> |

## Invariantes, Trade-offs & Riscos
- <regras críticas mantidas, limitações conhecidas, débitos técnicos aceitos, edge cases>

## Verificação & Testes
- <testes unitários adicionados/atualizados e comandos sugeridos>
```

**Regras para o Executor:**
- Sempre informe **arquivo + símbolo + faixa de linhas aproximada** (o símbolo garante localização exata mesmo que linhas mudem depois).
- Liste **apenas** os arquivos sob sua posse.
- Nunca esconda gambiarra ou risco — documentar em `Invariantes, Trade-offs & Riscos` economiza contexto do revisor.

---

## 4. Checklist do Quality Gate (Modo Revisor / Orquestrador)

Antes de commitar, leia todos os arquivos em `.changes/*.md` (e `CHANGES.md`) e cruze cada item com `git diff --stat` e `git diff`. Avalie os **6 pilares AI-Native**:

### Pilar 1 — Fronteiras de Arquitetura & Paralelismo Seguro
- `ui` **nunca** acessa Retrofit, Room, OkHttp, WorkManager ou ExoPlayer diretamente (apenas ViewModels/contratos de `domain`).
- `domain` permanece livre de dependências de serialização/framework (exceto tipos leves explicitamente aceitos).
- Nenhum agente modificou arquivos fora do escopo combinado.

### Pilar 2 — Localidade de Comportamento & Anti-Overengineering
- **Sem indireção vazia:** rejeitar `UseCase`/`Interactor`/`BaseViewModel` pass-through que apenas delegam uma chamada sem agregar regra de negócio.
- **Composição explícita > Herança:** dependências visíveis no construtor; evitar "mágica" oculta em classes base.
- Pequena duplicação explícita e legível é preferível a uma abstração genérica acoplada.

### Pilar 3 — Saúde de Contexto (Tamanho de Arquivo)
- Arquivos-alvo entre **150–450 linhas** com responsabilidade coesa (cabem inteiros em 1 leitura sem truncar).
- **Autonomia de extração para executores:** sempre que uma alteração levar um arquivo sob sua posse acima de **~450–500 linhas** (acumulando múltiplas seções, abas ou sheets), o executor **deve** extrair subcomponentes coesos para arquivos irmãos **no mesmo pacote** (ex.: `SearchDiscoveryComponents.kt`, `NowPlayingQueueTab.kt`, `SettingsServerSection.kt`), mantendo as assinaturas públicas intactas e registrando os novos arquivos no `.changes/<escopo>.md` — sem invadir pacotes ou arquivos de outros agentes paralelos.

### Pilar 4 — Invariantes em Tipos & Segurança de Runtime
- Estados e erros modelados com `sealed interface` / `enum` / `Result<T>` em vez de flags booleanas soltas ou strings mágicas.
- **Zero `!!` inseguro** em dados vindos de rede, banco ou estado assíncrono.
- **Coroutines:** nunca engolir `CancellationException` dentro de `runCatching` / `catch (Exception)` em funções `suspend` (re-lançar ou usar helper `runCatchingNonCancellation`).
- Operações de I/O, JSON, Room e Palette fora da Main Thread (`Dispatchers.IO` / `Dispatchers.Default`).

### Pilar 5 — UI, Acessibilidade & Performance Compose (quando houver UI)
- Conformidade com [`DESIGN.md`](../../../DESIGN.md) (tokens Dark-First, `DynamicAlbumTheme` WCAG `>= 4.5:1`, copy PT-BR em sentence case).
- Alvos de toque `>= 48.dp`, `contentDescription` em ícones interativos e `Modifier.testTag`.
- `key` primitivo e `contentType` obrigatórios em `LazyColumn` / `LazyRow` / `LazyVerticalGrid`.
- Leituras de estado frequentes (scrubber, animações, scroll, drag) deferidas para Layout/Draw (`graphicsLayer {}`, `offset {}`, `drawBehind {}`).

### Pilar 6 — Verificabilidade Rápida (Feedback Loop)
- Toda lógica de negócio não trivial isolada em classe/função pura coberta por teste unitário JVM (`./gradlew testDebugUnitTest`).
- Modo Demo continua 100% funcional para qualquer novo fluxo.

---

## 5. Ordem Canônica de Validação & Encerramento do Ciclo

A auditoria estática e o compilador/testes são complementares — nunca pule nenhum passo:

1. **Auditoria Estática AI-Native:** ler todos os `.changes/*.md` + `git diff --stat` + trechos críticos de `git diff`, validando os 6 pilares e quaisquer riscos/dependências externas sinalizadas pelos executores (ex.: `<queries>` no `AndroidManifest.xml`).
2. **Compilação & Testes JVM:** executar `./gradlew testDebugUnitTest assembleDebug --no-daemon` para capturar erros de tipo, shadowing, DI (Hilt/KSP) e regressões de comportamento.
3. **Veredito:**
   - **`AJUSTES NECESSÁRIOS`:** listar cada achado com **Severidade** (`Crítico` | `Importante` | `Sugestão`), **Local** (`Arquivo :: Símbolo :: Linha`), **Motivo** e **Correção objetiva**; corrigir todos os `Crítico`/`Importante` e re-rodar o passo 2.
   - **`APROVADO`** (zero bloqueadores + build e testes 100% verdes):
     1. Usar os manifestos em `.changes/*.md` como roteiro para criar **commits modulares** (Conventional Commits por domínio/camada).
     2. Executar `rm -rf .changes CHANGES.md` para renovar o ciclo limpo para a próxima sessão.
