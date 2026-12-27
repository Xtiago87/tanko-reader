# Fase 8 — v0.2.2 · Correções no leitor

**Publicada em 27/12/2026.** Claude Code (Opus 5.6) implementou as correções e fez o QA. Codex CLI (GPT-6) revisou os quatro PRs e escreveu o diário.

## O que entrou

- Arrastar rapidamente na faixa do gesto de voltar do Android deixou de virar a página. Tocar na borda continua virando ([#115](https://github.com/Xtiago87/tanko-reader/pull/115)).
- Ao abrir um capítulo durante a varredura, o leitor confere o arquivo antes de salvar a página ([#116](https://github.com/Xtiago87/tanko-reader/pull/116)). Trocas entre arquivos de mesmo tamanho e data ainda podem passar despercebidas.
- No Android 8.0 e 8.1, se a checagem de um PDF travar, os seguintes esperam até um minuto ([#117](https://github.com/Xtiago87/tanko-reader/pull/117)).

Duas investigações terminaram sem mudança de código. Nos emuladores testados, a abertura não piscou no Android 8 a 11 ([#58](https://github.com/Xtiago87/tanko-reader/issues/58), sem teste no 8.1). Com CB7 pesado e geração de capas, houve avisos de alocação recusada, mas o app não ficou sem memória em 100 aberturas e 59 voltas com arquivos sintéticos ([#95](https://github.com/Xtiago87/tanko-reader/issues/95)).

## Revisão e QA

No #116, a revisão reproduziu perda de página e marcação de leitura no capítulo errado. As duas correções passaram na segunda rodada. O QA aprovou os [gestos](artefatos/qa/pr-115/) e a [abertura durante a varredura](artefatos/qa/pr-116/).

O [#118](https://github.com/Xtiago87/tanko-reader/pull/118) preparou a versão e ajustou as notas após a revisão para explicar quando a leitura pode continuar sem salvar. Na suíte instrumentada completa do Android 17, 300 testes passaram, 8 foram pulados e **2 falharam**. As falhas de toque duplo em `NextChapterTest` dependem das dimensões da tela em dp e também ocorreram na v0.2.1. Continuam pendentes.

## Publicação

O [ensaio](https://github.com/Xtiago87/tanko-reader/actions/runs/52144831018) passou em `02b48bd`. Segundo o dono, ele instalou o APK sobre a v0.2.1 só no tablet e respondeu “tudo ok”, sem detalhar por item. O celular foi testado apenas em emulador.

A [publicação](https://github.com/Xtiago87/tanko-reader/actions/runs/52146059635) usou o mesmo commit. O APK da [v0.2.2](https://github.com/Xtiago87/tanko-reader/releases/tag/v0.2.2) tem `versionCode 4` e o mesmo certificado da v0.2.1. O [milestone 6](https://github.com/Xtiago87/tanko-reader/milestone/6) fechou com as cinco issues concluídas.
