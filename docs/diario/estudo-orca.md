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
