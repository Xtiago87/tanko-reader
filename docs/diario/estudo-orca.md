# Estudo do Orca

O que funcionou, os atritos, dicas e números sobre o uso do Orca no TankoReader. Uma seção por fase.

---

## Fase 0 — Base do repositório

### Números

| Métrica | Valor |
| --- | --- |
| Agentes que rodaram | 2: implementador (Claude Code / Opus 5.5) e Revisor (CLI/modelo não registrado) |
| Prompts para o implementador | 3 (1 original + 2 de ajuste) |
| PRs abertos na fase | 1 (#23) |
| PRs mergeados | 1 (#23, por squash) |
| PRs descartados (fechados sem merge) | 0 |
| Rodadas de revisão por PR | #23: 1 (aprovado, sem mudanças pedidas) |
| Commits no PR depois da revisão | 1 (`02175ca`, sem nova revisão) |
| Comentários do QA | 0 (não se aplica) |
| Comentários humanos no PR | 0 |
| Tempo entre abrir o PR e o merge | cerca de 11 min (18:56 → 19:07) |
| CI | 2 de 2 jobs verdes (Registro: 2s; build/lint: 6s, ainda sem Gradle) |
| Issues fechadas | 1 (#3) |

Fora da fase: os PRs #1 e #2 do Dependabot continuam abertos.

### O que funcionou

- **O AGENTS.md como fonte da verdade.** O agente seguiu o escopo à risca e não criou o projeto Android. O Revisor conferiu o PR contra as seções do AGENTS.md, uma a uma.
- **O Registro obrigatório no CI.** O Registro do PR #23 serviu de matéria-prima para este diário. Ele traz os commits, as alternativas descartadas e os problemas, e o Revisor confirmou que batia com o diff.
- **O agente avisou em vez de seguir o prompt às cegas.** Com o número de issue errado, ele usou a issue certa (#3) e apontou a divergência no PR. No terceiro prompt, que repetia o texto do segundo, ele registrou a mudança que estava de fato no worktree.

### Atritos

- **O Dependabot ocupou a numeração.** Ele abriu os PRs #1 e #2 antes de o script criar as issues, e todos os números dos prompts ficaram deslocados. Foi preciso corrigir o `PROMPTS-ORCA.md` com o PR já aberto.
- **Links quebrados ao colar os prompts.** A primeira versão do `PROMPTS-ORCA.md` veio com links autogerados como `[AGENTS.md](http://AGENTS.md)`.
- **O GitHub não deixa aprovar o próprio PR.** Agentes e humano usam a mesma conta, então o Revisor não consegue aprovar nem pedir mudanças. A saída foi publicar a revisão como comentário (D-002).
- **Mudanças do mantenedor misturadas com as do agente.** O primeiro commit juntou as duas coisas, o que dificulta saber quem fez o quê. O squash no merge apaga essa separação de qualquer forma.
- **Commit depois da revisão.** O `02175ca` entrou depois da revisão e foi mergeado sem uma nova rodada. Era uma mudança pequena de documentação, mas o fluxo "todo PR passa pelo Revisor" não cobriu esse último commit.

### Dicas

- Crie as issues **antes** de ativar o Dependabot, ou desative o Dependabot até o script rodar, para manter a numeração previsível.
- Quando o mantenedor alterar arquivos no worktree do agente, peça um commit separado para essa mudança.
- Se entrar commit depois da revisão, rode o Revisor de novo, ou registre no PR por que não foi preciso.
- Peça que o Revisor diga a CLI e o modelo na própria revisão. Hoje essa informação não fica registrada em lugar nenhum.

---

## Fase 1 — Design

### Números

| Métrica | Valor |
| --- | --- |
| Agentes que rodaram | 5: três designers em paralelo, o consolidador e o Revisor. Todos com Claude Code / Opus 5.5 |
| PRs abertos na fase | 4 (#25, #26, #27, #28) |
| PRs mergeados | 2 (#25, direção A; #28, consolidação) |
| PRs descartados (fechados sem merge) | 2 (#26, direção C; #27, direção B) |
| Rodadas de revisão por PR | #25: 0 · #26: 0 · #27: 0 · #28: 2 (mudanças pedidas → aprovado) |
| Itens apontados pelo Revisor | 6 na 1ª rodada (5 problemas + 1 nit), todos resolvidos; 2 detalhes não bloqueantes na 2ª, que ficaram em aberto |
| Rodadas de commits do consolidador | 5 (9 commits) |
| Commits depois da última revisão | 0 |
| Comentários humanos | 2 (motivo do fechamento do #26 e do #27) |
| Comentários do QA | 0 (não se aplica) |
| Tamanho das propostas | A: +1498 / 28 arquivos · B: +1808 / 36 · C: +1545 / 37 |
| Prints | A: 12 PNG (~2,1 MB) · B: 20 JPEG (5,5 MB) · C: 22 PNG (~3,8 MB) · consolidado: 19 PNG |
| Abertura dos 3 PRs do duelo | 19:30 → 19:33 de 13/12 (3 min de diferença) |
| Do último PR do duelo à escolha | cerca de 14h35 (o humano escolheu na manhã seguinte) |
| PR #28: da abertura ao merge | 20 min (10:22 → 10:42) |
| CI | 8 de 8 jobs verdes nos 4 PRs |
| Issues fechadas | 2 (#4 e #7). #5 e #6 seguem abertas |

Fora da fase: os PRs #1 e #2 do Dependabot, que o diário da Fase 0 dava como abertos, foram mergeados em 13/12 às 19:12 e 19:13, logo depois do merge do diário da Fase 0.

### O que funcionou

- **O duelo em worktrees paralelos.** O mesmo prompt foi usado nos 3 worktrees, mudando só a direção. As três propostas chegaram completas e comparáveis, cada uma com `index.html`, tokens e prints, em 3 minutos de diferença. No GitHub, a escolha foi feita em 3 min, das 10:08 às 10:11: merge do #25 e fechamento do #27 e do #26.
- **O duelo também encontrou falhas na especificação.** Os designers A e B acharam, cada um por conta própria, a ambiguidade de "Ajustar à altura" no celular. Isso virou os 3 modos de encaixe (D-008).
- **O comentário de fechamento dos perdedores.** O prompt da #7 pedia o motivo ao fechar, e os comentários do #26 e do #27 deram ao diário o "porquê" da escolha nas palavras do mantenedor.
- **A regra nova do Revisor (D-014) já valeu na mesma fase.** As duas revisões identificam CLI e modelo, e o commit `e6c59a3`, posterior à 1ª revisão, foi coberto pela 2ª. Nada chegou ao merge sem revisão no #28.
- **Revisão útil.** A 1ª rodada achou uma contradição real entre o onboarding e a regra 1b, que acabou virando uma decisão de produto (D-011). A 2ª recalculou contrastes e conferiu as dimensões dos PNGs.
- **Decisões de produto no chat do agente.** O mantenedor respondeu as perguntas em aberto direto no chat do consolidador. O agente aplicou as respostas e registrou no PR quais commits correspondem a cada decisão.

### Atritos

- **Os PRs do duelo não passaram pelo Revisor.** O #25 foi mergeado sem revisão própria e só foi revisado indiretamente no #28. O AGENTS.md §8 diz que todo PR passa pelo Revisor, e o fluxo da Fase 1 no `PROMPTS-ORCA.md` não prevê isso para o duelo.
- **Issues dos perdedores abertas.** Fechar um PR sem merge não fecha a issue do `Closes #N`. As issues #5 e #6 continuam abertas.
- **Prints dos perdedores fora da main.** As propostas B e C, com prints e HTML, existem só nas branches. Apagar as branches apaga o registro do duelo.
- **Trabalho repetido em paralelo.** Os três agentes perderam tempo com o mesmo problema, o Chrome headless no tamanho exato do celular, e chegaram a três soluções diferentes (flag, CSS fixo e script via DevTools Protocol).
- **Acentos NFD no AGENTS.md.** A substituição por texto falhou em linhas com acento decomposto, e o agente precisou editar por número de linha.
- **Detalhes não bloqueantes ficaram para depois.** O PR #28 foi mergeado 4 min depois da aprovação sem aplicar os dois detalhes: o contraste do `inverseAccent` e o tamanho do print 07b. Os números errados ficaram na `main` e na descrição do PR.
- **Decisões sem justificativa no PR.** Gestos, itens de Configurações e progresso guardado foram decididos no chat. O PR #28 registrou o que foi decidido, mas não o porquê. O motivo só entrou no diário porque o mantenedor o informou durante a revisão do PR do Cronista (#29) (D-009, D-010, D-012).
- **O modo design do Orca não foi usado.** O prompt da #7 previa esse modo, mas todos os ajustes foram pedidos por texto no chat. Ainda não há dados sobre ele para este estudo.
- **Tempo dos agentes não medido.** Não há duração por agente no duelo, só os horários de abertura dos PRs.

### Dicas

- No duelo, deixe um script comum de prints (tamanho exato e espera pelas fontes) no repositório antes de soltar os agentes, para que cada um não invente o seu.
- Ao fechar um PR perdedor, feche junto a issue dele com o mesmo comentário. Ou use `Refs #N` em vez de `Closes #N` nos PRs de duelo.
- Antes de apagar as branches perdedoras, decida se os prints delas vêm para `docs/diario/artefatos/` (é tarefa do Cronista, a pedido).
- Decida se os PRs de duelo passam pelo Revisor e escreva isso no `PROMPTS-ORCA.md`. Uma revisão leve, só de escopo e Registro, já tiraria o atrito com o AGENTS.md §8.
- Quando o Revisor aprovar com detalhes não bloqueantes, aplique os detalhes antes do merge ou abra uma issue para eles.
- Anote o início e o fim de cada agente (ou use o que o Orca mostrar) para que o estudo tenha a duração das tarefas.
- Ao decidir algo no chat do agente, diga o motivo em uma frase. O agente registra no PR e o Cronista consegue preencher o "Motivo" em `decisoes.md`.
- Normalize o AGENTS.md para NFC, para que as edições por texto dos agentes funcionem.

---

## Fase 2 — Fundação

### Números

| Métrica | Valor |
| --- | --- |
| Agentes que rodaram | 3: implementador, Revisor e QA visual. Todos com Claude Code (CLI) / Opus 5.5 |
| PRs abertos na fase | 1 (#30) |
| PRs mergeados | 1 (#30, por squash) |
| PRs descartados (fechados sem merge) | 0 |
| Rodadas de revisão por PR | #30: 4 do Revisor (mudanças pedidas → aprovado → aprovado → aprovado) e 2 do QA visual |
| Itens apontados pelo Revisor | 1ª rodada: 2 bloqueantes + 6 não bloqueantes. Depois, 1 a 3 não bloqueantes por rodada |
| Itens apontados pelo QA visual | 1ª rodada: 4 divergências + 1 nit, 0 bugs. 4 corrigidas, o nit ficou |
| Pushes do implementador | 6 (5 janelas de trabalho + a reescrita do e-mail) |
| Commits na branch | 24: 22 do implementador, 2 do QA visual |
| Commits depois da última revisão | 0 |
| Tempo do implementador | 59 min de trabalho, em 5 janelas (21 + 2 + 13 + 8 + 15 min) |
| Tempo do Revisor e do QA | não registrado (só os horários de publicação) |
| Criação do projeto no Android Studio (mantenedor) | ~4 min (11:02 → 11:06) |
| Do início do implementador ao merge | 2h19 (11:09 → 13:28) |
| Da abertura do PR ao merge | 1h59 (11:29 → 13:28) |
| Da 1ª revisão até tudo aprovado | 1h05 (11:41 → 12:46); com o QA, até 13:26 |
| CI | 8 execuções, todas verdes, de 2:47 a 4:04 min |
| Tamanho | 162 arquivos, +4328/−177 |
| Testes | 10 (4 na primeira entrega) |
| Prints | 18 do implementador (1,3 MB) e 51 arquivos do QA visual (4,5 MB) |
| Comentários humanos no PR | 0. As decisões do Tiago foram dadas no chat dos agentes e registradas no PR |
| Issues fechadas | 1 (#8). Também #5 e #6, pendentes da Fase 1 |

### O que funcionou

- **Template do Android Studio antes do agente.** O mantenedor criou o projeto no Android Studio e o agente commitou o template sem alterações antes de mexer. O histórico da branch mostra exatamente o que o agente mudou em relação ao template, e o agente não precisou adivinhar a estrutura de um projeto novo. O custo apareceu logo: o template veio com AGP 9.0.1, que não compila com o AndroidX atual, e o agente teve de ajustar o wrapper à mão (D-015, D-016).
- **Primeiro uso do QA visual.** Ele testou o APK do próprio CI no celular e no tablet, comparou com os mockups renderizados e achou o que o Revisor, lendo o diff, não achou: o tablet em pé (medium) caía no layout de celular, e o texto aprovado do mockup 11 era falso no tema claro. Também não achou nenhum bug funcional, o que dá alguma confiança na navegação. A 2ª rodada mediu o diálogo em dp no print e cobriu o tablet deitado.
- **Revisor e QA se complementam.** O Revisor pegou o que está no código e no manifest (backup, duplo toque, acento perdido no leitor, e-mail). O QA pegou o que só aparece na tela (rail, larguras, texto). E o Revisor ainda revisou o commit do QA e apontou os renders pretos dos mockups.
- **A regra de revisar de novo (D-014) segurou o fluxo.** Toda mudança depois de uma revisão ganhou uma nova rodada, até o commit que só trocava prints. Nada chegou ao merge sem revisão.
- **O agente foi além do pedido onde fazia sentido.** No backup, ele mostrou que o `allowBackup="false"` pedido pelo Revisor não bloqueia a transferência entre aparelhos no Android 12+. O Tiago decidiu ir além, e isso virou regra no AGENTS.md §7 (D-020).
- **Medições em vez de impressão.** O flash do tema claro foi medido quadro a quadro (`screenrecord` + ffmpeg, 34 quadros pretos antes do fix); o diálogo, contado em pixels; o backup, conferido com `dumpsys` e `aapt2`.
- **Registro com horário.** O prompt passou a pedir início e fim, e o implementador registrou as 5 janelas. É a primeira fase com tempo de agente medido.

### Atritos

- **O e-mail de trabalho nos commits.** O `git config user.email` local tinha o e-mail corporativo desde o kit inicial, e ninguém percebeu nas Fases 0 e 1. Quem notou foi o Revisor da Fase 2, como item não bloqueante. A correção reescreveu os commits da branch para o noreply do GitHub, com force-push. O commit inicial da `main` e as branches antigas no remoto ainda trazem o e-mail. O mantenedor decidiu não reescrever a `main`: os PRs antigos guardam os commits de qualquer forma, e só recriar o repositório resolveria (D-025).
- **A reescrita apagou hashes já citados.** A 1ª revisão cita o head `cd24c85`, que deixou de existir na branch depois do rebase. Quem lê a revisão hoje não acha o commit no PR.
- **O QA visual achou no tablet o que já estava no design.** O rail no medium estava nos mockups 02a/13a e no design-tokens §3, mas o implementador só tratou o expanded e o Revisor não pegou na leitura do código. O tablet em pé é o uso principal do mantenedor.
- **Renders pretos do QA.** O render dos mockups falhou na 1ª rodada (dois PNGs idênticos e pretos), e o QA não percebeu. O Revisor apontou e o QA refez na 2ª rodada.
- **Rotação no emulador.** O QA não conseguiu girar o tablet por `user_rotation` na 1ª rodada. O implementador descobriu que o Pixel Tablet tem orientação natural deitada (`user_rotation 1` = em pé).
- **APKs com assinaturas diferentes.** O APK do CI e o build local têm chaves diferentes. Um `adb install` falhou em silêncio e os prints saíram do build antigo; o QA também teve de desinstalar antes de instalar.
- **Item não bloqueante que nunca foi feito.** A acessibilidade do switch apareceu em 3 das 4 rodadas do Revisor e foi para a Fase 4.
- **Tempo do Revisor e do QA não medido.** Só o implementador anotou início e fim.
- **Decisões sem motivo no PR.** A trava global (D-019), o texto neutro (D-023), a troca para o template do Android Studio (D-015) e o que fazer com o e-mail na `main` (D-025) ficaram sem o "porquê" no PR #30. Como na Fase 1, o motivo só entrou no diário porque o mantenedor o informou durante a revisão do PR do Cronista (#31).

### Dicas

- Confira `git config user.email` em cada worktree antes do primeiro commit. Num repositório público, use o noreply do GitHub desde o começo. Corrigir depois exige reescrever histórico, e nem isso limpa os commits que os PRs já guardaram.
- Para criar o projeto, deixe a IDE gerar o template e o agente adaptar por cima, num commit separado. O custo é atualizar as versões do template (D-015, D-016).
- Se precisar reescrever a branch durante a revisão, peça ao Revisor que cite também o título do commit, não só o hash.
- No prompt do implementador, cite as três window size classes (compact, medium, expanded) e os mockups de tablet em pé. A regra geral da window size class no AGENTS.md não deixa claro que o medium tem layout próprio.
- No prompt do QA visual, peça para conferir se os renders de mockup não estão vazios (tamanho ou hash diferentes) antes de commitar, e ensine o `user_rotation 1` do Pixel Tablet.
- Peça ao Revisor e ao QA a mesma linha de início e fim que o implementador já registra.
- Para um não bloqueante que se repete em várias rodadas, abra uma issue em vez de levar como pendência no PR.
- Ao decidir no chat, diga o motivo em uma frase (a dica da Fase 1 continua valendo).

---

## Fase 3 — Motor de renderização

### Números

| Métrica | Valor |
| --- | --- |
| Agentes que rodaram | 3: agente do PdfRenderer, agente do PDFium e Revisor. Todos com Claude Code (CLI) / Opus 5.5 |
| PRs abertos na fase | 2 (#32, #33) |
| PRs mergeados | 1 (#32, por squash em `f499438`) |
| PRs descartados (fechados sem merge) | 1 (#33, PDFium) |
| Rodadas de revisão por PR | #32: 1 (aprovado, 6 pontos não bloqueantes) · #33: 0 |
| Itens da revisão levados para outra issue | 4 (para a #14). 2 nits não aplicados |
| Commits depois da última revisão | 0 |
| Tempo do agente PdfRenderer | 60 min em 3 janelas (27 + 6 + 27 min) |
| Tempo do agente PDFium | 64 min, com uma pausa à espera do emulador (duração não registrada) |
| Tempo do Revisor | não registrado |
| Teste no tablet real (mantenedor) | ~8 min (14/12, ~17:40–17:48), Galaxy Tab S10 FE, subjetivo, sem números medidos no aparelho |
| Da abertura do último PR do duelo à decisão | ~3h (14:49 → ~17:48 de 14/12); a decisão chegou ao GitHub em 15/12, às 17:34 |
| Abertura dos 2 PRs do duelo | 14/12, 14:13 e 14:49 (36 min de diferença; os dois começaram às 13:46) |
| Do início ao merge | ~29h40 (14/12 13:46 → 15/12 19:26) |
| Da revisão ao merge | 1h23 (18:03 → 19:26) |
| CI | 4 execuções nos dois PRs, todas verdes, de 1:45 a 2:11 min |
| Tamanho | #32: 28 arquivos, +1754/−5 · #33: 25 arquivos, +1545/−4 |
| Testes | #32: 13 unitários + 8 instrumentados · #33: 13 unitários + 1 instrumentado |
| Prints | #32: 11 PNG (1,2 MB) na `main` · #33: 7 PNG (~786 KB) só na branch |
| Frames perdidos no tablet, 14/12 (cada um com o seu teste) | PdfRenderer 14,7–15,2% · PDFium 6,8% |
| Frames perdidos no tablet, 15/12 (mesmo harness) | PdfRenderer 6,2–6,6% · PDFium 6,2–7,0% |
| APK | PdfRenderer: +0 · PDFium: +18,2 MB de `.so` |
| Comentários humanos | 3 (fechamento do #33, da #10 e da #11) |
| Issues fechadas | 3 (#9, #10, #11) |

### O que funcionou

- **O duelo em paralelo, de novo.** O mesmo prompt foi usado nos dois worktrees, trocando só o motor. Os dois PRs chegaram completos e comparáveis, cada um com motor, tela de debug, teste de 50 viradas, números e prós/contras. Os dois agentes chegaram sozinhos às mesmas duas otimizações (zoom só na região visível e `prepareToDraw`). Quando o mantenedor pediu para portar as otimizações do perdedor, elas já estavam no vencedor (D-027, D-028).
- **A decisão ficou com o humano, no aparelho real.** O mantenedor instalou os dois APKs no tablet e decidiu pelo que sentiu lendo: diferença imperceptível, então fica o motor nativo, sem dependência externa. Os números de emulador serviram de apoio, não de árbitro (D-026).
- **Desconfiar de uma diferença grande demais.** O PDFium "perdia metade dos frames" do PdfRenderer. Em vez de aceitar o número, o agente do #32 rodou os dois motores no mesmo harness e achou a causa no teste (`AndroidUiDispatcher.Main` com relógio próprio) e na tela de debug (recomposição do pager a cada 500 ms). O motor não tinha nada a ver. Deu empate técnico (D-029, D-030).
- **Medir em sequência.** Os dois agentes disputaram o mesmo emulador, e a saída foi um medir depois do outro. Isso também deixa a comparação justa, sem um motor roubar CPU do outro no mesmo host.
- **Linha de base na mesma execução.** Comparar com o pager vazio, no mesmo aparelho e na mesma execução, separou o custo do motor do custo do emulador, que já perdia frames sozinho.
- **O cuidado com o PDF de teste.** O mangá real ficou fora do repositório, os prints dele saíram com a página coberta e os testes usam um PDF sintético. O Revisor conferiu os prints um a um (D-032).
- **Não bloqueante virou issue.** Os 4 itens de robustez da revisão do #32 foram para a issue #14, com arquivo:linha, sugestão e teste esperado, em vez de serem corrigidos numa tela de debug que não vai para o produto. É a dica da Fase 2 aplicada (D-031).
- **Registro com horário nos dois agentes.** É a primeira fase com a duração de todos os implementadores, inclusive do perdedor.

### Atritos

- **Dois agentes, um emulador.** Os dois precisavam do `Pixel_Tablet`, com o mesmo `applicationId`, e o `connectedAndroidTest` desinstala o app no fim: um agente apagaria o app do outro no meio da medição. O agente 1 tentou uma 2ª instância `-read-only` (recusada) e mediu primeiro num `Pixel` só dele. O agente 2 parou e perguntou. Os dois dependeram do mantenedor para liberar o tablet.
- **Números incomparáveis no primeiro dia.** Cada agente escreveu o seu teste de jank e a sua tela de debug, e os percentuais publicados em 14/12 não podiam ser comparados. A diferença vinha do teste e da tela de debug do #32, não do motor. Foi preciso uma segunda rodada para descobrir isso.
- **O empate veio depois da decisão.** O mantenedor escolheu no tablet real antes de saber que os números de emulador do dia 14 estavam distorcidos. Desta vez a medição confirmou a escolha, mas a ordem poderia ter sido a inversa.
- **Teste no aparelho real só subjetivo.** Foram ~8 minutos lendo e virando páginas com zoom, sem números medidos no aparelho e sem comparar a nitidez de forma específica, que o prompt da #11 pedia. Foi feito num Samsung Galaxy Tab S10 FE. Bastou para ver que a diferença era imperceptível, mas não deixou números de aparelho real para o diário. E a decisão só chegou ao GitHub quase 24 horas depois do teste.
- **O perdedor não foi revisado.** De novo, como na Fase 1, o PR do duelo que perdeu não passou pelo Revisor. O vencedor só foi revisado depois da decisão.
- **Prints do perdedor fora da `main`.** Os 7 prints do PDFium existem só na branch `feat/10-motor-pdfium`. Resolvido como na Fase 1: a branch não será apagada, e os links do diário continuam válidos.
- **APKs com assinaturas diferentes.** O APK da QA no emulador tinha outra chave, e a 1ª execução do teste falhou com `INSTALL_FAILED_UPDATE_INCOMPATIBLE` (o mesmo atrito da Fase 2).
- **Nits que ficaram.** Os prints 09–10 do #32 mostram 93 páginas com "60" no nome, e a margem do teste de jank continua em 15 p.p.
- **Autoria escondida pela conta única.** O comentário na #14 foi escrito pelo agente do #32 a pedido do Tiago, mas aparece como do mantenedor, porque o `gh` usa a conta dele. Só dá para saber quem escreveu perguntando. O mesmo vale para as revisões (D-002).

### Dicas

- Num duelo com medição, **separe o emulador por agente** (um AVD com nome próprio para cada um) ou combine a ordem de uso no prompt. Os dois APKs têm o mesmo `applicationId`, e o `connectedAndroidTest` desinstala o app.
- **Dê o harness de medição pronto aos dois agentes**, ou peça que o segundo rode o teste do primeiro. Números de testes diferentes não se comparam. É a mesma lição do script de prints da Fase 1.
- Antes de comparar motores, **rode a linha de base** (a mesma UI sem o motor). Se ela já perde muitos frames, o problema é o teste ou o emulador.
- Quando a diferença entre dois candidatos for grande demais, **meça os dois no mesmo harness** antes de acreditar.
- Ao testar no aparelho real, anote **modelo, data e o que foi comparado** (fluidez, nitidez, números da tela de debug), nem que seja em um comentário na issue de decisão. Se a tela de debug já mostra métricas, um print dela no aparelho real custa pouco.
- Quando um agente publicar algo com o `gh` da sua conta, peça que ele assine o texto ("Escrito por: Claude Code / Opus 5.5, agente do #N"), como o Revisor já faz.
- Para conteúdo com direitos autorais: arquivo fora do repositório, chave de "cobrir página" na tela de debug desde o primeiro dia e PDF sintético nos testes.
- Ao fechar o perdedor, decida se os prints dele vêm para `docs/diario/artefatos/` ou se a branch fica guardada. Neste projeto, a regra é não apagar as branches perdedoras.

---

## Fase 4 — MVP e fechamento

### Números

| Métrica | Valor |
| --- | --- |
| Agentes que rodaram | 9 papéis: coordenador, 6 trabalhadores (#12, #13, #14, #15, #43, #48), agente de design (#45), Revisor, QA visual. Implementação toda com Claude Code / Opus 5.5; Revisor Claude e Codex CLI / GPT-6; QA Claude e, uma vez, Codex |
| Agentes em paralelo no pico | 4 trabalhadores (16/12, 10:16), mais Revisor e QA nos mesmos PRs |
| PRs abertos na fase | 11 (#35 a #40, #42, #44, #46, #47 e #49) |
| PRs mergeados | 11, todos por squash |
| PRs descartados | 0 |
| Revisões do Claude | 10: #35 (2), #38 (2), #40 (3), #42 (2), #39 (1) |
| Revisões do Codex | 19: #39 (10), #44 (5), #37 (2), #46 (1), #49 (1) |
| Rodadas de QA visual | 14: Claude 13 (#40 2, #37 1, #39 5, #44 2, #46 1, #49 1, QA final 1), Codex 1 (#37) |
| Rodadas do trabalhador no PR mais longo | 15 (#39, leitor), mais 5 no #44 (bugs do leitor) |
| Itens pedidos pelo Codex no #39 | 16 em 5 revisões com mudanças, depois dos 5 do Revisor Claude |
| Tempo dos trabalhadores (Registro) | #12: 32 min (com o #42) · #13: 59 min · #14: ~150 min em 15 rodadas · #15: ~51 min · #43: 171 min · #45 e #48: não registrado · coordenador: ~65 min |
| Do início ao fim da fase | ~3 dias e 13h (15/12 20:35 → 19/12 09:47) |
| Issues novas abertas pelos agentes | 4 (#41, #43, #45, #48), todas fechadas na fase |
| Tamanho dos PRs grandes | #39: 151 arquivos, +6059/−141, 58 commits · #40: 137 arquivos, +5784/−208 · #44: 48 arquivos, +627/−48, 32 commits |
| Testes | 238 unitários no fim (contagem do Codex no #49) · até 51 instrumentados no tablet (fim do #44) |
| Prints | 30 dos `@Preview` (#40), 38 no #37, 55 no #39, 16 do QA final, 9 da identidade, mais os do #44, #46 e #49 |
| CI | 71 execuções desde o diário da Fase 3: 69 verdes, 2 canceladas |
| Dependências novas | 1 (`androidx.core:core-splashscreen`, #46) |
| Crédito extra | R$ 20, depois do estouro com 4 agentes em paralelo |
| Limite semanal do Claude no fim do MVP | ~14% |
| Comentários sem assinatura de agente | 1 (fechamento da #16 pelo Tiago, com o TalkBack conferido no tablet real) |

### O que funcionou

- **Contratos antes do paralelismo.** Com interfaces, placeholders que compilam e um mapa de donos, quatro worktrees abriram PR em 37 minutos e os merges deram só conflitos triviais. As poucas mudanças em código de outro dono foram combinadas na #16 antes (D-033).
- **Agente que para e pergunta.** O #12 (pastas mistas), o #15 (indicador de varredura) e o QA (trava no tablet) pararam numa decisão de produto, em vez de inventar. Saíram as decisões 7, 8 e D-039.
- **Um modelo revisando o outro.** O Codex achou muito mais que o Revisor Claude no mesmo PR, sempre com arquivo:linha e um cenário concreto. A revisão restrita ao diff novo deixou cada rodada curta (D-043).
- **O QA detalhado do Claude.** Ao testar o entorno e medir (gravação, brilho quadro a quadro, `uiautomator dump`), achou os 3 bugs da #43 num PR de Configurações, a trava sem efeito no tablet e os 6 itens de acessibilidade do QA final.
- **Teste que falha primeiro, com o caso real.** A partir da 11ª rodada do #39, todo bug de gesto começou com um teste instrumentado do leitor inteiro, rodado contra o código antigo. Foi o que destravou o ciclo dos toques.
- **Trocar a mecânica por uma regra.** O zoom do vertical saiu do ciclo de casos de canto quando o Tiago trocou "como chegar ao cartão com zoom" por "com zoom não há cartão" (D-041). O código ficou menor.
- **Fixtures de uma vez.** Os PDFs sintéticos do QA final ficaram nos emuladores e foram reutilizados no #49 sem gerar de novo.
- **Documento de passagem.** O `docs/HANDOFF-ORQUESTRADOR.md` guardou papéis, fluxo, formatos de revisão e QA, regras aprendidas e estado atual, para outro chat (ou outro modelo) assumir a orquestração.

### Atritos

- **Créditos.** Com 4 agentes em paralelo o crédito estourou, e foi preciso colocar R$ 20 a mais. Daí em diante, um agente por vez (D-042). Quando exatamente estourou: não registrado.
- **Limite semanal do Claude.** No fim do MVP estava em ~14%. A revisão já tinha ido para o Codex para poupá-lo, e o documento de passagem foi escrito para o Codex assumir a orquestração se preciso.
- **Validar sem emulador.** Com os trabalhadores proibidos de usar o emulador, os testes instrumentados do leitor ficaram 10 rodadas só compilados, e os bugs de gesto só apareciam no QA. Cada ida e volta trabalhador → Revisor → QA custou uma rodada.
- **Testes de componente isolado.** Os gestos passavam no `ReaderPage` sozinho e falhavam no pager animando. Vários "corrigido" do #39 voltaram no QA seguinte.
- **Casos de canto em cascata.** O zoom do vertical consumiu 7 rodadas em dois PRs até a regra simples.
- **Assinaturas diferentes.** APKs do CI de execuções diferentes não instalam um por cima do outro. Desinstalar apagava pastas e progresso, e o QA seguinte refazia tudo à mão. O `connectedDebugAndroidTest` também desinstala o app.
- **TalkBack pelo `adb`.** Os toques do `adb` passam direto pelo TalkBack, e nenhum agente conseguiu ouvir os anúncios. Ficou para o Tiago, no tablet real.
- **Prints com página real.** Dois prints do #39 mostravam o "Volume 01", num repositório público. O Codex pegou antes do merge, mas as versões antigas continuam no histórico da branch (commit `637602b`).
- **Commit depois da revisão.** No #49, o ajuste pedido pelo Codex entrou sem nova revisão; só o QA conferiu.
- **QA do Codex enxuto demais para ser o QA principal.** Confirmou os 2 itens pedidos, com 3 prints, sem olhar o entorno. O QA voltou para o Claude.

### Dicas

- **Paralelismo custa crédito em dobro**: além dos trabalhadores, cada PR puxa Revisor e QA. Rode em paralelo só o que é realmente independente, e prefira uma fila depois do primeiro lote. Economizar crédito nunca é motivo para adiar uma correção.
- **Divida os modelos pelo custo do papel**: implementação e QA (as partes mais caras) num, revisão no outro. Acompanhe o limite semanal e escreva o documento de passagem **antes** de o limite acabar.
- **Faça os contratos primeiro** quando for paralelizar: interfaces, placeholders que compilam, um dono por arquivo e um lugar (uma issue) para combinar mudanças em arquivo comum.
- **Use outro modelo como Revisor.** Peça revisão restrita ao diff desde o último commit revisado e um formato fixo, com bloqueantes numerados e uma seção "Para o QA visual".
- **Peça QA detalhado**: tabela por item, aparelho, número de tentativas, como mediu e print. Um QA que só confirma o pedido não acha o bug do lado.
- **Para gesto ou animação, exija o teste do caso real primeiro**, rodado contra o código antigo, e libere o emulador para quem implementa (um por vez).
- **Quando os casos de canto não param**, pergunte se dá para trocar a mecânica por uma regra de limite, mesmo aceitando um limite documentado.
- **Gere os dados de teste uma vez** numa pasta fixa (`~/tanko-fixtures` no host, `/sdcard/Documents/tanko-fixtures` no emulador) e diga no prompt para reutilizar.
- **Para testar atualização ou manter os dados do QA, compile local com a mesma chave** (ou use um `applicationIdSuffix` lado a lado). APK do CI só por cima de outro do mesmo run.
- **Acessibilidade de verdade só no aparelho**: deixe o agente conferir a árvore (`uiautomator dump`, rótulos, alvos ≥ 48 dp) e entregue um checklist do TalkBack para o humano.
- **Antes do merge, peça a alguém para abrir todos os prints** procurando conteúdo com direitos autorais.

---

## Fase 5 — Release v0.1.0

### Números

| Métrica | Valor |
| --- | --- |
| Agentes que rodaram | 3 papéis: implementador (Codex CLI / GPT-6), Revisor Codex (o próprio autor) e Revisor Claude (Claude Code / Opus 5.5) |
| PRs abertos na fase | 3 (#67, #68, #69) |
| PRs mergeados | 3, todos por squash |
| PRs descartados | 0 |
| Revisões | #67: 2 (Codex, autor: aprovado · Claude: aprovado com 5 sugestões) · #68: 0 · #69: 0 |
| Sugestões do Revisor Claude aplicadas | 5 de 5, em 2 commits |
| Commits depois da última revisão | 2 (#67) + o #68 e o #69 inteiros |
| Tempo dos agentes | não registrado (os Registros não têm início e fim) |
| Da abertura do #67 à Release | 5h01 (10:20 → 15:21) |
| Da 1ª tag à Release | 4h20 (11:01 → 15:21) |
| Tags enviadas | 3 (`d938e08`, `47af1ee`, `5ee1dde`), duas apagadas e recriadas |
| Runs do workflow Release | 4 runs, 5 tentativas: 3 falhas (2 "não corresponde", 1 "\<ausente\>"), 1 teste verde, 1 publicação verde |
| Duração de um run verde | ~2 min (2:27 no teste, 2:09 na publicação) |
| CI | 7 execuções, todas verdes |
| Configuração no GitHub | 3 secrets e 2 variáveis no fim (4 secrets e 1 variável no começo) |
| APK publicado | `TankoReader-v0.1.0.apk`, 12.014.440 bytes |
| Instalação nos aparelhos | não registrada |
| Comentários humanos | 1 (fechamento da #22: "vamoooo") |
| Issues fechadas | 1 (#22) |

### O que funcionou

- **A revisão de outro modelo.** O Codex aprovou o próprio PR em 34 s. A revisão do Claude, pedida pelo Tiago, simulou o workflow com uma keystore temporária, instalou o APK de release no emulador e achou 5 pontos reais: o passo a passo apagado, o certificado sem fixar, a tag de qualquer branch, o `Closes` precoce e o texto do tema. Todos entraram antes do merge.
- **Certificado fixado.** A trava que mais atrasou a release é a que protege as atualizações: o workflow se recusou três vezes a publicar um APK que ele não conseguia provar que era da chave oficial. Não saiu nenhuma Release errada.
- **Melhorar o diagnóstico antes de corrigir.** O #68 não achou o defeito, mas fez o log mostrar os dois valores. O run seguinte mostrou `<ausente>` e apontou direto para a extração.
- **O modo de teste.** O `publicar=false` passou na primeira vez, 16 s depois do merge, e a tag seguinte já publicou.
- **Verificação no CI dos PRs.** O `scripts/verify-apk.sh` roda em todo PR no Ubuntu, com o certificado de debug. Um defeito igual ao da 2ª falha agora aparece antes do merge.

### Atritos

- **Autorrevisão.** A revisão do Codex no #67 conferiu o diff e o Registro, mas não rodou nada e citou os testes do próprio implementador. O AGENTS.md §8 pede o agente Revisor, e o fluxo não diz que ele precisa ser outro agente.
- **PRs de correção sem revisão.** O #68 e o #69 entraram sem Revisor (o #69, 4 min depois de abrir). Os dois mexiam no passo que decide o que é publicado.
- **Teste no ambiente errado.** O #67 e o #68 testaram a extração no macOS. O runner é Ubuntu, e a extração voltava vazia lá.
- **A tag como botão de teste.** Até o #69 não havia como rodar a assinatura oficial sem uma tag. Foram três tags e duas recriações.
- **Secret mascarando o log.** O `KEY_ALIAS` `tanko` virou `***` em qualquer lugar do log, inclusive no nome do repositório e na dica do próprio workflow.
- **Secret no lugar de variável.** A `RELEASE_CERT_SHA256` foi cadastrada primeiro como secret. O workflow lê `vars`, e a diferença não aparece na tela de cadastro.
- **Mensagem de erro sem valores.** "Não corresponde" não dizia se o problema era o valor esperado ou o lido. Custou uma reexecução e um PR.
- **Sem tempo dos agentes e sem relato da instalação.** Os Registros do Codex não têm início e fim, e a #22 foi fechada sem dizer em que aparelhos o APK foi instalado.

### Dicas

- **Teste no mesmo ambiente do CI.** Se o script roda no runner Linux, rode o teste local num container Linux ou ponha o script num passo do CI dos PRs com uma chave de teste.
- **Tenha um modo de teste antes de depender de tag.** Um `workflow_dispatch` que faz tudo menos publicar custa poucas linhas e evita apagar e recriar tags.
- **O Revisor não pode ser o autor.** Peça a revisão a outro modelo, ou pelo menos a outro chat, e exija que ela rode algo (build, simulação, aparelho), não só leia o diff.
- **Correção de workflow de publicação também passa pelo Revisor**, mesmo que pequena.
- **Público em variável, segredo em secret.** O GitHub mascara qualquer ocorrência do valor de um secret. Um valor curto e comum (um alias, um nome) esconde partes do log que não têm nada a ver com ele.
- **Mensagem de erro com os dois lados.** Numa comparação que pode falhar, logue o valor esperado e o encontrado (quando forem públicos).
- **Peça ao implementador a hora de início e fim**, também ao Codex, e registre na issue em que aparelhos a versão foi instalada.

## Fase 6 — v0.2.0

- Trabalhador, Revisor e QA usam a mesma worktree por issue/PR, em chats separados, um de cada vez. Separe worktrees só para trabalho simultâneo no mesmo PR.
- Até dois agentes podem usar emuladores ao mesmo tempo. Cada um cria seu AVD com prefixo `w` (Trabalhador), `r` (Revisor) ou `q` (QA) seguido do número do PR e o apaga ao terminar. QA de um PR por vez. Agentes nunca usam aparelho físico.
- O servidor adb é compartilhado. Nunca rode `adb kill-server`.
- O repouso do Mac congela os emuladores. Use `caffeinate` nas suítes longas e encerre ao terminar.

## Fase 7 — v0.2.1

- Uma suíte instrumentada travou em um teste enquanto o orquestrador relatava andamento normal. Ele passou a usar um script que lê os registros para conferir se os testes avançam.
- O Mac dormiu das 18:02 às 19:30 e congelou o Revisor. A pedido do dono, use `caffeinate` durante o trabalho dos agentes quando ele estiver fora. Com ele no computador, não é necessário.
- Para chegar a um agente em atividade, mensagem urgente exige `agent send --now`. Sem `--now`, fica na fila.
- No [#107](https://github.com/Xtiago87/tanko-reader/pull/107), quatro rodadas de revisão expuseram combinações difíceis de prever à mão. Cenários gerados ajudaram a fechar a regra. Não há limite de rodadas. A partir da segunda, confira se os erros diminuem ou se cada correção abre outro.
- Quando o Codex atingiu o limite, o Antigravity assumiu a revisão final do #107. É o revisor reserva.
