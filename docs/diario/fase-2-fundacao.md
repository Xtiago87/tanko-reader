# Fase 2 — Fundação (projeto Android base)

**Período:** 14/12/2026, das 11:02 às 13:28 (horário de Brasília)
**Issue:** [#8](https://github.com/Xtiago87/tanko-reader/issues/8)
**PR:** [#30](https://github.com/Xtiago87/tanko-reader/pull/30) (mergeado por squash em `3fea20b`)
**Diário:** issue [#19](https://github.com/Xtiago87/tanko-reader/issues/19)

## Objetivo

Criar o projeto Android que as próximas fases vão usar: a stack da §3 do AGENTS.md (Compose, Material 3, Material 3 Adaptive, Hilt, Room, DataStore), o tema a partir de `docs/design/design-tokens.md`, a navegação com telas placeholder, as entidades Room iniciais, a interface `PageRenderer` sem implementação e o `signingConfig` de release lido de variáveis de ambiente. O CI precisava ficar verde e gerar o APK de debug.

Foi a primeira fase com código Android e a primeira com o **QA visual** no fluxo (AGENTS.md §8).

## Antes do agente: o projeto veio do Android Studio

Na versão anterior do `docs/PROMPTS-ORCA.md` (até `8418a38`), o prompt da Fase 2 pedia ao agente "Crie o projeto conforme a seção 3". Na Fase 2 isso mudou: entre 11:02 e 11:06, o mantenedor criou o projeto **pelo Android Studio** (New Project → Empty Activity, pacote `dev.tiago.tankoreader`, minSdk 26, Kotlin DSL, na raiz do worktree), fez o primeiro Gradle sync e só depois colou o prompt. O agente começou commitando o template sem alterações (`chore(8): template Empty Activity do Android Studio`) e adaptou o projeto em commits separados.

O prompt novo entrou no próprio PR #30, no commit `docs(prompts): atualiza prompts para o estado atual do projeto`, com o texto atualizado pelo mantenedor. O motivo, nas palavras do mantenedor: "achei loucura o agente escrever à mão cada arquivo que o Android Studio gera". Ele preferiu a estrutura oficial do template, com o agente adaptando por cima. O commit separado do template deixa o diff do agente visível em relação ao padrão (o squash junta tudo na `main`). Ver D-015.

## Agentes que rodaram

| Papel | CLI / modelo | Rodadas | Tempo |
| --- | --- | --- | --- |
| Implementador (issue #8) | Claude Code (CLI) / Claude Opus 5.5 | 6 pushes em 5 janelas de trabalho | ~59 min de trabalho somando as janelas do Registro (ver abaixo) |
| Revisor | Claude Code (CLI) / Claude Opus 5.5 | 4 (mudanças pedidas → aprovado → aprovado → aprovado) | não registrado; só os horários de publicação |
| QA visual | Claude Code (CLI) / Claude Opus 5.5 | 2 (divergências → corrigido) | não registrado; só os horários de publicação |

São 3 agentes, todos com Claude Code / Opus 5.5. Se o Revisor e o QA rodaram num chat novo a cada rodada ou no mesmo chat: não registrado.

Janelas de trabalho do implementador, pelo Registro do PR #30 (horário -03):

| Janela | Início → fim | Duração |
| --- | --- | --- |
| Primeira entrega | 11:09 → 11:30 | 21 min |
| Ajustes pós-revisão do Tiago (trava de orientação) | 11:35 → 11:37 | 2 min |
| Ajustes pedidos pelo Revisor | 11:46 → 11:59 | 13 min |
| Decisões do Tiago sobre o backup | 12:37 → 12:45 | 8 min |
| Correções do QA visual | 13:01 → 13:16 | 15 min |
| **Total** | | **59 min** |

Do início do implementador ao merge foram 2h19 (11:09 → 13:28). Contando a criação do projeto no Android Studio (11:02–11:06), a fase durou cerca de 2h25. A diferença são as esperas pelo Revisor, pelo QA, pelo CI e pelas decisões do mantenedor.

## O que o implementador gerou

Resumo do que entrou na `main` (`3fea20b`, 162 arquivos, +4328/−177, 24 commits na branch):

- **Build:** version catalog com Compose BOM 2026.12.00, Material 3, Material 3 Adaptive, Navigation Compose (rotas `@Serializable`), Hilt 2.61, Room 2.8.5 (KSP, schema exportado em `app/schemas/`) e DataStore 1.3.0. AGP 9.5.3, Gradle 9.9.4, Kotlin 2.4.21, compileSdk/targetSdk 37 (minor 2), minSdk 26.
- **Assinatura de release** por `SIGNING_STORE_FILE`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS` e `SIGNING_KEY_PASSWORD`. Sem elas, o release sai sem assinatura. Verificado localmente com um keystore temporário (`apksigner verify`).
- **Tema** a partir dos tokens: escuro AMOLED (padrão) e claro, `TankoColors` via `CompositionLocal`, tipografia, formas e espaçamento. "Cor do sistema no destaque" troca só os papéis `tertiary*` (Android 12+). O leitor usa sempre o esquema escuro (`ReaderTheme`).
- **Fontes** Inter e Inter Tight variáveis em `res/font/`, com licenças em `assets/licenses/`.
- **Navegação:** Onboarding → Biblioteca → Agrupador → Série → Leitor, mais Configurações → Pastas da biblioteca. O onboarding só aparece uma vez.
- **Layout adaptativo** pela window size class: compact com app bar; medium (tablet em pé) com navigation rail de 80 dp; expanded (tablet deitado) com rail e contorno de 2 painéis.
- **Configurações funcional**, seguindo o mockup `11-configuracoes.html`: Tema (diálogo M3 de 328 dp) e cor dinâmica salvos no DataStore.
- **Room:** `LibraryRoot`, `Folder` (GROUP/SERIES), `Document`, `ReadingProgress` e `SeriesSettings`, mais os DAOs. `ReadingProgress` e `SeriesSettings` não têm FK, para o progresso sobreviver à remoção da pasta (regra 1b).
- **`PageRenderer`** (`render/PageRenderer.kt`): `open(uri)` devolve um `RenderedDocument` (`pageCount`, `renderPage`, `close`), com erros tipados. Sem implementação (Fase 3).
- **Travar orientação** como preferência global no DataStore, ainda sem UI.
- **Nenhum dado sai do aparelho:** `allowBackup="false"` e `data_extraction_rules.xml` excluindo tudo.
- **Testes:** 10 no total. `ReadingProgressTest` (4), `UserPreferencesRepositoryTest` (1), `LastScanLabelTest` (4) e `OnboardingViewModelTest` (1). Um `@TankoPreviews` (celular + tablet) por tela.

Números do Registro: build limpo `lintDebug testDebugUnitTest assembleDebug` em 32 s; APK debug de 15,8 MB (as fontes somam ~1,4 MB); cold start no emulador ~1,6 s (`am start -W`, debug). Lint com 3 avisos `NewerVersionAvailable` (Kotlin 2.5.0), mantidos de propósito.

### Prints do implementador

18 prints em [`artefatos/fase-2/`](artefatos/fase-2/) (1,3 MB), emulador Pixel e Pixel Tablet, API 37:

- Celular, tema escuro: [onboarding](artefatos/fase-2/01-onboarding.png), [biblioteca](artefatos/fase-2/02-biblioteca.png), [agrupador](artefatos/fase-2/03-agrupador.png), [série](artefatos/fase-2/04-serie.png), [leitor](artefatos/fase-2/05-leitor.png), [configurações](artefatos/fase-2/06-configuracoes.png), [pastas da biblioteca](artefatos/fase-2/07-pastas-da-biblioteca.png), [diálogo de tema](artefatos/fase-2/10-configuracoes-dialogo-tema.png).
- Celular, tema claro: [configurações](artefatos/fase-2/08-configuracoes-tema-claro.png), [biblioteca](artefatos/fase-2/09-biblioteca-tema-claro.png), [cor dinâmica](artefatos/fase-2/11-configuracoes-cor-dinamica-claro.png), [leitor com cor dinâmica](artefatos/fase-2/12-leitor-tema-claro-cor-dinamica.png).
- Tablet em pé (800 dp, medium): [biblioteca](artefatos/fase-2/13-tablet-biblioteca.png), [configurações](artefatos/fase-2/14-tablet-configuracoes.png), [diálogo de tema](artefatos/fase-2/15-tablet-dialogo-tema.png), [pastas](artefatos/fase-2/16-tablet-pastas-da-biblioteca.png), [série](artefatos/fase-2/17-tablet-serie.png).
- Tablet deitado (expanded): [biblioteca](artefatos/fase-2/18-tablet-deitado-biblioteca.png).

Os prints `01`–`09` são da primeira entrega; `10`–`12` vieram depois da 1ª revisão; `13`–`18` depois do QA visual. Os prints `05`, `06`, `08`, `10` e `11` foram refeitos ao longo do PR.

## Rodadas no PR #30

| # | Hora (-03) | Quem | Head | O que aconteceu |
| --- | --- | --- | --- | --- |
| 1 | 11:29 | Implementador | `e1f8f67` | PR aberto: template, build, tema, Room, navegação, prints `01`–`09` |
| 2 | 11:35 | Implementador | `cd24c85` | Decisões do Tiago no chat: trava de orientação global (AGENTS §5) e `PageRenderer` aprovado |
| — | 11:41 | **Revisor, 1ª rodada** | `cd24c85` | Mudanças pedidas (2 bloqueantes, 6 não bloqueantes) |
| 3 | 11:46 | Implementador | `29bf570` | Branch reescrita com o e-mail noreply (force-push só da branch) |
| 4 | 11:59 | Implementador | `54fb348` | Correções do Revisor: Configurações pelo mockup, backup desligado, duplo toque, flash, cor dinâmica no leitor |
| 5 | 12:39 | Implementador | `9a95ef5` | Decisões do Tiago: excluir também a transferência entre aparelhos (AGENTS §7) |
| — | 12:46 | **Revisor, 2ª rodada** | `9a95ef5` | Aprovado |
| — | 12:59–13:00 | **QA visual, 1ª rodada** | `dadc856` | Prints `p-*`/`t-*` commitados na branch; 4 divergências no tablet e no tema claro |
| 6 | 13:15 | Implementador | `0b415fb` | Correções do QA: rail, coluna de 640 dp, diálogo de 328 dp, texto da cor dinâmica |
| — | 13:20 | **Revisor, 3ª rodada** | `0b415fb` | Aprovado, com os prints quebrados do QA apontados |
| — | 13:23–13:24 | **QA visual, 2ª rodada** | `f922862` | Mockups refeitos e prints `r2-t-*`; itens 1 a 4 conferidos |
| — | 13:26 | **Revisor, 4ª rodada** | `f922862` | Aprovado (o commit só mexe em prints do QA) |
| — | 13:28 | Mantenedor | `3fea20b` | Squash and merge; issue #8 fechada |

Os horários das rodadas do implementador são os do push (CI). Foram 8 execuções de CI, todas verdes, de 2:47 a 4:04 min cada (já com Gradle). Os hashes `e1f8f67` e `cd24c85` não existem mais na branch: a reescrita do e-mail gerou commits novos.

Foram 6 pushes do implementador (as 5 janelas de trabalho do Registro, mais a reescrita do e-mail, que subiu às 11:46, no início da janela de ajustes do Revisor), 2 commits do QA visual na branch e 4 rodadas do Revisor. Nenhum commit chegou ao merge sem revisão: a 4ª rodada existe só para cobrir o `f922862` do QA (regra D-014).

## O que o Revisor apontou

### 1ª rodada (11:41, head `cd24c85`): mudanças pedidas

Bloqueantes:

1. **Configurações não seguia o mockup 11.** Tema era um `SegmentedButton` de 3 opções, que não existe no design; faltavam os ícones das linhas; "Sobre" mostrava "Versão / 0.1.0"; o subtítulo da cor dinâmica diferia do texto aprovado. O Revisor sugeriu registrar o seletor de tema como decisão do Tiago, em vez de inventar.
2. **`allowBackup="true"` com as regras vazias do template.** O Auto Backup mandaria o Room e o DataStore para o Google Drive, contra o "100% offline", e um restore traria `tree_uri` sem a permissão do SAF (`SecurityException` na varredura da Fase 4).

Não bloqueantes:

3. `ReaderTheme` perdia o acento dinâmico no tema claro.
4. Duplo toque em "Abrir biblioteca" empilhava duas Bibliotecas, e a lambda de navegação ficava presa no `viewModelScope`.
5. Flash preto ao abrir no tema claro (`windowBackground` sempre preto).
6. Testes da §7: só o progresso estava coberto; os outros dependem da varredura.
7. **E-mail corporativo nos commits**, num repositório público (ver abaixo).
8. Detalhes: `@StringRes` faltando, concatenação de string nos placeholders e o switch da cor dinâmica sem `toggleable`.

Veredito: "mudanças pedidas — a tela de Configurações diverge do mockup aprovado e o Auto Backup ligado manda os dados do app para a nuvem, contra o escopo offline."

### 2ª rodada (12:46, head `9a95ef5`): aprovado

Os 7 primeiros itens foram resolvidos ou viraram pendência declarada. Destaques do Revisor:

- Backup "resolvido, e melhor que o pedido": as regras excluem também a transferência entre aparelhos, que o `allowBackup="false"` sozinho não cobre no Android 12+ e que ele não tinha apontado.
- Flash resolvido no Android 12+ com `setSplashScreenTheme`, sem dependência nova. No Android 8–11 ficou como pendência, por decisão do Tiago.
- Os 18 commits do PR usam o e-mail noreply. O commit inicial da `main` (`8568a31`) e branches antigas no remoto ainda têm o e-mail antigo; limpar isso exige reescrever a `main` protegida.

Não bloqueante que sobrou: o switch "Cor do sistema no destaque" não anuncia ligado/desligado no TalkBack (item 8 da 1ª rodada).

### 3ª rodada (13:20, head `0b415fb`): aprovado

Conferiu as 4 correções do QA visual (rail por window size class, coluna de 640 dp, diálogo de 328 dp, texto novo da cor dinâmica). Apontou, sem bloquear:

1. **Prints do QA quebrados:** `mockup-11-configuracoes.png` e `mockup-12a-pastas-celular.png` eram o mesmo arquivo (SHA idêntico, 5 KB), totalmente preto. O Revisor pediu para corrigir "para o Cronista não registrar um artefato vazio".
2. Configurações no tablet deitado não segue o mockup 13b (lista | detalhe); faltava registrar em Pendências.
3. Acessibilidade do switch, repetido da 2ª rodada.

### 4ª rodada (13:26, head `f922862`): aprovado

O commit do QA só troca e adiciona prints em `docs/diario/artefatos/qa/pr-30/`. Resolve o item 1 da 3ª rodada; os itens 2 e 3 continuam não bloqueantes.

## O que o QA visual apontou (primeira vez no projeto)

### 1ª rodada (13:00, build do commit `9a95ef5`)

Testou o APK do CI (`app-debug-pr-30`, run [49324405142](https://github.com/Xtiago87/tanko-reader/actions/runs/49324405142)) no emulador Pixel (compact) e no Pixel Tablet em pé (800 dp, medium). Prints em [`artefatos/qa/pr-30/`](artefatos/qa/pr-30/): `p-*` celular, `t-*` tablet, `mockup-*` mockups renderizados para comparar.

Conferiu sem problemas: a pilha de navegação, o leitor imersivo (preto também no tema claro, [p-14](artefatos/qa/pr-30/p-14-leitor-claro.png)), Configurações contra o mockup 11 no celular ([p-06](artefatos/qa/pr-30/p-06-configuracoes-escuro.png)), o diálogo de Tema nos três modos, o tema Sistema seguindo `cmd uimode night` ([p-17](artefatos/qa/pr-30/p-17-sistema-claro.png), [p-18](artefatos/qa/pr-30/p-18-sistema-escuro.png)) e a cor dinâmica só no acento ([p-19](artefatos/qa/pr-30/p-19-cor-dinamica-ligada.png)).

Divergências:

1. **Tablet em pé sem navigation rail.** O código só testava `WIDTH_DP_EXPANDED_LOWER_BOUND`, então o medium caía no layout de celular ([t-02](artefatos/qa/pr-30/t-02-biblioteca.png)). Os mockups 02a/13a e o design-tokens §3 pedem rail de 80 dp.
2. **Configurações esticada no tablet** ([t-06](artefatos/qa/pr-30/t-06-configuracoes-escuro.png)); o 13a usa uma coluna de ~640 dp.
3. **Diálogo de Tema com ~560 dp no tablet** ([t-10](artefatos/qa/pr-30/t-10-dialogo-tema-claro.png)); o design-tokens §6 pede 328 dp.
4. **"O fundo continua preto" no tema claro**, onde o fundo é branco ([p-09](artefatos/qa/pr-30/p-09-configuracoes-claro.png)). Marcado como decisão de produto.
5. *(nit)* Textos provisórios de Pastas da biblioteca e títulos com IDs ("Série #2").

Bugs funcionais: nenhum. Tablet deitado não testado: a rotação por `user_rotation` não funcionou no primeiro roteiro.

Veredito: "✅ Funcional e fiel ao mockup 11 no celular; ⚠️ no tablet em pé falta o rail e há larguras esticadas."

O mantenedor mandou corrigir os itens 1 a 4. O item 5 ficou como está.

### 2ª rodada (13:24, build do commit `0b415fb`)

Testou no tablet em pé e deitado. Os 4 itens passaram: rail com "T." e "Ajustes" ([r2-t-01](artefatos/qa/pr-30/r2-t-01-biblioteca-em-pe.png)), rail com 2 painéis no deitado ([r2-t-08](artefatos/qa/pr-30/r2-t-08-biblioteca-deitado.png)), coluna centralizada ([r2-t-02](artefatos/qa/pr-30/r2-t-02-configuracoes-em-pe.png)), diálogo medido em ~328–329 dp ([r2-t-03](artefatos/qa/pr-30/r2-t-03-dialogo-tema-em-pe.png)) e o texto novo ([r2-t-04](artefatos/qa/pr-30/r2-t-04-configuracoes-claro-em-pe.png)). Também refez os renders dos mockups 11, 12a, 13a e 02a, que antes estavam pretos ou mal cortados. Os renders atuais (`f922862`) são os corretos: [mockup-11](artefatos/qa/pr-30/mockup-11-configuracoes.png).

A assinatura do APK mudou entre os builds do CI, e o QA precisou desinstalar antes de instalar.

Veredito: "✅ Itens 1 a 4 corrigidos no tablet em pé e deitado."

No total, a pasta `artefatos/qa/pr-30/` tem 51 arquivos (4,5 MB).

## O e-mail de trabalho nos commits

Na 1ª rodada, o Revisor notou que o autor dos commits usava um **e-mail corporativo**, num repositório público. O `git config user.email` local apontava para o e-mail de trabalho do mantenedor desde o kit inicial. Todos os commits das Fases 0 e 1 nas branches também têm esse e-mail.

A pedido do Tiago, o implementador reescreveu o autor de todos os commits da branch para o e-mail **noreply do GitHub** (`git rebase --exec "git commit --amend --no-edit --reset-author"`) e fez force-push só da `feat/8-projeto-base`. O Revisor conferiu pela API do GitHub: os 18 commits da 2ª rodada, os 23 da 3ª e o commit do QA usam o noreply como autor e committer.

O que ficou: o commit inicial da `main` (`8568a31`, feito direto na `main`) e as branches antigas no remoto (`design/*`, `docs/diario-fase-0`, `docs/diario-fase-1`, `chore/1-estrutura-repo`) ainda trazem o e-mail. Os squash merges anteriores na `main` já usavam o noreply. Limpar o `8568a31` exigiria reescrever a `main` protegida.

**Decisão do Tiago: não reescrever a `main`.** Reescrever não tiraria o e-mail dos commits guardados nos PRs antigos; só recriando o repositório, e isso não vale o trabalho. É um e-mail de trabalho que já aparece em assinaturas e documentos. Daqui para frente, os commits usam o noreply. As branches antigas já mergeadas podem ser apagadas (D-025).

Atenção para quem apagar: as branches `design/5-b-papel` e `design/6-c-material-you` não foram mergeadas, e o [diário da Fase 1](fase-1-design.md) aponta para os prints das direções B e C que só existem nelas. Apagar essas duas quebra os links.

## Problemas e como foram resolvidos

Do Registro do PR #30:

- **AGP 9.0.1 do template incompatível** com o AndroidX atual (core 1.19 e Compose 1.13 exigem AGP ≥ 9.1 e compileSdk 37.1+). Subiu para AGP 9.5.3 e Gradle 9.9.4. Como o `./gradlew wrapper` não roda com o projeto quebrado, o `gradle-wrapper.properties` foi ajustado à mão (com o SHA-256) e o wrapper regenerado depois.
- **Kotlin 2.5.0 quebra o Hilt 2.61** ("Metadata version 2.5.0, maximum supported 2.4.0"). Ficou no 2.4.21, com comentário no `libs.versions.toml`.
- **Ícones da status bar invisíveis** no tema escuro, porque o `enableEdgeToEdge()` segue o sistema. Agora o `SystemBarStyle` segue o tema do app.
- **Primeiro toque no leitor imersivo** foi para o aviso "Viewing full screen" do sistema, o que atrapalhou o roteiro via `adb`. Não é bug do app.
- **Lint:** `PluralsCandidate` em "100% offline" (`formatted="false"`), `RedundantLabel` no manifest, e, na revisão, `LocalDate.ofInstant` (API 34) e `dynamic*ColorScheme` sem checagem de API.
- **Primeiro fix do flash não funcionou:** o código comparava com `UiModeManager.getNightMode()`, que devolve o modo do sistema. Testando `setApplicationNightMode`, apareceu uma splash branca de ~1 s na primeira abertura. A solução foi `setSplashScreenTheme` com o manifest no tema escuro. Medição: abertura a frio gravada com `screenrecord` e amostrada com ffmpeg; antes do fix, 34 quadros pretos (~1,1 s) no tema Claro.
- **Prints do build errado:** um `adb install` falhou em silêncio (APK do CI, assinado com outra chave) e os prints saíram do build antigo. O agente percebeu porque o texto novo não aparecia no dump da tela, desinstalou e refez os prints.
- **Tablet do emulador com orientação natural deitada:** `user_rotation 1` deixa em pé.
- **Commit com arquivos errados:** remoções de XML já estavam no stage e entraram no commit errado. Os dois commits foram refeitos na ordem certa, com a árvore final igual à testada.
- **Renders pretos do QA** (ver 3ª rodada do Revisor): corrigidos pelo QA no `f922862`.

## Resultado

A `main` (`3fea20b`) tem o projeto Android base, que compila, passa em 10 testes e no lint, e gera o APK de debug no CI. As telas são placeholders, mas o tema, a navegação, o layout adaptativo (compact, medium e expanded) e a tela de Configurações já seguem o design aprovado. A issue #8 foi fechada às 13:28.

Pendências declaradas no PR #30:

- Telas placeholder com IDs fixos até existir a varredura (Fase 4).
- `PageRenderer` sem implementação (Fase 3).
- Testes da §7 que dependem da varredura: ordenação natural, classificação de pastas, próximo capítulo e progresso por série (Fase 4).
- Flash preto no Android 8 a 11 no tema claro (decisão do Tiago).
- Rail sem itens de seção (vêm das pastas raiz, Fase 4). Agrupador, Série e Leitor no tablet sem rail, porque não há mockup de tablet para essas telas.
- Configurações no tablet deitado ainda não segue o mockup 13b (Fase 4).
- TalkBack não anuncia o estado do switch "Cor do sistema no destaque" (Fase 4). O Revisor apontou isso em 3 das 4 rodadas.
- Textos de tela provisória (item 5 do QA) e textos sem mockup ("Nenhuma pasta adicionada", "Nenhuma busca ainda", diálogo de Tema), aprovados pelo Tiago por enquanto.
- O switch de "Travar orientação" e o `requestedOrientation` entram com o leitor.

Pendências que vinham da Fase 1:

- As issues #5 e #6 foram fechadas à mão em 14/12, às 10:51 e 10:52, com comentário de referência.
- O contraste do `inverseAccent` continua com os números antigos (5,1:1 e 6,0:1) em `docs/design/design-tokens.md`, linha 74. Os valores reais são 4,6:1 e 5,9:1.
- As branches `design/5-b-papel` e `design/6-c-material-you` continuam no remoto, e os links para os prints delas funcionam.

Fora da fase: as issues #9 a #11 (duelo do motor) são as próximas.

## Decisões da fase

Ver [decisoes.md](decisoes.md), entradas D-015 a D-025.
