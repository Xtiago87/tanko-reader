# Fase 3 — Motor de renderização (duelo PdfRenderer × PDFium)

**Período:** de 14/12/2026, 13:46, a 15/12/2026, 20:29 (horário de Brasília)
**Issues:** [#9](https://github.com/Xtiago87/tanko-reader/issues/9) (PdfRenderer), [#10](https://github.com/Xtiago87/tanko-reader/issues/10) (PDFium), [#11](https://github.com/Xtiago87/tanko-reader/issues/11) (comparar e decidir)
**PRs:** [#32](https://github.com/Xtiago87/tanko-reader/pull/32) (PdfRenderer, mergeado por squash em `f499438`) e [#33](https://github.com/Xtiago87/tanko-reader/pull/33) (PDFium, fechado sem merge)
**Diário:** issue [#20](https://github.com/Xtiago87/tanko-reader/issues/20)

## Objetivo

Escolher o motor que vai renderizar as páginas de PDF, a decisão que o AGENTS.md §3 deixou para esta fase. Foi um duelo: dois agentes em paralelo, cada um num worktree, com o mesmo prompt (`docs/PROMPTS-ORCA.md`, Fase 3). Só mudava o motor:

- **#9:** `android.graphics.pdf.PdfRenderer`, do sistema e sem dependência;
- **#10:** PDFium por uma binding Android mantida, com a escolha justificada no PR.

Cada agente implementaria a interface `PageRenderer` e um leitor mínimo de teste, numa tela de debug escondida na Biblioteca. O leitor teria pager com RTL, pré-carga de 2 páginas à frente e 1 atrás, render na resolução real com re-render ao dar zoom, pinch e double-tap, e métricas de tempo e memória. Também entraria um teste instrumentado que vira 50 páginas medindo frames perdidos. O prompt pedia ainda números, prós e contras e a hora de início e fim no Registro.

A decisão (issue #11) ficava com o mantenedor: instalar os dois APKs no tablet, abrir o mesmo volume nos dois e comparar.

## Agentes que rodaram

| Papel | CLI / modelo | Tempo (do Registro) |
| --- | --- | --- |
| Agente 1, PdfRenderer (#9 → PR #32) | Claude Code (CLI, dentro do Orca) / Claude Opus 5.5 | 14/12, 13:46 → 14:13 (27 min) + medição no tablet, 14:15 → 14:21 (6 min). 15/12, 17:33 → 18:00 (27 min). **Total: 60 min** |
| Agente 2, PDFium (#10 → PR #33) | Claude Code (CLI, worktree do Orca) / Claude Opus 5.5 | 14/12, 13:46 → 14:50. **64 min**, contando uma pausa à espera do emulador (duração da pausa: não registrada) |
| Revisor (só no PR #32) | Claude Code (CLI, dentro do Orca) / Claude Opus 5.5 | não registrado; revisão publicada em 15/12 às 18:03 |
| Mantenedor (decisão, #11) | teste manual dos dois APKs de debug no tablet real | ~8 min (14/12, ~17:40 → 17:48) |

Os dois agentes começaram no mesmo minuto (13:46). Se a rodada de 15/12 do agente 1 rodou no mesmo chat ou num chat novo: não registrado. O tempo do Revisor não foi medido. O comentário com os itens herdados na issue #14 (15/12, 19:24) também é do agente 1, fora das janelas do Registro: não registrado quanto tempo levou. O agente 2 não teve segunda rodada. O PR #33 não passou pelo Revisor.

## O que cada agente gerou

### Agente 1 — PdfRenderer ([PR #32](https://github.com/Xtiago87/tanko-reader/pull/32))

28 arquivos, +1754/−5, 8 commits. Nenhuma dependência nova.

- **`SystemPdfPageRenderer`**: uma thread de render por documento, porque o PdfRenderer não é thread-safe e só abre uma página por vez. A thread roda em prioridade de background, o fundo é branco e os erros viram `PageRendererException` (corrompido, senha, ilegível). Fica ligado por Hilt em `di/RenderModule.kt`, e trocar de motor é mudar uma linha.
- **Interface `PageRenderer`** com dois métodos novos: `pageSize(index)` e `renderRegion(...)`, que re-renderiza só a região visível no zoom (D-027).
- **Tela de debug** (`ui/debug/`), aberta com um toque longo em "SÉRIES" na Biblioteca. A rota só existe com `BuildConfig.DEBUG`. Tem pager com chave "Direita → esquerda", pré-carga 2+1 (a página atual primeiro), render no tamanho em pixels da área do leitor, pinch até 5× e double-tap 2,5×. O swipe só funciona sem zoom. As métricas ao vivo mostram render médio/último/máximo, zoom, abertura, memória dos bitmaps e heap nativo/Java. Há uma chave **Cobrir página** e estado de erro amigável.
- **`RenderMath`** e **`RenderStats`**, com testes unitários (`RenderMathTest`, 11 testes; `RenderStatsTest`, 2).
- **Testes instrumentados** com PDF sintético gerado no próprio teste: `PageFlipJankTest` (50 viradas, linha de base sem PDF na mesma execução, falha acima de +15 p.p. ou com mais de 4 páginas no cache), `SystemPdfPageRendererTest` e `ZoomablePageTest`. Com o `ExampleInstrumentedTest`, são 8 de 8 passando no `Pixel` (API 37) e, em 15/12, no `Pixel_Tablet`.

Prints em [`artefatos/fase-3/pdfrenderer/`](artefatos/fase-3/pdfrenderer/) (11 arquivos, 1,2 MB):

- Celular: [01 tela vazia](artefatos/fase-3/pdfrenderer/01-tela-debug-vazia.png), [02 métricas após 60 páginas](artefatos/fase-3/pdfrenderer/02-metricas-apos-60-paginas.png) (Volume 01, página coberta), [03 zoom 2,5× com render da região](artefatos/fase-3/pdfrenderer/03-zoom-2.5x-render-regiao.png) (Volume 01, página coberta), [04 PDF corrompido](artefatos/fase-3/pdfrenderer/04-erro-pdf-corrompido.png), [05 sintético página inteira](artefatos/fase-3/pdfrenderer/05-sintetico-pagina-inteira.png), [06 sintético zoom nítido](artefatos/fase-3/pdfrenderer/06-sintetico-zoom-2.5x-nitido.png), [07a](artefatos/fase-3/pdfrenderer/07a-zoom-recorte-antes-rerender.png)/[07b](artefatos/fase-3/pdfrenderer/07b-zoom-recorte-depois-rerender.png) (recorte do zoom antes e depois do re-render), [08 sintético RTL](artefatos/fase-3/pdfrenderer/08-sintetico-rtl-pagina-2.png).
- Tablet: [09 métricas](artefatos/fase-3/pdfrenderer/09-tablet-metricas-apos-60-paginas.png) e [10 zoom com render da região](artefatos/fase-3/pdfrenderer/10-tablet-zoom-2.5x-render-regiao.png) (Volume 01, página coberta). Foram refeitos em 15/12 com o código novo, e as métricas são de **depois de 93 páginas** (pág. 91), apesar do "60" no nome do arquivo. O Revisor sugeriu renomear, e o nome ficou como estava.

### Agente 2 — PDFium ([PR #33](https://github.com/Xtiago87/tanko-reader/pull/33), fechado sem merge)

25 arquivos, +1545/−4, 8 commits.

- **Binding `io.legere:pdfiumandroid` 2.0.3** ([PdfiumAndroidKt](https://github.com/johngray1965/PdfiumAndroidKt)). Mantida (2.0.3 de 26/07/2026), Apache-2.0, API com corrotinas e lock global, binários para 4 ABIs e senha separada de corrupção. Descartou `barteksc/pdfium-android` (último release em 2018) e `mhiew/pdfium-android` (2022).
- **`PdfiumPageRenderer`** com `pageRetentionCount = 1`: a retenção padrão de 8 páginas da lib levava a memória nativa a 224 MB na pág. 101, e com 1 caiu para 128 MB.
- A mesma extensão da interface (`pageSize` e `renderRegion`), com assinatura diferente: `PageSize(Float)` e `android.graphics.Rect`.
- `prepareToDraw()` depois do render: no teste do tablet, os frames perdidos caíram de ~9,5% para ~6,9%.
- Tela de debug com a mesma entrada (toque longo em "SÉRIES"), `PageBitmapWindow`, "Cobrir páginas" desenhada no retângulo transformado (cobre também com zoom) e nome do arquivo lido de `OpenableColumns.DISPLAY_NAME`.
- Testes: `PageMathTest` (13 unitários) e `PageTurnJankTest` (instrumentado, PDF sintético de 60 páginas com seed fixa, limite de sanidade de 50%).

Prints (páginas cobertas): ficaram só na branch `feat/10-motor-pdfium`, commit `074f042`, e não vieram para a `main`. A branch **não será apagada**, pela mesma regra das branches `design/5-b-papel` e `design/6-c-material-you` da Fase 1, então os links continuam válidos:
[01 tablet 50 páginas](https://github.com/Xtiago87/tanko-reader/blob/074f042/docs/diario/artefatos/fase-3/pdfium/01-tablet-50-paginas.png), [02 tablet zoom](https://github.com/Xtiago87/tanko-reader/blob/074f042/docs/diario/artefatos/fase-3/pdfium/02-tablet-zoom-alta-resolucao.png), [03 tablet RTL](https://github.com/Xtiago87/tanko-reader/blob/074f042/docs/diario/artefatos/fase-3/pdfium/03-tablet-rtl.png), [04 nitidez com PDF sintético](https://github.com/Xtiago87/tanko-reader/blob/074f042/docs/diario/artefatos/fase-3/pdfium/04-tablet-zoom-nitidez-pdf-sintetico.png), [05 celular 100 páginas](https://github.com/Xtiago87/tanko-reader/blob/074f042/docs/diario/artefatos/fase-3/pdfium/05-celular-100-paginas.png), [06 celular zoom](https://github.com/Xtiago87/tanko-reader/blob/074f042/docs/diario/artefatos/fase-3/pdfium/06-celular-zoom-alta-resolucao.png) e [07 PDF corrompido](https://github.com/Xtiago87/tanko-reader/blob/074f042/docs/diario/artefatos/fase-3/pdfium/07-celular-pdf-corrompido.png). São 7 PNG, ~786 KB.

## Linha do tempo

| Quando (-03) | Quem | O que aconteceu |
| --- | --- | --- |
| 14/12, 13:46 | Agentes 1 e 2 | Começam em paralelo |
| 14/12 (hora não registrada) | Agentes 1 e 2 | Os dois disputam o emulador `Pixel_Tablet` (ver abaixo) |
| 14/12, 14:13 | Agente 1 | PR #32 aberto (4 commits); CI verde |
| 14/12, 14:15–14:21 | Agente 1 | Medição no tablet liberado; prints 09–10 (`5a1d32a`); CI verde |
| 14/12, 14:28 | Agente 2 | `prepareToDraw` (`dcfa048`) |
| 14/12, 14:49 | Agente 2 | PR #33 aberto (8 commits); CI verde |
| 14/12, ~17:40–17:48 | Mantenedor | Testa os APKs de debug dos dois PRs no tablet real, com o Volume 01, e escolhe o PdfRenderer |
| 15/12, 17:33 | Agente 1 | 2ª rodada: "PdfRenderer escolhido; portar as otimizações do #33 e medir de novo" |
| 15/12, 17:34 | Mantenedor | Fecha o PR #33 sem merge, com o motivo comentado; issue #10 fechada |
| 15/12, 17:57 | Agente 1 | Push de `perf(9)`, `test(9)` e prints refeitos (`652df39`); CI verde |
| 15/12, 18:03 | Revisor | Revisão do `652df39`: **aprovado**, com 6 pontos não bloqueantes |
| 15/12, 19:24 | Agente 1, pela conta do mantenedor | Comentário na issue #14 com os 4 itens herdados da revisão, a pedido do Tiago |
| 15/12, 19:26 | Mantenedor | Merge por squash do #32 em `f499438`; issue #9 fechada |
| 15/12, 20:29 | Mantenedor | Fecha a issue #11 com o resumo da decisão |

Horários a partir do GitHub (UTC −3) e dos Registros. CI: 4 execuções nos dois PRs, todas verdes, de 1:45 a 2:11 min. O comentário da #14 foi escrito pelo agente 1 (Claude Code / Opus 5.5) a pedido do Tiago e publicado com o `gh` da conta dele. Por isso aparece como autor `Xtiago87`.

## Os números de cada motor

Todos os números são de **emulador**. No tablet real não houve medição, só avaliação subjetiva (ver "A decisão").

### Primeiras medições (14/12), cada agente com o seu harness

| | PdfRenderer (#32) | PDFium (#33) |
| --- | --- | --- |
| Teste de 50 viradas, tablet (`Pixel_Tablet`) | linha de base ~17,6%; motor **14,7–15,2%** | **6,8%** (rodadas anteriores 6,5–7,3%) |
| Teste de 50 viradas, celular (`Pixel`) | linha de base 17,9–21,8%; motor **20,8–22,2%** | **8,1%** (8,0–8,4%) |
| Render por página, Volume 01, tablet | média 95 ms, máx. 408 ms | média 70,6 ms |
| Render por página, Volume 01, celular | média 78–83 ms, máx. 463 ms | 85,4 ms com a partida a frio; ~68 ms (págs. 51–101) |
| Zoom 2,5× (região do tamanho da tela), tablet | 60 ms | 63,8 ms |
| Bitmaps da janela de 4 páginas, tablet | 53,8 MB (67,5 com zoom) | 55,6 MB |
| Abrir o Volume 01 | 276 ms (celular), 327 ms (tablet) | não registrado |
| `gfxinfo`, swipes manuais no tablet | 10,4% com jank (30 swipes) | 8,1% (50 viradas) |
| Tamanho a mais no APK | 0 | +18,2 MB de `.so` (APK de debug com 35,9 MB) |

O Volume 01 é um mangá real: 197 páginas, 79 MB.

À primeira vista o PDFium perdia metade dos frames. **A diferença não vinha do motor.**

### O empate (15/12), o mesmo harness para os dois

Na 2ª rodada, o agente 1 rodou os dois motores no **harness e na UI do #33**, trocando só o motor, no mesmo emulador e na mesma sessão. Foram 3 execuções alternadas no `Pixel_Tablet`, com 50 viradas cada. O adaptador ficou fora do repositório.

| Motor | Frames perdidos | P90 | Render médio |
| --- | --- | --- | --- |
| PdfRenderer | 6,2% / 6,5% / 6,6% | 18,3–19,7 ms | 46–47 ms |
| PDFium | 6,2% / 6,9% / 7,0% | 18,4–20,8 ms | 48–50 ms |

O PR chamou o resultado de "empate técnico". A diferença do dia 14 vinha de duas coisas do #32:

1. **O teste.** O `PageFlipJankTest` animava o pager em `AndroidUiDispatcher.Main`, que tem um relógio de frames separado do Recomposer, e isso somava um frame de latência. Até o pager vazio da linha de base perdia ~17%. Com a animação no `rememberCoroutineScope()` da composição, a linha de base caiu para 6,5–7,9% (`test(9)`, `00e9d43`).
2. **A tela de debug.** As métricas, atualizadas a cada 500 ms, ficavam no `uiState`, e o contador de página era lido no escopo raiz. As duas coisas recompunham o pager no meio do swipe. As métricas ganharam um `StateFlow` próprio e as leituras passaram a ser por lambda (`perf(9)`, `fe40f76`).

Com o código novo, no `Pixel_Tablet` em pé:

| Métrica | #32 em 14/12 | #32 em 15/12 | #33 PDFium |
| --- | --- | --- | --- |
| Render por página, Volume 01 | 95 ms | **64,8 ms** (93 páginas), máx. 180 ms | 70,6 ms |
| Zoom 2,5× | 60 ms | **55,9 ms** | 63,8 ms |
| `gfxinfo`, 30 swipes | 10,4% | 8,5% e 8,3% | 8,1% (50 viradas) |
| `PageFlipJankTest` (tela de debug completa) | 14,7–15,2% | 8,4–9,1% (linha de base 6,5–6,9%) | — |
| Heap nativo / PSS | 98–125 MB / 170 MB | 104–164 MB / 179 MB | 109 MB / 179 MB |

Os ~2 p.p. que sobram sobre a linha de base, segundo o PR, vêm da barra de topo e do painel translúcido da tela de debug, que o harness do #33 não desenha. O tempo de abertura caiu de 327 para 52 ms, mas o próprio PR avisa que não foi ganho de código: o arquivo já estava no cache do sistema.

## A decisão

**Escolhido: PdfRenderer do sistema** (D-026).

A ordem dos fatos importa. O mantenedor decidiu **testando os dois APKs no tablet real** em 14/12, por volta das 17:40–17:48, cerca de 3 horas depois de o #33 ser aberto e antes da medição do empate. O prompt da rodada de 15/12 já começava com "PdfRenderer escolhido". O empate no mesmo harness veio depois e confirmou a decisão, sem ter sido a base dela.

Motivo, nas palavras do Tiago: no tablet real a diferença entre os dois foi imperceptível, então ficou o nativo, que não depende de mantenedor externo, e as otimizações valem para qualquer motor.

No comentário de fechamento do #33: "No tablet real a diferença de fluidez entre PDFium e PdfRenderer foi imperceptível, e o PdfRenderer (#32) é nativo: sem dependência externa, sem os +18 MB de bibliotecas nativas e sem depender de uma lib com um mantenedor só." No fechamento da #11 entram também os números do mesmo harness: frames perdidos empatados, e o PdfRenderer à frente em render por página (64,8 × 70,6 ms) e no zoom (55,9 × 63,8 ms).

Como foi o teste, segundo o Tiago: um tablet Samsung (modelo não registrado), com os APKs de debug dos PRs #32 e #33 e o mesmo Volume 01. **Não houve números medidos no aparelho.** A avaliação foi subjetiva, lendo e virando páginas com zoom, e a fluidez foi considerada imperceptivelmente diferente. A nitidez não foi comparada de forma específica, embora o prompt da #11 pedisse "fluidez, nitidez e os números da tela de debug".

A decisão foi tomada no fim da tarde de 14/12, mas só chegou ao GitHub em 15/12: às 17:33 começou a rodada do agente 1 e às 17:34 o #33 foi fechado.

### O porte das otimizações

O mantenedor pediu ao agente 1 que portasse do #33 o `pageSize`/`renderRegion` e o upload antecipado para a GPU. **As duas já estavam no #32 desde o primeiro commit, com o mesmo desenho.** Os dois agentes chegaram a elas cada um por conta própria. A única diferença era de assinatura (`PageSize(Int)`/`PageRegion` × `PageSize(Float)`/`Rect`), e o agente não mudou nada, porque o comportamento é o mesmo. A unificação ficou como pendência para o #14, "se fizer falta".

## O que o Revisor apontou

Uma rodada, só no PR #32, em 15/12 às 18:03, sobre o `652df39` (8 commits, 28 arquivos). **Veredito: aprovado.** O checklist passou por escopo e stack, main thread, design (tela de debug sem mockup, usando `ReaderTheme`/`TankoTheme`), testes, sensíveis e direitos autorais (abriu os prints 02, 03, 09 e 10 e confirmou a página coberta; nenhum `.pdf` no `git ls-files`) e Registro.

Pontos, nenhum bloqueante:

1. **Vazamento em `RendererDebugViewModel.open`:** se o job é cancelado durante `displayName`, o documento já aberto nunca é fechado (arquivo, `PdfRenderer` nativo e thread).
2. **Exceções de runtime do `PdfRenderer`** (`IllegalArgumentException`, `IllegalStateException`) e `OutOfMemoryError` não viram `PageRendererException` e derrubam o `viewModelScope`, contra o AGENTS.md §7.
3. **O código de debug vai no APK de release:** só a rota é condicionada; classes, strings e o `@HiltViewModel` estão em `src/main`.
4. **`ZoomablePage` não zera escala e deslocamento** quando o bitmap ou o viewport mudam (rotação, split-screen).
5. **Nits do teste de jank:** o limite de 4 bitmaps é medido só no fim de cada animação e não conta o tile de zoom; o ViewModel do teste nunca recebe `onCleared()`; a margem de 15 p.p. poderia cair para ~8 p.p.
6. **Nit dos prints:** renomear `09`/`10` para "…-apos-93-paginas".

O Revisor disse que os itens 1 e 2 "devem ir junto para o leitor de verdade, #14". Os itens 1 a 4 **não foram corrigidos na tela de debug**: viraram um comentário na [issue #14](https://github.com/Xtiago87/tanko-reader/issues/14#issuecomment-7751859167), com arquivo:linha no commit `652df39`, sugestão de correção e o teste esperado para cada um (D-031). O #14 também ganhou a restauração do zoom ao girar, em coordenadas relativas à página. Os itens 5 e 6 não foram aplicados nem levados para a #14.

A revisão veio depois da decisão e só do vencedor. O PR #33 não foi revisado.

## Rodadas de ajuste

| PR | Rodada | Quando | O que mudou |
| --- | --- | --- | --- |
| #32 | 1 | 14/12, 14:13 | PR aberto: motor, tela de debug, testes, prints 01–08 |
| #32 | 2 | 14/12, 14:21 | Prints do tablet 09–10, depois da medição no `Pixel_Tablet` |
| #32 | 3 | 15/12, 17:57 | `perf(9)` (métricas fora da recomposição), `test(9)` (harness no relógio da composição), prints 09–10 refeitos, tabela do empate |
| #33 | 1 | 14/12, 14:49 | PR aberto com 8 commits, já incluindo `prepareToDraw`, a retenção de 1 página e a capa com zoom |

Nenhum commit entrou depois da revisão.

## Os dois agentes no mesmo emulador

Os dois agentes precisavam do emulador `Pixel_Tablet` ao mesmo tempo, e os dois APKs têm o mesmo `applicationId`. Além disso, o `connectedAndroidTest` desinstala o app no fim, então um agente apagaria o app do outro no meio da medição.

- **Agente 1:** achou o tablet ocupado e tentou uma 2ª instância `-read-only`, que foi recusada. Mediu primeiro num emulador `Pixel` só dele e repetiu no tablet quando o mantenedor o liberou (14:15–14:21).
- **Agente 2:** parou e perguntou, e só seguiu depois da liberação. Os números de celular saíram de um AVD `Pixel` que ele subiu e desligou no fim. Ele também restaurou a rotação do tablet.

Na prática, as medições no tablet ficaram **em sequência**: primeiro o agente 1, depois o agente 2. Isso também deixou a comparação mais justa, sem um motor roubar CPU do outro no mesmo host. Em 15/12 a comparação do empate seguiu a mesma ideia, com execuções alternadas na mesma sessão.

Outro atrito do mesmo tipo: o APK da QA já instalado tinha outra assinatura, e a 1ª execução do teste falhou com `INSTALL_FAILED_UPDATE_INCOMPATIBLE`.

## O PDF com direitos autorais

As medições manuais usaram o "Volume 01.pdf", um mangá real com direitos autorais. O cuidado foi o mesmo nos dois PRs:

- o PDF foi para o emulador por `adb push` e **nunca entrou no repositório**. O Revisor conferiu que o `git ls-files` não tem nenhum `.pdf`;
- os prints do Volume 01 têm a **página coberta** ("Cobrir página" no #32, "Cobrir páginas" no #33). Aparecem só o nome do arquivo e as métricas. O #33 teve de corrigir a capa para cobrir também a página com zoom;
- os testes instrumentados geram um **PDF sintético** com `PdfDocument` (o #33 usa seed fixa), e os prints de nitidez e RTL usam esse PDF.

## Problemas e como foram resolvidos

Dos Registros:

- **Frames perdidos inflados pelo teste e pela tela de debug** (#32): ver "O empate".
- **Emulador perdendo frames mesmo sem render** (#32): linha de base medida no próprio teste.
- **P90/P99 altos** (#32, 28,5/73 ms): `prepareToDraw()` e a thread de render em prioridade de background baixaram para ~20/36 ms. No #33, `prepareToDraw` levou o tablet de ~9,5% para ~6,9%.
- **Memória nativa alta no PDFium** (#33): 224 MB na pág. 101 com a retenção padrão de 8 páginas. Com `pageRetentionCount = 1`, 128 MB.
- **Documento fechado no meio de um dispatch** (#32) chegava ao worker como cancelamento. O agente passou a checar "fechado" antes e depois do dispatch.
- **Página com erro em loop** (#32): ela vai para um conjunto de páginas com erro e mostra mensagem.
- **Pinch sem `adb`** (os dois): `adb input` não faz multitoque. O #32 cobriu com `ZoomablePageTest`, e o #33 com os testes unitários de transformação.
- **Double-tap via `adb` não disparava** (#33): 32 ms entre os toques, abaixo do mínimo de 40 ms do Compose. Resolvido com pausa de 100 ms.
- **Nome do arquivo "20"** (#33): URI do MediaStore. Agora lê `DISPLAY_NAME` fora da main thread.
- **`connectedDebugAndroidTest` desinstala o app** (os dois): parecia crash ao reabrir.
- **PDF sintético sem texto** (#32), por causa da cor de preenchimento: corrigido.
- **Emulador do tablet desligado em 15/12** (#32): subiu o `Pixel_Tablet` na porta 5556 e o colocou em pé com `user_rotation`.

## Resultado

A `main` (`f499438`) tem o `PageRenderer` com o PdfRenderer do sistema, sem dependência nova, e a tela de debug do motor, acessível só em builds de debug. Entraram também testes unitários e instrumentados e os prints em `artefatos/fase-3/pdfrenderer/`. As issues #9, #10 e #11 foram fechadas. O PR #33 foi fechado sem merge, e os prints dele continuam na branch `feat/10-motor-pdfium`, que não será apagada.

Pendências declaradas (PR #32 e issue #14):

- Os 4 itens herdados da revisão, na issue #14: documento que não fecha, exceções e OOM tratados, zoom restaurado ao girar e tela de debug fora do APK de release.
- Unificar a assinatura `PageRegion` × `Rect`, se o #14 precisar.
- Pool de bitmaps (`inBitmap`) para reduzir o vaivém de memória nativa. Hoje os bitmaps fora da janela só perdem a referência, sem `recycle()`.
- Gestos da Fase 4 (borda da página, toque nas bordas, Largura/Altura) no leitor de verdade.
- Senha em PDF na API 35+ (`LoadParams`) não implementada.
- Nits 5 e 6 do Revisor não aplicados.

Fora da fase: o leitor completo (#14) e o resto da Fase 4 (#12, #13, #15, #16) são os próximos.

## Decisões da fase

Ver [decisoes.md](decisoes.md), entradas D-026 a D-032.
