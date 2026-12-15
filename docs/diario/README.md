# Diário do projeto

O TankoReader também é um estudo sobre desenvolver um app com agentes no **Orca**. Este diário registra tudo o que acontece: quais agentes rodaram, o que geraram, o que foi escolhido e por quê, revisões, problemas e aprendizados (AGENTS.md, seção 9).

## Quem escreve

- **Só o agente Cronista edita `docs/diario/`.**
- Os outros agentes contribuem com a matéria-prima:
  - a seção `## Registro` no fim de cada PR (fase e issue, agente/CLI/modelo, resumo do prompt, artefatos, alternativas descartadas, problemas e soluções);
  - prints de tudo o que for visual em `artefatos/<fase>/`.

## Estrutura

```
docs/diario/
  README.md          -> linha do tempo do projeto + índice (este arquivo)
  fase-N-<nome>.md   -> narrativa de cada fase (agentes, artefatos, escolha, revisões, resultado)
  decisoes.md        -> decisões no formato curto: contexto, opções, escolha, motivo
  estudo-orca.md     -> o que funcionou, atritos, dicas e números sobre o uso do Orca
  artefatos/         -> prints e anexos por fase
```

## Linha do tempo

| Fase | Tema | Status |
| --- | --- | --- |
| 0 | Base do repositório: AGENTS.md, CI, template de PR, estrutura de pastas | Concluída em 13/12/2026 ([fase-0-base.md](fase-0-base.md)) |
| 1 | Design (mockups e design tokens) | Concluída em 14/12/2026 ([fase-1-design.md](fase-1-design.md)) |
| 2 | Projeto Android base | Concluída em 14/12/2026 ([fase-2-fundacao.md](fase-2-fundacao.md)) |
| 3 | Motor de renderização de PDF | Concluída em 15/12/2026 ([fase-3-motor.md](fase-3-motor.md)) |
| 4 | MVP: biblioteca, leitor, configurações | — |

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

## Índice

- [Fase 0 — Base do repositório](fase-0-base.md)
- [Fase 1 — Design](fase-1-design.md)
- [Fase 2 — Fundação](fase-2-fundacao.md)
- [Fase 3 — Motor de renderização](fase-3-motor.md)
- [Decisões](decisoes.md): D-001 a D-005 (Fase 0), D-006 a D-014 (Fase 1), D-015 a D-025 (Fase 2), D-026 a D-032 (Fase 3)
- [Estudo do Orca](estudo-orca.md)
