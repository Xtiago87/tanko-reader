# Fase 0 — Base do repositório

**Período:** 13/12/2026, das 18:37 às 19:07 (horário de Brasília)
**Issue:** [#3 — Fase 0 — Estrutura inicial do repositório](https://github.com/Xtiago87/tanko-reader/issues/3) (fechada às 19:07)
**PR:** [#23 — chore: estrutura inicial do repositório (Fase 0)](https://github.com/Xtiago87/tanko-reader/pull/23) (mergeado)
**Diário:** issue [#17](https://github.com/Xtiago87/tanko-reader/issues/17)

## Objetivo

Deixar o repositório pronto para os agentes trabalharem: pastas `docs/design/` e `docs/diario/` com READMEs, `.gitignore` para Android/Kotlin e um `README.md` curto. A issue também pedia para conferir se `AGENTS.md`, workflows, template de PR e dependabot estavam na `main`. O projeto Android ficou de fora de propósito, porque é trabalho da Fase 2.

## Antes dos agentes: o kit inicial

O mantenedor commitou o kit direto na `main` (`8568a31`, 18:37), antes de existir o fluxo de PR. O commit trouxe:

- `AGENTS.md`
- `.github/workflows/ci.yml` e `release.yml`
- `.github/pull_request_template.md`
- `.github/dependabot.yml`
- `docs/PROMPTS-ORCA.md`
- `scripts/setup-github.sh`
- `.gitignore`, só com `.DS_Store`

Logo depois o Dependabot abriu os PRs #1 e #2 (bump de `actions/checkout` e `actions/setup-java`). Em seguida o script criou as issues #3 a #22, às 18:40. Os dois PRs do Dependabot continuam abertos e não entram nesta fase.

## Agentes que rodaram

| Papel | CLI / modelo | O que fez |
| --- | --- | --- |
| Implementador | Claude Code (no Orca) / Claude Opus 5.5 | Abriu o PR #23 a partir de 3 prompts (o original e 2 de ajuste) |
| Revisor | não registrado | Publicou uma revisão no PR #23 (`gh pr review --comment`) |
| QA visual | — | Não rodou: o PR não tem tela, e o QA só entra a partir da Fase 2 |

Foi uma fase de agente único, sem duelo. Não houve PR fechado sem merge.

## O que foi gerado (PR #23)

- `docs/design/README.md`: diz que a pasta vai guardar os mockups HTML aprovados e o `design-tokens.md` (Fase 1), e repete a regra de não inventar visual antes disso.
- `docs/diario/README.md`: explica o diário e começa a linha do tempo com a Fase 0.
- `docs/diario/artefatos/.gitkeep`.
- `.gitignore` complementado: `build/`, `.gradle/`, `local.properties`, `.idea/`, `*.iml`, `captures/`, `*.jks`, `*.keystore` e `keystore.properties`. Também entraram `.cxx/`, `.externalNativeBuild/`, `.kotlin/` e `*.log`, e o `.DS_Store` foi mantido.
- `README.md` curto com o que é o app, a stack e o status.
- `docs/PROMPTS-ORCA.md`: três alterações do mantenedor, commitadas pelo agente na mesma branch (ver "Rodadas de ajuste").

Números do PR: 6 arquivos, +321/−85, 3 commits. Foi mergeado por squash como `9ea6195`.

Prints: nenhum, porque a fase não teve nada visual. `docs/diario/artefatos/` só tem o `.gitkeep`.

## Rodadas de ajuste

O PR foi aberto às 18:56 e recebeu três commits, cada um de um prompt:

1. `c91818a`: o pedido da issue, mais a primeira reescrita do `docs/PROMPTS-ORCA.md` feita pelo mantenedor.
2. `eedfd99`: o prompt citava a "issue #1", mas os números #1 e #2 já eram PRs do Dependabot. O agente usou `Closes #3` e apontou a divergência no PR. O mantenedor então somou +2 à numeração das issues em `docs/PROMPTS-ORCA.md` e tirou os links `http://` quebrados (ex.: `[AGENTS.md](http://AGENTS.md)`), que vieram provavelmente de colar o texto num editor.
3. `02175ca`: o prompt do Revisor passou a publicar com `gh pr review --comment`, porque o GitHub não deixa a mesma conta aprovar ou pedir mudanças no próprio PR. Esse prompt repetia o texto do anterior ("numeração +2 e sem links quebrados"), mas a mudança que estava de fato no worktree era a do Revisor. O agente commitou essa mudança e a registrou pelo que ela era.

Ao todo foram 3 prompts para o implementador, 2 deles de ajuste. Os ajustes vieram de correções do processo (prompts e numeração), não de problemas no que o agente entregou.

## O que o Revisor apontou

Houve uma revisão, publicada às 19:04 como comentário. O veredito foi **aprovado**: "o PR entrega exatamente o que a issue #3 pede, sem arquivos sensíveis e com um Registro completo e fiel ao diff."

Ele também conferiu os seguintes pontos:

- o escopo da issue foi cumprido;
- a mudança em `PROMPTS-ORCA.md` foi aceita, porque veio do mantenedor e estava declarada;
- o `.gitignore` tem tudo o que foi exigido;
- não há nada sensível no diff;
- o CI passou.

Sobre o `docs/diario/README.md`: a seção 9 diz que só o Cronista edita `docs/diario/`. Mesmo assim o Revisor não tratou o arquivo como violação, porque a issue #3 pedia esse arquivo explicitamente.

Observações que não bloquearam o merge:

1. O commit `c91818a` mistura os arquivos do agente com a reescrita dos prompts feita pelo mantenedor. Se isso voltar a acontecer, o ideal é separar em commits diferentes.
2. Depois do merge, o status "Em andamento" da Fase 0 no README do diário ficaria desatualizado. A correção cabe ao Cronista, na issue #17, e foi feita neste PR.
3. O nome da branch (`chore/1-…`) ainda usa o número antigo da issue. Isso já estava registrado nas pendências do PR.

A revisão cita só os commits `c91818a` e `eedfd99`. O `02175ca` (19:06) veio depois dela e foi mergeado sem uma nova rodada de revisão.

QA: não se aplica. Comentários humanos no PR: nenhum.

## CI

Os dois jobs passaram: "PR tem seção Registro" (2s) e "Build, testes e lint" (6s). O segundo ainda não roda Gradle, porque não existe projeto Android.

## Resultado

O PR #23 foi mergeado às 19:07 (`9ea6195`) e a issue #3 foi fechada. Entre abrir o PR e o merge passaram cerca de 11 minutos. O repositório ficou com a estrutura de docs, o `.gitignore` e o README, e a tabela de issues do `PROMPTS-ORCA.md` agora bate com o GitHub. A Fase 1 (duelo de design, issues #4 a #7) pode começar.

## Decisões da fase

Ver [decisoes.md](decisoes.md), entradas D-001 a D-005.
