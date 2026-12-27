# Diário do projeto

O TankoReader também é um estudo sobre desenvolver um app com agentes no **Orca**. Este diário resume cada versão e aponta para os PRs com os detalhes sobre quais agentes rodaram, o que geraram, o que foi escolhido e por quê, revisões, problemas e aprendizados (AGENTS.md, seção 9).

## Quem escreve

- **Só o agente Cronista edita `docs/diario/`.**
- Os outros agentes contribuem com a matéria-prima:
  - a seção `## Registro` no fim de cada PR (fase e issue, agente/CLI/modelo, resumo do prompt, artefatos, alternativas descartadas, problemas e soluções);
  - prints do QA em `artefatos/qa/pr-N/` e do Trabalhador em `artefatos/<fase>/` só quando a tela muda.

## Estrutura

```
docs/diario/
  README.md          -> linha do tempo do projeto + índice (este arquivo)
  fase-N-<nome>.md   -> página curta por versão
  decisoes.md        -> decisões no formato curto: contexto, opções, escolha, motivo
  estudo-orca.md     -> só aprendizados novos sobre o Orca
  artefatos/         -> prints e anexos por fase
```

## Linha do tempo

| Fase | Tema | Status |
| --- | --- | --- |
| 0 | Base do repositório: AGENTS.md, CI, template de PR, estrutura de pastas | Concluída em 13/12/2026 ([fase-0-base.md](fase-0-base.md)) |
| 1 | Design (mockups e design tokens) | Concluída em 14/12/2026 ([fase-1-design.md](fase-1-design.md)) |
| 2 | Projeto Android base | Concluída em 14/12/2026 ([fase-2-fundacao.md](fase-2-fundacao.md)) |
| 3 | Motor de renderização de PDF | Concluída em 15/12/2026 ([fase-3-motor.md](fase-3-motor.md)) |
| 4 | MVP: biblioteca, leitor, configurações | Concluída em 19/12/2026 ([fase-4-mvp.md](fase-4-mvp.md)) |
| 5 | Release v0.1.0 | Publicada em 19/12/2026 ([fase-5-release.md](fase-5-release.md)) |
| 6 | [v0.2.0 · Quadrinhos](fase-6-v0.2.0.md) | publicada em 26/12/2026 |
| 7 | [v0.2.1 · Progresso e biblioteca](fase-7-v0.2.1.md) | publicada em 26/12/2026 |
| 8 | [v0.2.2 · Correções no leitor](fase-8-v0.2.2.md) | publicada em 27/12/2026 |

### Fase 0 — Base

