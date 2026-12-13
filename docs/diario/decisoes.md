# Decisões

Formato curto: contexto, opções, escolha, motivo, link. As entradas mais novas ficam no fim.

---

## D-001 — Numeração das issues deslocada em +2

- **Fase:** 0
- **Contexto:** o Dependabot abriu os PRs #1 e #2 antes de o script criar as issues. Issues e PRs dividem a mesma numeração, por isso a Fase 0 virou a issue #3, e não a #1 que o `PROMPTS-ORCA.md` citava.
- **Opções:** (a) manter os números do documento e conferir no GitHub a cada uso; (b) corrigir a tabela e os prompts somando +2.
- **Escolha:** (b).
- **Motivo:** com isso os prompts colados no Orca já trazem o `Closes #N` certo. O documento também ganhou uma nota que explica o deslocamento.
- **Link:** [PR #23](https://github.com/Xtiago87/tanko-reader/pull/23), commit `eedfd99`.

## D-002 — O Revisor publica com `gh pr review --comment`

- **Fase:** 0
- **Contexto:** o `gh` roda com a mesma conta que abriu o PR, e o GitHub não deixa essa conta aprovar nem pedir mudanças no próprio PR.
- **Opções:** (a) criar uma segunda conta ou um bot para o Revisor; (b) publicar a revisão como comentário e tratar a linha de veredito como aprovação.
- **Escolha:** (b). A revisão termina com "Veredito: aprovado | mudanças pedidas — <motivo>".
- **Motivo:** não registrado além da limitação do GitHub. A opção (a) não aparece discutida no PR.
- **Link:** [PR #23](https://github.com/Xtiago87/tanko-reader/pull/23), commit `02175ca`.

## D-003 — `.gitignore` curto e comentado

- **Fase:** 0
- **Contexto:** era preciso cobrir Android/Kotlin sem perder o `.DS_Store` que já estava no arquivo.
- **Opções:** (a) usar o template completo do GitHub para Android; (b) escrever uma lista curta e comentada.
- **Escolha:** (b), com os itens exigidos e mais `.cxx/`, `.externalNativeBuild/`, `.kotlin/` e `*.log`.
- **Motivo:** o template é longo e tem muitas entradas irrelevantes, como Eclipse e NDK antigo.
- **Link:** [PR #23](https://github.com/Xtiago87/tanko-reader/pull/23).

## D-004 — `docs/diario/README.md` criado fora do Cronista

- **Fase:** 0
- **Contexto:** a seção 9 do AGENTS.md diz que só o Cronista edita `docs/diario/`, mas a issue #3 pedia que o agente da Fase 0 criasse o README do diário.
- **Opções:** (a) deixar o README para o Cronista; (b) o agente da Fase 0 cria só o README e a pasta de artefatos, e deixa `decisoes.md`, `estudo-orca.md` e `fase-0-*.md` para o Cronista.
- **Escolha:** (b). O Revisor aceitou porque o pedido estava explícito na issue.
- **Motivo:** a estrutura do diário precisava existir antes da primeira rodada do Cronista.
- **Link:** [PR #23](https://github.com/Xtiago87/tanko-reader/pull/23), revisão do Revisor.

## D-005 — Branch da Fase 0 mantém o nome antigo

- **Fase:** 0
- **Contexto:** a branch se chama `chore/1-estrutura-repo`, mas a issue real é a #3 (ver D-001).
- **Opções:** (a) renomear a branch; (b) manter o nome.
- **Escolha:** (b).
- **Motivo:** o próprio `docs/PROMPTS-ORCA.md` registra esse nome para a Fase 0.
- **Link:** [PR #23](https://github.com/Xtiago87/tanko-reader/pull/23), seção Pendências.
