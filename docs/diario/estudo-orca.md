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