- Kit inicial na `main`: `AGENTS.md`, workflows de CI e release, template de PR, dependabot e `docs/PROMPTS-ORCA.md`.
- Estrutura inicial do repositório: `docs/design/`, `docs/diario/`, `.gitignore` Android/Kotlin e `README.md`.
- 13/12/2026: kit inicial direto na `main` (`8568a31`). O PR [#23](https://github.com/Xtiago87/tanko-reader/pull/23) foi aberto por 1 agente (Claude Code / Opus 5.5), passou por 3 prompts e 1 revisão do Revisor (aprovado) e foi mergeado em `9ea6195`. Com isso a issue #3 foi fechada.
- Durante a fase, a numeração das issues foi corrigida em +2 (o Dependabot ocupou #1 e #2) e o Revisor passou a publicar com `--comment`.

### Fase 1 — Design

- 13/12/2026, 19:12–19:13 (antes do duelo, fora da fase): os PRs #1 e #2 do Dependabot são mergeados.
- 13/12/2026, 19:30–19:33: três agentes (Claude Code / Opus 5.5) abrem em paralelo as propostas de design: A, AMOLED ([#25](https://github.com/Xtiago87/tanko-reader/pull/25)); C, Material You ([#26](https://github.com/Xtiago87/tanko-reader/pull/26)); e B, Editorial papel ([#27](https://github.com/Xtiago87/tanko-reader/pull/27)).
- 14/12/2026, 10:08–10:11: o mantenedor escolhe a direção A. O #25 é mergeado e o #26 e o #27 são fechados sem merge, com o motivo comentado.
- 14/12/2026, 10:22–10:42: o PR [#28](https://github.com/Xtiago87/tanko-reader/pull/28) consolida o design em `docs/design/`. Ele traz 3 modos de encaixe, a tela "Pastas da biblioteca" e Configurações, e atualiza o AGENTS.md e o prompt do Revisor. Foram 5 rodadas de commits e 2 do Revisor (mudanças pedidas → aprovado). Merge em `8418a38`. Issues #4 e #7 fechadas.
- Ficaram em aberto: as issues #5 e #6, e dois detalhes não bloqueantes do #28 (o contraste do `inverseAccent` e o tamanho do print 07b).

### Fase 2 — Fundação

- 14/12/2026, 10:51–10:52: as issues #5 e #6, pendentes da Fase 1, são fechadas à mão.
- 14/12/2026, 11:02–11:06: o mantenedor cria o projeto pelo template Empty Activity do Android Studio. Às 11:09 o implementador (Claude Code / Opus 5.5) começa.
- 11:29: o PR [#30](https://github.com/Xtiago87/tanko-reader/pull/30) é aberto com o projeto base: stack da §3, tema dos tokens, navegação placeholder, Room, `PageRenderer` e signing por variáveis de ambiente.
- 11:41–13:26: 4 rodadas do Revisor (mudanças pedidas → aprovado ×3) e, pela primeira vez, 2 rodadas do QA visual (celular e tablet). Entram no AGENTS.md a trava de orientação global (§5) e a regra de que nenhum dado sai do aparelho (§7). Os commits da branch passam para o e-mail noreply.
- 13:28: merge por squash em `3fea20b`. Issue #8 fechada.

### Fase 3 — Motor de renderização

- 14/12/2026, 13:46: dois agentes (Claude Code / Opus 5.5) começam o duelo em paralelo, um com o PdfRenderer do sistema (#9) e outro com o PDFium (#10). Os dois disputam o emulador do tablet e medem em sequência.
- 14:13: PR [#32](https://github.com/Xtiago87/tanko-reader/pull/32) (PdfRenderer, sem dependência). 14:49: PR [#33](https://github.com/Xtiago87/tanko-reader/pull/33) (PDFium via `pdfiumandroid`, +18,2 MB no APK). Nos números de cada um, o PDFium perde metade dos frames (6,8% × ~15% no tablet).
- 14/12, ~17:40–17:48: o mantenedor testa os dois APKs de debug num Samsung Galaxy Tab S10 FE, lendo o mesmo volume, sem medir números. A diferença é imperceptível e fica o PdfRenderer, que é nativo e não depende de mantenedor externo. 15/12, 17:34: o #33 é fechado sem merge. A branch dele fica guardada, com os prints.
- 15/12, 17:33–18:00: o agente do #32 roda os dois motores no mesmo harness e dá empate (6,2–6,6% × 6,2–7,0%). A diferença anterior vinha do teste e da tela de debug do #32. As otimizações do #33 já estavam no #32.
- 18:03: Revisor aprova o #32 com 6 pontos não bloqueantes. 19:24: os 4 de robustez vão para a issue #14, num comentário escrito pelo agente do #32. 19:26: merge por squash em `f499438`. 20:29: issue #11 fechada.

### Fase 4 — MVP

- 15/12/2026, 21:30: o coordenador (Claude Code / Opus 5.5) abre o PR [#35](https://github.com/Xtiago87/tanko-reader/pull/35) com os contratos e o mapa de donos. 16/12, 10:13: merge em `f7ac4fb`, depois de 2 rodadas do Revisor. As decisões de produto 1 a 9 ficam em `docs/fase-4-contratos.md` (#35 e [#36](https://github.com/Xtiago87/tanko-reader/pull/36)).
- 16/12, 10:16: quatro trabalhadores começam em paralelo, sem emulador. Em 37 min abrem os PRs [#37](https://github.com/Xtiago87/tanko-reader/pull/37) (configurações), [#38](https://github.com/Xtiago87/tanko-reader/pull/38) (scanner), [#39](https://github.com/Xtiago87/tanko-reader/pull/39) (leitor) e [#40](https://github.com/Xtiago87/tanko-reader/pull/40) (biblioteca). O paralelismo estoura os créditos, e a fase segue com um agente por vez.
- 16/12: merges do #38 (`c4e9189`), do #40 (`be7b1e2`) e do [#42](https://github.com/Xtiago87/tanko-reader/pull/42) (ordem natural, `91351aa`). Às 17:15, o Codex CLI / GPT-6 faz a sua primeira revisão no projeto e assume o papel de Revisor.
- 17–18/12: o leitor (#39) passa por 15 rodadas. No caminho, a trava de orientação, ignorada pelo Android 16+ em telas ≥ 600 dp, é escondida no tablet. Merge em `74d4ae8`, seguido do #37 (`36f99ff`).
- 18/12: o [#44](https://github.com/Xtiago87/tanko-reader/pull/44) corrige 3 bugs do leitor, e o zoom do modo vertical vira uma regra de limite (`24fc7d1`). O [#46](https://github.com/Xtiago87/tanko-reader/pull/46) traz o ícone e a splash, variação A (`1c0e96f`). O QA final aprova o MVP sem bloqueantes ([#47](https://github.com/Xtiago87/tanko-reader/pull/47), `f82708e`).
- 19/12, 09:46: o [#49](https://github.com/Xtiago87/tanko-reader/pull/49) corrige RTL pelo idioma e acessibilidade (`1dd9e0f`). O Tiago confere o TalkBack no tablet real e fecha a #16.

### Fase 5 — Release v0.1.0

- 19/12/2026, 10:20: o Codex CLI / GPT-6 abre o PR [#67](https://github.com/Xtiago87/tanko-reader/pull/67) (CHANGELOG, README com Obtainium, `release.yml`). É o primeiro PR implementado pelo Codex. Ele mesmo aprova em 34 s; o Tiago pede uma revisão do Claude, que aprova com 5 sugestões (passo a passo no repo, certificado fixado, tag só da `main`, `Refs #22`, README). Tudo aplicado; merge em `d938e08` às 11:01.
- 10:57–11:01: keystore oficial PKCS12 com uma senha, backup fora do repo, 4 secrets e a variável `RELEASE_CERT_SHA256` (cadastrada primeiro como secret, por engano). 1ª tag.
- 11:02–11:20: o Release falha duas vezes com "não corresponde", com o valor certo. O [#68](https://github.com/Xtiago87/tanko-reader/pull/68) normaliza o SHA, loga os dois valores e passa o `KEY_ALIAS`, que mascarava o nome do repositório nos logs, para variável (`47af1ee`, 14:59).
- 15:02: a 2ª tag falha com "encontrado: \<ausente\>": a extração testada no macOS não lia o `apksigner` no Linux do runner. O [#69](https://github.com/Xtiago87/tanko-reader/pull/69) cria `scripts/verify-apk.sh`, roda a verificação no CI dos PRs e adiciona o modo de teste `publicar=false` (`5ee1dde`, 15:12).
- 15:12: o modo de teste passa. 15:21: a 3ª tag publica a [v0.1.0](https://github.com/Xtiago87/tanko-reader/releases/tag/v0.1.0) com o APK assinado. 15:27: a #22 é fechada.

## Índice

- [Fase 0 — Base do repositório](fase-0-base.md)
- [Fase 1 — Design](fase-1-design.md)
- [Fase 2 — Fundação](fase-2-fundacao.md)
- [Fase 3 — Motor de renderização](fase-3-motor.md)
- [Fase 4 — MVP](fase-4-mvp.md)
- [Fase 5 — Release v0.1.0](fase-5-release.md)
- [Fase 6 — v0.2.0 · Quadrinhos](fase-6-v0.2.0.md)
- [Fase 7 — v0.2.1 · Progresso e biblioteca](fase-7-v0.2.1.md)
- [Fase 8 — v0.2.2 · Correções no leitor](fase-8-v0.2.2.md)
- [Decisões](decisoes.md): D-001 a D-005 (Fase 0), D-006 a D-014 (Fase 1), D-015 a D-025 (Fase 2), D-026 a D-032 (Fase 3), D-033 a D-045 (Fase 4), D-046 a D-051 (Fase 5), D-052 a D-059 (Fase 6), D-060 a D-064 (Fase 7), D-065 e D-066 (Fase 8)
- [Estudo do Orca](estudo-orca.md)
