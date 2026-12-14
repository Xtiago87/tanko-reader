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
| 2 | Projeto Android base | — |
| 3 | Motor de renderização de PDF | — |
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

## Índice

- [Fase 0 — Base do repositório](fase-0-base.md)
- [Fase 1 — Design](fase-1-design.md)
- [Decisões](decisoes.md): D-001 a D-005 (Fase 0), D-006 a D-014 (Fase 1)
- [Estudo do Orca](estudo-orca.md)
