# Fase 7 — v0.2.1 · Progresso e biblioteca

**Publicada em 26/12/2026.** Claude Code (Opus 5.6) implementou e fez o QA em chats separados. Codex (GPT-6) revisou os sete PRs e escreveu o diário. Antigravity (Gemini 4 Neon) concluiu a revisão do #107.

## O que entrou

- O progresso acompanha pastas e arquivos identificados que mudam de nome ou lugar na mesma varredura. Uma cópia começa do zero ([#107](https://github.com/Xtiago87/tanko-reader/pull/107)). A biblioteca distingue seções de mesmo nome e coloca extras antes de capítulos decimais, sem reordenar as páginas dos quadrinhos ([#100](https://github.com/Xtiago87/tanko-reader/pull/100)).
- No Android 8.0 e 8.1, um processo separado verifica cada PDF para que um arquivo corrompido ou com senha não impeça abrir os seguintes ([#102](https://github.com/Xtiago87/tanko-reader/pull/102)). A varredura trata falhas do banco e limpa capas sem uso ([#103](https://github.com/Xtiago87/tanko-reader/pull/103)).
- O leitor permite pular capítulos apagados, retoma a contagem de “Próximo” ao voltar ao app e aceita “Pular para” durante a animação ([#106](https://github.com/Xtiago87/tanko-reader/pull/106)). O menu ganhou espaço para os nomes. Também houve ajustes de concordância, texto em português com o sistema em árabe e tela de erro ([#111](https://github.com/Xtiago87/tanko-reader/pull/111)).

## Revisão e QA

No #107, quatro rodadas do Codex encontraram perdas ou trocas de progresso e preferências. Na revisão final, o Antigravity rodou o `GeneratedMovesTest` com os 30 mil cenários padrão e ampliou o teste para 200 mil em uma cópia temporária. As duas execuções passaram sem falhas e o revisor aprovou a correção.

O QA aprovou a [biblioteca](artefatos/qa/pr-100/), o [leitor](artefatos/qa/pr-106/), as [mudanças de pasta](artefatos/qa/pr-107/) e os [textos](artefatos/qa/pr-111/). No #107, o uso normal passou em celular e tablet emulados. Com arquivos de tamanho e data iguais, o QA observou uma troca de progresso. Abrir um caminho reutilizado durante a varredura ainda pode salvar a página no arquivo errado ([#108](https://github.com/Xtiago87/tanko-reader/issues/108)). Outros limites estão na [D-060](decisoes.md#d-060--progresso-ao-renomear-ou-mover).

O [#112](https://github.com/Xtiago87/tanko-reader/pull/112) isolou o cache do teste de quadrinhos e preparou a versão 0.2.1 (código 3). O [ensaio 52034756927](https://github.com/Xtiago87/tanko-reader/actions/runs/52034756927) passou no commit `374b0fe`. Em 26/12/2026, o dono instalou o APK do ensaio por cima da v0.2.0 e respondeu “deu tudo certo”, sem detalhar por aparelho.

O dono enviou a tag [v0.2.1](https://github.com/Xtiago87/tanko-reader/releases/tag/v0.2.1) no mesmo commit. O [run 52036305046](https://github.com/Xtiago87/tanko-reader/actions/runs/52036305046) publicou o `TankoReader-v0.2.1.apk` com o mesmo certificado da v0.2.0. O [milestone](https://github.com/Xtiago87/tanko-reader/milestone/4) foi fechado com todas as issues concluídas.
