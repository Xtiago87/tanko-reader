# Fase 4 — MVP (biblioteca, leitor, configurações) e fechamento

**Período:** de 15/12/2026, 20:35, a 19/12/2026, 09:47 (horário de Brasília)
**Issues:** [#12](https://github.com/Xtiago87/tanko-reader/issues/12) (scanner), [#13](https://github.com/Xtiago87/tanko-reader/issues/13) (telas da biblioteca), [#14](https://github.com/Xtiago87/tanko-reader/issues/14) (leitor), [#15](https://github.com/Xtiago87/tanko-reader/issues/15) (configurações), [#16](https://github.com/Xtiago87/tanko-reader/issues/16) (coordenação e QA final), mais as que nasceram na fase: [#41](https://github.com/Xtiago87/tanko-reader/issues/41) (ordem natural), [#43](https://github.com/Xtiago87/tanko-reader/issues/43) (bugs do leitor), [#45](https://github.com/Xtiago87/tanko-reader/issues/45) (ícone e splash) e [#48](https://github.com/Xtiago87/tanko-reader/issues/48) (RTL e acessibilidade)
**PRs:** [#35](https://github.com/Xtiago87/tanko-reader/pull/35), [#36](https://github.com/Xtiago87/tanko-reader/pull/36), [#37](https://github.com/Xtiago87/tanko-reader/pull/37), [#38](https://github.com/Xtiago87/tanko-reader/pull/38), [#39](https://github.com/Xtiago87/tanko-reader/pull/39), [#40](https://github.com/Xtiago87/tanko-reader/pull/40), [#42](https://github.com/Xtiago87/tanko-reader/pull/42), [#44](https://github.com/Xtiago87/tanko-reader/pull/44), [#46](https://github.com/Xtiago87/tanko-reader/pull/46), [#47](https://github.com/Xtiago87/tanko-reader/pull/47) e [#49](https://github.com/Xtiago87/tanko-reader/pull/49), todos mergeados por squash. Nenhum descartado.
**Diário:** issue [#21](https://github.com/Xtiago87/tanko-reader/issues/21)

## Objetivo

Transformar o motor da Fase 3 num app usável: a biblioteca a partir das pastas do usuário (AGENTS.md §4), o leitor completo (§5) e as Configurações (§6). Depois, fechar o MVP com um QA final no celular e no tablet.

O plano (`docs/PROMPTS-ORCA.md`, Fase 4) tinha dois passos:

1. **Contratos.** Um coordenador define interfaces de repositório, modelos de domínio e UiStates compartilhados, para os worktrees não se pisarem.
2. **Trabalhadores.** Quatro agentes em paralelo, um por issue (#12 a #15), cada um no seu worktree e **sem emulador**. A validação em aparelho fica para o QA visual, um PR por vez.

Depois dos quatro merges, o QA final do MVP (#16). No meio do caminho entraram três trabalhos que não estavam no plano: os bugs do leitor achados no QA (#43), a identidade visual (#45) e os ajustes de RTL e acessibilidade do QA final (#48).

## Agentes que rodaram

| Papel | CLI / modelo | Onde rodou | Tempo (do Registro) |
| --- | --- | --- | --- |
| Coordenador (PR #35, #36, comentários na #16) | Claude Code (CLI, dentro do Orca) / Claude Opus 5.5 | worktree `chore/fase-4-contratos` | 15/12, ~20:35 → 21:15, mais 3 rodadas curtas em 16/12 (~10 + 10 + 5 min) e alguns minutos no #36. **~65 min** |
| Trabalhador #12, scanner (PR #38, depois #42) | Claude Code / Opus 5.5 | `feat/12-scanner-biblioteca` (reaproveitado no #42) | #38: 17 + 8 min. #42: 5 + 2 min. **32 min** |
| Trabalhador #13, telas da biblioteca (PR #40) | Claude Code / Opus 5.5 | `feat/13-telas-biblioteca` | 37 + 2 + 7 + 13 min. **59 min** |
| Trabalhador #14, leitor (PR #39) | Claude Code / Opus 5.5 | `feat/14-leitor` | 15 rodadas, de 16/12 10:16 a 18/12 09:18. **~150 min** somando as janelas registradas (a 4ª rodada não tem horário) |
| Trabalhador #15, configurações (PR #37) | Claude Code / Opus 5.5 | `feat/15-configuracoes` | 11 (+5) + 20 + 15 min. **~51 min** |
| Trabalhador #43, bugs do leitor (PR #44) | Claude Code / Opus 5.5 | `fix/43-leitor` | 54 + 9 + 43 + 13 + 52 min. **171 min** |
| Agente de design/identidade (PR #46) | Claude Code / Opus 5.5 | `design/45-identidade` | não registrado |
| Trabalhador #48, RTL e acessibilidade (PR #49) | Claude Code / Opus 5.5 | `fix/rtl-a11y` | não registrado |
| Revisor (Claude) | Claude Code / Opus 5.5 | chat separado | 10 revisões: #35 (2), #38 (2), #40 (3), #42 (2), #39 (1). Tempo não registrado |
| Revisor (Codex) | Codex CLI / GPT-6 | chat separado | 19 revisões: #39 (10), #44 (5), #37 (2), #46 (1), #49 (1). Tempo não registrado |
| QA visual (Claude) | Claude Code / Opus 5.5 | emuladores `Pixel` (API 37) e `Pixel_Tablet` (API 36) | 13 rodadas: #40 (2), #37 (1), #39 (5), #44 (2), #46 (1), #49 (1) e o QA final na #16. Tempo não registrado |
| QA visual (Codex) | Codex CLI / GPT-6 | `Pixel_Tablet` | 1 rodada: reteste do #37 |
| Orquestrador | Claude (chat, fora do Orca) | — | O Tiago colava as respostas dos agentes e recebia de volta a próxima mensagem. Em 18/12 o papel ganhou um documento de passagem, `docs/HANDOFF-ORQUESTRADOR.md` (commit `ae76b99`, dentro do PR #46) |
| Mantenedor | Tiago | — | decisões de produto, merges, um QA próprio no emulador (13ª rodada do #39) e o TalkBack à mão no tablet real |

Todos os implementadores, o Revisor Claude e o QA visual Claude são Claude Code / Opus 5.5. O Codex entrou nesta fase, como Revisor e, uma vez, como QA.

## O custo do paralelismo

O passo 2 rodou como planejado: em 16/12, às 10:16, os quatro trabalhadores começaram juntos, cada um no seu worktree criado de `f7ac4fb` (main com o #35). Em 37 minutos havia quatro PRs abertos com Registro e CI verde: #37 (10:25), #38 (10:33), #39 (10:35) e #40 (10:53).

O preço apareceu nos créditos. Segundo o Tiago, **com 4 agentes rodando em paralelo, o crédito estourou**. Ele colocou **R$ 20 a mais** e, a partir daí, passamos a **rodar um agente por vez**.

A regra que ficou: a economia de créditos só pesa para não rodar muitos agentes juntos, **nunca para adiar uma correção**. O documento de passagem do orquestrador escreve isso assim: "Um passo de cada vez. Nunca empilhar várias ações paralelas na mesma resposta" e "Não sugerir adiar correção só para economizar créditos (créditos só pesam para não rodar muitos agentes em paralelo)". Em que momento exato o crédito estourou: não registrado.

A mudança aparece no GitHub:

- Até a tarde de 16/12, quatro trabalhadores, o Revisor e o QA se revezavam nos mesmos PRs, com horários sobrepostos.
- Do dia 17 em diante, o trabalho vira uma fila: as rodadas do #39 (17/12 à noite e 18/12 de manhã), depois #37, #44, #46, #47 e #49, um de cada vez.
- Entre a 3ª rodada do #39 (16/12, 16:27) e a 5ª (17/12, 19:27) há ~27 horas sem trabalho de agente registrado. Motivo da pausa: não registrado.
- Para poupar o limite do Claude, a revisão passou para o Codex (ver "O Codex revisando o Claude").

### O limite do Claude no fim do MVP

No fim do MVP, o **limite semanal do Claude estava em ~14%**, segundo o Tiago. Por isso foi criado o `docs/HANDOFF-ORQUESTRADOR.md` (commit `ae76b99`, dentro do PR #46): papéis, fluxo de cada PR, formatos de revisão e QA, regras aprendidas, estado atual e decisões de produto, para o **Codex assumir a orquestração se preciso**. O documento também prevê migrar o trabalhador e o QA para o Codex se o limite acabar. Isso não chegou a acontecer: todos os PRs foram implementados pelo Claude, e o QA final também foi dele.

### Um emulador por vez

A regra veio da Fase 3 (dois agentes no mesmo `Pixel_Tablet`) e foi escrita no prompt de cada trabalhador: "NÃO use o emulador: outros agentes estão rodando em paralelo". Na prática:

- Os quatro trabalhadores validaram só com `lintDebug testDebugUnitTest assembleDebug` e `@Preview`. Os testes instrumentados do leitor foram **só compilados** até a 11ª rodada do #39. As rodadas 4 a 10 repetem "nada foi visto em aparelho, porque a fase não permite o emulador".
- O QA visual foi o único a usar os emuladores, **um PR por vez e um emulador ligado por vez** (o QA final escreve "um emulador por vez" no cabeçalho).
- Na 11ª rodada do #39, com o emulador liberado pelo Tiago, o trabalhador escreveu o primeiro teste instrumentado que falhava de verdade (5 de 5 casos) e rodou o `connectedDebugAndroidTest` no tablet (24 testes). Daí em diante, todo trabalhador do leitor usou o emulador, sempre sozinho.

## Passo 1 — Contratos (PR #35 e #36)

O coordenador abriu o [#35](https://github.com/Xtiago87/tanko-reader/pull/35) em 15/12 às 21:30, sem "Closes": 43 arquivos, +1628/−75, 12 commits.

- Interfaces de repositório, modelos de domínio, UiStates e **placeholders que compilam e não fazem nada**, com um módulo Hilt por dono. Stubs com `TODO()` foram descartados porque derrubariam o app no QA de um PR que entrasse antes do outro.
- `docs/fase-4-contratos.md` com o **mapa de donos**: cada arquivo tem um dono, e quem não é dono só usa. Arquivos sem dono (Manifest, Gradle, `MainActivity`, `TankoNavHost`...) só mudam depois de combinar na issue #16.
- Room v2 com `AutoMigration(1→2)` e a regra de versionamento: depois do merge, mudança de schema vira v3, v4..., e uma versão que já está na `main` nunca é alterada.
- A regra de progresso da série (`SeriesProgress`) entrou já aqui, testada, porque o #12 e o #14 precisavam dela ao mesmo tempo.
- **As 6 primeiras decisões de produto** foram propostas pelo coordenador e confirmadas pelo Tiago em 16/12 (ver [decisoes.md](decisoes.md), D-033).

Revisor (Claude), 2 rodadas: aprovado com 4 pontos de contrato e documentação (16/12, 09:07), todos corrigidos, e aprovado de novo às 10:12. Merge em `f7ac4fb` às 10:13.

O [#36](https://github.com/Xtiago87/tanko-reader/pull/36), só de documentação, registrou as decisões 7, 8 e 9, tomadas pelo Tiago durante o passo 2. Como os worktrees partiam de `f7ac4fb` e não viam o doc, a decisão 7 também foi por mensagem do Orca ao #12 e ao #13. Merge em `4a2906e` (16/12, 14:06).

## Passo 2 — Os quatro trabalhadores

### #12 Scanner e biblioteca ([PR #38](https://github.com/Xtiago87/tanko-reader/pull/38))

28 arquivos, +2138/−57, 4 commits. Varredura SAF com `DocumentsContract` (5 colunas, uma consulta por pasta, sem `DocumentFile`), classificação agrupador/série/arquivo, ordenação natural, índice no Room, rescan incremental em background, capas em JPEG em disco com LRU de 24 MB e gerenciar pastas. 47 testes novos.

No meio da tarefa o agente parou para perguntar o que fazer com PDFs soltos ao lado de subpastas. O Tiago decidiu a série **"Avulsos"**, sempre por último (decisão 7). O agente marcou essas séries com o fragmento `#avulsos` na URI em vez de criar uma coluna (e uma v3).

Revisor (Claude), 2 rodadas. A 1ª (13:56) achou um bug real: uma pasta adicionada durante um scan completo era descartada da fila e ficava vazia até o próximo rescan. A correção extraiu a fila para `ScanQueue`, uma classe pura, com 4 testes do cenário. A 2ª (14:04) aprovou. O Revisor também avisou do `ApplicationScope` declarado duas vezes (#38 e #39), que o Git não acusaria como conflito e quebraria a compilação depois dos dois merges. O #39 apagou o seu no rebase. Merge em `c4e9189` (14:05).

### #13 Telas da biblioteca ([PR #40](https://github.com/Xtiago87/tanko-reader/pull/40))

137 arquivos, +5784/−208, 26 commits: biblioteca com seções, "Continuar lendo", grade, agrupador, série, estados vazio/sem acesso/não encontrado, Pastas da biblioteca com reordenar por arraste, onboarding e layout adaptativo. 24 testes novos e **30 prints dos `@Preview`** em [`artefatos/fase-4/13-*.png`](artefatos/fase-4/), gerados com Roborazzi + Robolectric **só localmente**: o `build.gradle.kts` foi revertido antes de cada commit, para não entrar dependência nova.

Revisor (Claude), 3 rodadas, todas aprovadas. QA visual (Claude), 2 rodadas: a 1ª (15:19) aprovou com ressalvas e apontou 4 detalhes de design (espaço entre "SÉRIES" e a grade, 3ª coluna 2 px abaixo, "Avulsos" contado como arco no agrupador, onboarding cortado em celular baixo). Também achou o bug "Cap 10.5 antes de Cap 10", que era do #12 e virou a issue #41. O reteste (16:00) aprovou. Merge em `be7b1e2` (16:03).

A contagem do agrupador foi corrigida no `LibraryIndex`, que é código do #12, para o card da grade e a tela do agrupador mostrarem o mesmo número. A mudança foi registrada na #16, como pede o mapa de donos.

### #41 Ordem natural ([PR #42](https://github.com/Xtiago87/tanko-reader/pull/42))

O mesmo trabalhador do #12, no mesmo worktree. A chave de ordenação incluía o `.pdf`, e o `0` de `.5` vinha antes do `p` de `.pdf`. Agora a chave sai sem a extensão. Teste primeiro (3 falhas), correção, 2 rodadas do Revisor (Claude), merge em `91351aa` (16:17). Da issue ao merge: 13 minutos.

### #15 Configurações ([PR #37](https://github.com/Xtiago87/tanko-reader/pull/37))

62 arquivos, +1586/−130, 14 commits: direção por seção e por série, folha "Leitura" (mockup 07), tema, cor do sistema no destaque, "Procurar arquivos novos", "Sobre" e Configurações no tablet deitado como o 13b. Foi o primeiro PR aberto (10:25) e o último dos quatro a entrar (18/12, 10:58), porque dependia de todos os outros.

Revisão só do Codex: aprovado (18/12, 09:49), com uma ressalva no Registro. QA visual (Claude, 10:21): o #15 passou no visual e o QA achou **3 bugs do leitor** e 2 divergências do #15. As divergências foram corrigidas na hora, e os bugs viraram a issue #43. Depois vieram a 2ª revisão do Codex (10:37) e o reteste do QA pelo Codex (10:42). Merge em `36f99ff`.

### #14 Leitor ([PR #39](https://github.com/Xtiago87/tanko-reader/pull/39))

O maior PR do projeto até aqui: 151 arquivos, +6059/−141, **58 commits e 15 rodadas** do trabalhador, de 16/12 10:16 a 18/12 09:18. Tem leitor imersivo, bordas e swipe, 3 encaixes com os gestos da §5, pinch e double-tap, modo vertical, trava de orientação, progresso barato, próximo capítulo automático, pré-carga 2+1, erro amigável e os 4 itens herdados do PR #32 (documento que não fecha, erros e OOM tratados, zoom relativo à página que sobrevive à rotação, debug fora do APK de release, conferido com `aapt2` e `dexdump`). Saiu com 94 testes unitários novos (203 na suíte) e 39 instrumentados.

As 15 rodadas:

| # | Quando | Origem do pedido | O que mudou |
| --- | --- | --- | --- |
| 1 | 16/12, 10:16–10:36 | prompt do coordenador | leitor completo e os 4 itens herdados, sem emulador |
| 2 | 16/12, 16:18–16:24 | rebase depois de #38, #40 e #42 | `ApplicationScope` único, leitor ligado ao scanner real |
| 3 | 16/12, 16:25–16:27 | decisões do Tiago | "Largura" só rola na vertical; capítulo concluído reabre na pág. 1 e continua lido (AGENTS.md §5) |
| 4 | 16/12, horário não registrado | Revisor (Claude): mudanças pedidas, 5 itens | cartão "Próximo" cancela ao voltar; trava sempre em retrato e em toda a tela do leitor (AGENTS.md §5) |
| 5 | 17/12, 19:27–19:38 | Codex: mudanças pedidas, 7 itens | cancelar a espera com qualquer movimento, PDF de uma página, toques com zoom, nitidez no vertical, barras do sistema na troca de capítulo |
| 6 | 17/12, 20:07–20:13 | Codex: 4 itens | progresso ao fechar durante a gravação, páginas baixas, topo e rodapé com zoom |
| 7 | 17/12, 20:18–20:21 | Codex: 2 bloqueantes | página visível sem imagem; capítulo concluído antes da última página aparecer com zoom |
| 8 | 17/12, 20:58–21:05 | QA visual, 1ª rodada | trava escondida em telas ≥ 600 dp; toques rápidos acumulam; double-tap só no centro |
| 9 | 17/12, 21:09–21:12 | Codex: 2 bloqueantes | uma camada única de toques, fixa em relação à tela |
| 10 | 17/12, 21:17–21:19 | Codex: aprovado com ajuste | só o posicionamento de um teste instrumentado |
| 11 | 17/12, 21:40–21:52 | QA visual (reteste) | toques perdidos durante a animação; **primeiro teste instrumentado rodado no emulador** |
| 12 | 17/12, 21:56–22:01 | Codex: 1 bloqueante | em "Altura", um arraste que já moveu a imagem não vira a página |
| 13 | 17/12, 22:14–22:32 | QA do próprio Tiago no emulador | páginas pretas em 10 toques rápidos: pré-carga segue o destino, cancela as puladas, placeholder |
| — | 18/12, 07:52–08:00 | Codex (PR aprovado) | 2 prints com páginas reais do "Volume 01" refeitos com PDF sintético |
| 14 | 18/12, 08:16–08:30 | QA visual, 3ª rodada | o slider na última página disparava o gesto de voltar |
| 15 | 18/12, 08:46–09:18 | QA visual, 4ª rodada | o gesto de voltar pela borda também virava a página |

Aprovado pela 5ª rodada do QA (09:31) e mergeado em `74d4ae8` (09:34).

Duas coisas marcaram o ciclo:

- **Testes de página isolada deixavam os bugs passarem.** Os gestos funcionavam no `ReaderPage` testado sozinho e falhavam no pager de verdade, durante a animação. A virada veio na 11ª rodada, quando o prompt exigiu um teste com o `ReaderReadyContent` inteiro e o pager animando, que **falhasse primeiro**. Ele falhou em 5 de 5 casos. O agente leu o código do Compose Foundation e achou a causa: um scrollable em movimento consome o `down` para parar o movimento. Daí em diante, todo pedido de gesto seguiu "teste que reproduz o caso real, confirmar que falha, depois corrigir", e a regra entrou no documento de passagem.
- **Os gestos do sistema.** As duas últimas rodadas não eram bugs de lógica do leitor, e sim conflitos com o Android: a faixa do gesto de voltar sobre o slider e, no modo imersivo, o primeiro swipe da borda, que só mostra as barras do sistema e chegava ao app como um arraste comum.

## A trava de orientação no tablet

O mockup 07 diz "Travar orientação — Mantém em pé enquanto lê", e o AGENTS.md §5 faz dela uma preferência global. A 1ª versão usava `SCREEN_ORIENTATION_LOCKED`, que trava na orientação atual. O Revisor apontou a divergência, e o Tiago decidiu: sempre em retrato (`SCREEN_ORIENTATION_USER_PORTRAIT`), em toda a tela do leitor, inclusive na troca de capítulo, no carregamento e no erro (4ª rodada).

No QA visual (17/12, 20:56) apareceu o problema: **no tablet a trava não fazia efeito.** O leitor pedia retrato, o `dumpsys` confirmava o pedido, e o tablet girava mesmo assim. O display tem `ignoreOrientationRequest=true`. No Android 16+, em telas com menor largura ≥ 600 dp e apps com targetSdk ≥ 36 (o nosso é 37), o sistema ignora pedidos de orientação. Isso atingia justamente o uso principal: tablet em pé.

O QA levantou três caminhos e pediu decisão de produto (AGENTS.md §8):

1. usar o opt-out `PROPERTY_COMPAT_ALLOW_RESTRICTED_RESIZABILITY` enquanto ele existir;
2. esconder a opção em telas grandes;
3. manter e documentar.

O Tiago escolheu esconder (D-039). O opt-out foi descartado porque não vale com targetSdk 37. Na 8ª rodada:

- `OrientationLockSupport` decide pela menor largura da **tela** (`maximumWindowMetrics`), não da janela, para um tablet em split-screen continuar sendo tablet;
- em telas grandes o leitor não pede trava nenhuma, e a barra mostra 3 ações em vez de 4;
- o AGENTS.md §5 ganhou a regra, num commit separado.

A folha "Leitura" (do #15) usa o mesmo limite, combinado pela seção de Pendências do #39. O QA do #37 confirmou: no tablet a opção não aparece na folha nem na barra, e o leitor gira livre. No celular, a trava segura o leitor em pé.

## O zoom do modo vertical: do caso de canto à regra de limite

O fim do capítulo com zoom no modo vertical foi o ponto mais caro da fase. Passou por 7 rodadas, em dois PRs.

**No #39** (rodadas 5 a 7), o Codex foi achando casos: topo e rodapé fora de alcance com zoom, página visível sem imagem, capítulo marcado como lido com a última página fora da tela. Cada correção acrescentava estado: `panY`, `shownRows`, `PageWindow`.

**No QA do #37** apareceu o bug que abriu a #43: com zoom de 2,5×, o fim do capítulo ficava preto por ~4 s e o cartão "Próximo" não aparecia.

**No #44** (issue #43), a mesma história, mais rápida:

| Rodada | Quem pediu | Correção | O que sobrou |
| --- | --- | --- | --- |
| 1 | QA do #37 | voltar a 1× no fim da lista | o QA do #44 (15:20) viu 13–16 s de preto com o dedo parado |
| 3 | QA do #44 | se o cartão ocupa ≥ 50% da tela, vai para ele; se não, recua para o fim da última página | Codex (16:26): em capítulo curto a lista não recua o suficiente e sobra faixa preta |
| 4 | Codex | compensar o recuo na camada de zoom; ir para o cartão só se foi o usuário que moveu (`userMoved`) | Codex (16:44): uma rolagem antiga a 1× ainda transforma o duplo toque em avanço de capítulo |
| 5 | **Tiago** | **simplificar** | — |

Na 5ª rodada, com a correção do `userMoved` pela metade, o Tiago interrompeu e trocou o problema por uma regra:

> Com zoom (> 1×), a área visível fica limitada ao conteúdo das páginas: nunca mostra além do fim da última página. O cartão "Próximo" só aparece e só avança a 1×. Para seguir ao próximo capítulo, o usuário tira o zoom e rola.

A implementação **tirou código**:

- com zoom, o item do cartão sai da `LazyColumn`;
- `StripZoom.offsetRange` limita o deslocamento da camada ao fim do conteúdo;
- saíram `cardShare`, `scrollBackOffCard`, o ajuste ao soltar, `userMoved` e as constantes de 50%.

O limite que sobra ficou escrito no AGENTS.md §5 (commit `7f1e08e`): uma página mais baixa que a área ampliada (menos de 40% da tela a 2,5×) ainda pode mostrar parte preta, porque não cobre a tela. A meia-correção foi descartada sem commit. O teste da rolagem prévia, que já estava em `ef09cf3`, ficou.

O Codex aprovou (17:44), o QA aprovou nos dois aparelhos (18:52) e o merge entrou em `24fc7d1` (19:12). O QA final confirmou o comportamento nos dois aparelhos.

O mesmo PR resolveu os outros dois bugs da #43: o swipe vertical que abria os controles e a **decisão 10**. Escolhida pelo Tiago entre três opções, ela diz que "N de N lidos" conta o capítulo em leitura, mas a barra e a % só chegam a 100% com tudo concluído. O Codex completou a regra: arredondar para baixo, no máximo 99% (99,6% aparecia como 100%).

## O Codex revisando o Claude

Nas Fases 0 a 3, o Revisor era o mesmo modelo de quem implementava. Na Fase 4, a partir da 2ª revisão do #39 (16/12, 17:15), o Revisor passou a ser o **Codex CLI / GPT-6**, num chat separado. O Claude seguiu implementando e fazendo o QA. O motivo, segundo o Tiago, foi **poupar o limite do Claude**: ele ficou com o trabalho e o QA, que são as partes mais caras, e o Codex ficou com a revisão. No documento de passagem, o papel aparece fixo: "Revisor: Codex (GPT-6), chat separado de quem implementou".

**O Codex achou bem mais.** No #39, a mesma base de código passou pelos dois:

- o Revisor Claude pediu 5 itens: 2 bugs, 2 de registro e escopo e 1 nit;
- o Codex, na rodada seguinte e já com os 5 corrigidos, pediu mais 7;
- nas revisões seguintes ele ainda pediu 4, 2, 2 e 1, sempre com arquivo:linha e um cenário concreto de falha (ex.: "toque na borda de voltar aos 800 ms").

Foram 10 revisões só no #39, 5 delas com mudanças pedidas, e outras 5 no #44. Cada uma foi **restrita ao diff desde o último commit revisado**, o que deixou as rodadas curtas.

O formato também mudou no caminho. No começo, o Codex escrevia em parágrafos. Do #44 em diante, seguiu o formato do documento de passagem: identificação, tabela dos itens anteriores com evidência, tabela do diff com risco de regressão, testes rodados, bloqueantes numerados, "Para o QA visual" e veredito. A regra de corte: bloqueia só bug real ou desvio do AGENTS.md ou do design, e o que só se confirma no aparelho vai para o QA.

Outra contribuição: no #39, o Codex abriu os 55 prints do PR e achou **2 com páginas reais** do "Volume 01" num repositório público. Os dois foram refeitos com PDF sintético antes do merge.

Um descompasso: no #49, o ajuste do TalkBack pedido pelo Codex (`fba79f9`) entrou depois da revisão e não teve nova rodada do Revisor. Só o QA conferiu.

### QA do Codex × QA do Claude

O Codex fez um QA visual uma vez, no reteste do #37 (18/12, 10:42), e dá para comparar com o QA do Claude no mesmo PR, 21 minutos antes.

| | QA do Claude (#37, 10:21) | QA do Codex (#37, 10:42) |
| --- | --- | --- |
| Escopo | o PR inteiro: Configurações, direção, folha "Leitura", encaixes, pendências do leitor | só os 2 itens corrigidos |
| Aparelhos | celular e tablet, em pé e deitado | tablet |
| Prints | 36 | 3 |
| Formato | 4 seções com tabelas, cada linha com print, mais bugs, divergências e observações | 2 itens numerados, 1 parágrafo cada |
| Achados | 3 bugs do leitor, 2 divergências de design, 1 limite do TalkBack pelo `adb` | nenhum |
| Veredito | 1 parágrafo | "aprovado nos dois itens reavaliados" |

O QA do Codex é **enxuto**: confirma o que foi pedido e para. O do Claude é **detalhado**: testa o entorno e explica como mediu (gravação de tela, brilho quadro a quadro, `uiautomator dump`, número de tentativas). Foi esse hábito que achou os 3 bugs da #43 num PR que não era do leitor. Por isso, segundo o Tiago, **o QA voltou para o Claude** depois dessa rodada: a saída do Codex era enxuta demais. O documento de passagem registra a escolha: "QA visual: Claude (relatório detalhado) → Codex com formato detalhado se o Claude acabar".

## Dados de teste e assinaturas

### Fixtures gerados uma vez

Até o QA final, cada agente montava a sua pasta de PDFs sintéticos: "QA Manga" e "QA HQ" no #37, "Tira" e "Curta" no #44, "Sintetico" e "Longo" no #39. Isso custava tempo e se perdia sempre que o app era desinstalado. O QA final (#47) foi ao `~/tanko-fixtures`, não achou nada e **gerou uma vez** 7 PDFs sintéticos com um script Python sem dependências:

- `Mangá/Kaiju/Cap 01–03`: 6 páginas altas, seção direita → esquerda;
- `HQ/Demolidor/Arco X/Vol 1–3`: 6 páginas 2:3;
- `HQ/Demolidor/Especial.pdf`: avulso.

Eles foram enviados uma vez para `/sdcard/Documents/tanko-fixtures` em cada emulador. No #49, o trabalhador e o QA **reutilizaram** os mesmos arquivos ("Não gerei fixtures"). A estrutura repete a da §4 do AGENTS.md, e as páginas têm número grande, então servem para prints sem risco de direitos autorais.

### APK do CI × APK local

Cada execução do CI assina o APK de debug com uma chave de debug própria. Por isso, instalar o APK de um PR por cima do de outro falha com `INSTALL_FAILED_UPDATE_INCOMPATIBLE`. Esse atrito, que já existia nas Fases 2 e 3, apareceu em quase todo QA desta fase. A saída padrão era desinstalar, e com isso iam embora as pastas adicionadas pelo seletor do sistema e o progresso. O QA então readicionava tudo à mão.

Cada agente contornou de um jeito:

- **#46 (implementação):** para não apagar os dados do QA, instalou um build local com `applicationIdSuffix ".qa45"` lado a lado e removeu esse pacote no fim.
- **#46 (QA):** para testar a atualização main → PR, que é o caso real de quem atualiza o app, compilou localmente as duas versões **com a mesma chave**.
- **#49 (QA):** compilou o PR localmente e instalou por cima (`adb install -r`), mantendo biblioteca e progresso. Para comparar com a `main`, compilou `origin/main` numa worktree temporária e instalou por cima, nos mesmos dados.
- **`connectedDebugAndroidTest`:** desinstala o app no fim, e o QA seguinte tinha de reinstalar (#39, rodadas 12 e 13; #49). Se a instalação falha, ele diz "BUILD SUCCESSFUL" sem rodar nada. Daí a regra de conferir o XML dos resultados, que todos os trabalhadores do leitor seguiram.

## Ícone e splash (PR #46)

A issue #45 pediu 3 variações do ícone adaptativo a partir do logo "T." do rail (o "T" em Inter Tight 800 com o ponto na cor de destaque):

- **A:** fiel ao rail, "T" claro e ponto brasa sobre preto;
- **B:** invertida;
- **C:** o ponto como pé do "T".

Cada uma vinha com versão monocromática e prévia da splash, numa página `docs/design/identidade/index.html` com seletor de fundo. **O Tiago escolheu a A.** B e C foram removidas antes do PR. Horário da escolha: não registrado.

O [#46](https://github.com/Xtiago87/tanko-reader/pull/46) implementou:

- ícone adaptativo com frente, fundo e monocromático, com os contornos extraídos da própria fonte;
- splash com `androidx.core:core-splashscreen` 1.2.0, a única dependência nova da fase, justificada no PR;
- o que já evitava o flash de tema claro desde a Fase 2, agora com o `setKeepOnScreenCondition` da biblioteca no lugar do `OnPreDrawListener` próprio.

Prints em [`artefatos/identidade/`](artefatos/identidade/).

Revisão do Codex: aprovado para QA. QA visual (Claude), com **12 aberturas a frio**: temas Escuro, Claro e Sistema × aparelho em modo escuro e claro, 6 casos em cada aparelho. Cada abertura foi gravada com `screenrecord`, e os quadros foram extraídos com `ffmpeg` e conferidos um a um (cor do fundo, cor do ponto, cabeçalho do app).

- **Nenhum quadro com o tema errado em 12 de 12.**
- Da splash ao app: 850–960 ms no celular e 900–1250 ms no tablet, contra 950 e 1110 ms na `main`. Sem atraso artificial.
- No ícone, as cores e a posição do ponto foram medidas na tela, a até 0,6 dp do SVG.
- Ressalva não bloqueante: no Android 17, aberto até ~3 s depois de instalar, a splash provisória sai preta. Já acontecia na `main`.

Merge em `1c0e96f` (18/12, 20:51).

## QA final do MVP (#16 → PR #47 → #48 → PR #49)

Em 18/12, às 21:34, o QA final (Claude) testou o APK local da `main` (`1c0e96f`) no celular API 37 e no tablet API 36, em pé e deitado, **um emulador por vez**. O resultado está num [comentário na #16](https://github.com/Xtiago87/tanko-reader/issues/16#issuecomment-7857479820), com tabela por item, e os 16 prints em [`artefatos/qa/mvp/`](artefatos/qa/mvp/) (PR [#47](https://github.com/Xtiago87/tanko-reader/pull/47), só de prints).

O que passou:

- Largura, Altura e modo vertical com zoom limitado;
- split-screen e rotação mantendo a página;
- biblioteca adaptando à janela;
- o fluxo completo (adicionar pasta, ler, fim do capítulo, próximo, remover e readicionar com o progresso de volta).

**Veredito: MVP aprovado para uso, sem bloqueantes.** A issue ficou aberta por 6 itens não bloqueantes:

1. **RTL pelo idioma.** Com o app em árabe (`cmd locale set-app-locales … ar`, porque o pseudo `ar-XB` não está habilitado nessas imagens), swipe, slider e seta "Próximo" ficavam invertidos. Era inversão dupla: o Compose já espelha em layout RTL, e o código invertia de novo pela direção de leitura. O toque nas bordas estava certo, e em pt-BR tudo funcionava.
2. Rótulos cortados com fonte 1,3 e 2,0.
3. Slider com alvo de 28 dp.
4. Capa do "Continuar lendo" sem rótulo para o TalkBack.
5. Alça da folha "Leitura" sem rótulo.
6. Abas de seção com 44 dp.

Os itens 3 a 6 saíram de `uiautomator dump` em 9 telas do celular e 8 do tablet, com checagem automática de rótulo e de alvo ≥ 48 dp.

O [#49](https://github.com/Xtiago87/tanko-reader/pull/49) (issue #48) corrigiu os 6 na `fix/rtl-a11y`:

- a direção de leitura passou a vir só da configuração de leitura (`ReadingSides`, com `xor` no `reverseLayout`), com testes unitários para as 4 combinações de layout × leitura e 7 instrumentados;
- reticências nos rótulos da barra e do rail, e quebra de linha no chip de direção;
- linha de toque de 48 dp no slider;
- rótulos para a capa e a alça;
- abas com 4 dp a mais.

Revisão do Codex: sem bloqueantes. Ele apontou que a capa anunciava "Continuar lendo" mas abria a série, e o ajuste virou "Abrir série <série>". QA visual (Claude, 19/12, 09:31): as 4 combinações de idioma × direção passaram, com a página lida pelo `uiautomator dump` depois de cada gesto. Aprovado.

**O TalkBack foi conferido à mão no tablet real.** Pelo `adb`, os toques passam direto pelo TalkBack, e os QAs só conseguiam conferir a árvore de acessibilidade. O QA do #37 já tinha avisado disso, e o QA final deixou um checklist de 10 itens para o aparelho. O Tiago fez a conferência e fechou a #16 com "TalkBack conferido à mão no tablet real. QA final aprovado após o #49" (19/12, 09:46). Merge do #49 em `1dd9e0f` no mesmo minuto.

## Linha do tempo

| Quando (-03) | Quem | O que aconteceu |
| --- | --- | --- |
| 15/12, 21:30 | Coordenador | PR #35 (contratos) aberto |
| 16/12, 09:07–10:12 | Revisor (Claude) | #35: aprovado com 4 pontos → aprovado |
| 16/12, 10:13 | Mantenedor | Merge do #35 (`f7ac4fb`) |
| 16/12, 10:16 | 4 trabalhadores | Começam em paralelo, sem emulador |
| 16/12, 10:25–10:53 | Trabalhadores | PRs #37, #38, #39 e #40 abertos |
| 16/12, 13:56–14:05 | Revisor (Claude) / mantenedor | #38: mudanças pedidas (bug da fila) → aprovado → merge (`c4e9189`) |
| 16/12, 14:06 | Mantenedor | Merge do #36 (decisões 7 a 9) |
| 16/12, 14:15–16:03 | Revisor, QA, mantenedor | #40: 3 revisões, 2 QAs, merge (`be7b1e2`) |
| 16/12, 16:04–16:17 | Trabalhador #12 | Issue #41, PR #42, 2 revisões, merge (`91351aa`) |
| 16/12, 16:32 | Revisor (Claude) | #39: mudanças pedidas, 5 itens |
| 16/12, 17:15 | Codex | 1ª revisão do Codex no projeto: #39, 7 itens |
| 17/12, 19:27–22:32 | Trabalhador #14, Codex, QA, Tiago | Rodadas 5 a 13 do #39 |
| 17/12, 20:56 | QA visual | Trava de orientação sem efeito no tablet (Android 16+) |
| 18/12, 07:52–09:18 | Trabalhador #14 | Prints refeitos com PDF sintético, rodadas 14 e 15 |
| 18/12, 09:34 | Mantenedor | Merge do #39 (`74d4ae8`) |
| 18/12, 09:49–10:58 | Codex, QA Claude, QA Codex | #37: revisão, QA (3 bugs do leitor), 2ª revisão, QA do Codex, merge (`36f99ff`) |
| 18/12, 13:31 | Trabalhador #43 | Issue #43 aberta |
| 18/12, 14:20–19:12 | Trabalhador #43, Codex, QA | #44: 5 rodadas, regra do limite do zoom, merge (`24fc7d1`) |
| 18/12, 19:21–20:51 | Agente de design, Codex, QA | #46: ícone e splash (variação A), 12 aberturas a frio, merge (`1c0e96f`) |
| 18/12, 21:34–21:40 | QA final | Comentário na #16 com 6 itens; PR #47 com os prints, merge (`f82708e`) |
| 18/12, 21:43–22:07 | Trabalhador #48, Codex | Issue #48, PR #49, revisão do Codex |
| 19/12, 09:31 | QA visual | #49 aprovado |
| 19/12, 09:46–09:47 | Mantenedor | TalkBack à mão no tablet real, merge do #49 (`1dd9e0f`), #16 fechada |

Horários convertidos do GitHub (UTC) para -03 e cruzados com os Registros. CI: 71 execuções desde o diário da Fase 3, 69 verdes e 2 canceladas.

## Problemas e como foram resolvidos

Dos Registros, além dos já contados acima:

- **Ícones com o mesmo nome em três worktrees** (#13, #14, #15): o trabalhador do #14 copiou os do #13 byte a byte e avisou nas issues, para o merge não dar conflito `add/add`.
- **Cache da KSP** ("Number of loaded files in snapshots differs") depois de rebase ou de mudar o classpath de teste (#39, #40): resolvido com `./gradlew clean` ou apagando `app/build/kspCaches`.
- **`| tail` escondendo o código de saída do Gradle** (#35, #46): um commit do #46 entrou antes de o agente ver que o build tinha falhado. Daí o `pipefail` nas verificações.
- **`advanceUntilIdle`** não roda o `backgroundScope` nem espera DataStore em IO real (#37, #39): trocado por `runCurrent` ou `first { … }`.
- **Testes que passavam sem a correção**: no #44, o `boundsInRoot` de um texto fora da tela dava um retângulo vazio em (0,0) e passava no `contains`. No #44 e no #39, os testes passaram a ser rodados contra o código antigo antes da correção.
- **Efeito elástico do sistema** travando testes que arrastavam além do fim da lista (#44): os testes passaram a fazer um único arraste final.
- **Pinça e duplo toque pelo `adb`**: `adb input` não faz multitoque e dois `input tap` são lentos demais para um duplo toque. A pinça ficou com os testes instrumentados, e o duplo toque passou a usar `adb emu event send`, com as coordenadas giradas no tablet em pé.
- **Emulador voltando de snapshot antigo** (#44): perdeu a pasta "Curta", que foi enviada de novo.
- **Mudanças em código de outro dono** (#40 no `LibraryIndex`, #37 no `TankoNavHost`): feitas em commit separado e registradas na #16 antes do merge, como manda o mapa de donos.

## Resultado

A `main` (`1dd9e0f`) tem o MVP do AGENTS.md §2:

- biblioteca a partir das pastas, com seções, agrupadores, "Avulsos", ordenação natural, capas e rescan incremental;
- leitor de uma página por tela com RTL e LTR, 3 encaixes, zoom, modo vertical, trava de orientação (só no celular), progresso e próximo capítulo;
- Configurações com pastas, tema, cor do sistema e "Sobre";
- ícone e splash próprios;
- RTL pelo idioma e acessibilidade conferidos, inclusive com TalkBack no tablet real.

Suíte final: 238 testes unitários (contagem do Codex no #49). Instrumentados: 39 no tablet no fim do #39, 51 no fim do #44 e 35 relatados no #49 (o #49 não rodou a suíte instrumentada inteira). Lint sem erro.

As issues #12, #13, #14, #15, #16, #41, #43, #45 e #48 foram fechadas. Ficaram abertas a #21 (este diário) e a #22 (release v0.1.0).

## Follow-ups pós-MVP

Não bloqueiam o MVP. Lista do documento de passagem e dos últimos QAs:

- Release v0.1.0 (issue #22): keystore, secrets do GitHub e tag.
- Rail marcado pelo nome da seção (duas raízes com o mesmo nome).
- "Avulsos" reconhecido pelo nome na tela.
- Recomposições extras na biblioteca.
- Progresso conta "Avulsos", mas o total de volumes não.
- `try/catch` se o banco falhar ao listar as pastas no scan.
- Rescan ao voltar do segundo plano.
- Capas de séries removidas ficam no cache.
- Flash preto no tema claro no Android 8–11.
- Ordenação de "Cap 10_extra" e "Cap 10a".
- Gesto extremamente rápido na faixa do sistema (dica do Revisor).
- Splash provisória preta (e sem a marca) logo depois de instalar, no Android 17.
- Descendente do "g" de "Mangá" cortada nas abas com fonte 2,0.
- Frase do PR #49 sobre a fonte 1,0, que só vale para títulos curtos.

## Decisões da fase

Ver [decisoes.md](decisoes.md), entradas D-033 a D-045.
