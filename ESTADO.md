# Estado do TankoReader

Atualizado em 01/01/2027 · [Regras](AGENTS.md) · [Fluxo de PR](docs/FLUXO-DE-PR.md)

## Onde estamos

A [v0.2.2](https://github.com/Xtiago87/tanko-reader/releases/tag/v0.2.2) saiu em 27/12/2026 no commit `02b48bd` (versionCode 4). O [milestone 6](https://github.com/Xtiago87/tanko-reader/milestone/6) fechou com cinco issues concluídas. Não há versão em desenvolvimento.

## Próximo passo

Aguardar um EPUB real para uso e teste antes de retomar a [#73](https://github.com/Xtiago87/tanko-reader/issues/73). A [épica #71](https://github.com/Xtiago87/tanko-reader/issues/71) acompanha a pausa. Veja [D-066](docs/diario/decisoes.md#d-066--epub-congelado).

## Última validação e pendências

- O ensaio e a publicação usaram o mesmo commit. A atualização sobre a v0.2.1 foi confirmada no tablet. No celular, só houve teste em emulador.
- Na suíte instrumentada do Android 17, 300 testes passaram, 8 foram pulados e 2 falharam. As duas falhas de toque duplo em `NextChapterTest` dependem das dimensões da tela em dp e já ocorriam na v0.2.1. Veja a [fase 8](docs/diario/fase-8-v0.2.2.md).
- Ao mexer no progresso, confira [D-060 a D-065](docs/diario/decisoes.md#d-060--progresso-ao-renomear-ou-mover). Durante a varredura, o leitor só salva a página depois de confirmar o arquivo.
