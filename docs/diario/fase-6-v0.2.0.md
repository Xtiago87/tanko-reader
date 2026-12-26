# Fase 6 — v0.2.0 · Quadrinhos

**Na main, aguardando ensaio e publicação.** Claude Code (Opus 5.6) implementou as mudanças do app e fez o QA em chats separados. Codex fez a revisão e escreveu o diário.

## O que entrou

- A mesma série pode misturar PDF, CBZ, CB7, CBT e CBR. O leitor ordena as imagens e reaproveita capas, gestos e progresso ([#72](https://github.com/Xtiago87/tanko-reader/issues/72), [#92](https://github.com/Xtiago87/tanko-reader/pull/92) e [#96](https://github.com/Xtiago87/tanko-reader/pull/96)). A escolha das bibliotecas seguiu a licença definida em [#87](https://github.com/Xtiago87/tanko-reader/pull/87).
- A biblioteca se atualiza ao voltar do segundo plano ([#84](https://github.com/Xtiago87/tanko-reader/pull/84)). Renomear um arquivo na mesma pasta preserva a leitura se a varredura já calculou sua assinatura ([#82](https://github.com/Xtiago87/tanko-reader/pull/82)). Renomear pastas continua em [#83](https://github.com/Xtiago87/tanko-reader/issues/83).
- A interface ganhou ajustes com fonte 2,0 e exemplos fictícios ([#88](https://github.com/Xtiago87/tanko-reader/pull/88)), o cartão “Próximo” parcialmente visível a 1× ([#89](https://github.com/Xtiago87/tanko-reader/pull/89)) e o “T.” na abertura pelo instalador ([#94](https://github.com/Xtiago87/tanko-reader/pull/94)). No Android 17, a primeira abertura após atualizar com o app nos recentes ainda pode ter fundo preto no tema claro.
- Também entraram a atualização do AndroidX ([#74](https://github.com/Xtiago87/tanko-reader/pull/74)), o handoff anterior ([#78](https://github.com/Xtiago87/tanko-reader/pull/78)), fixtures reunidas, chave de debug compartilhada e testes isolados ([#80](https://github.com/Xtiago87/tanko-reader/pull/80)) e a revalidação do Registro ao editar o PR ([#81](https://github.com/Xtiago87/tanko-reader/pull/81)).

## Revisão e QA

Em [#92](https://github.com/Xtiago87/tanko-reader/pull/92), a revisão encontrou um caso em que falta de espaço parecia corrupção e impedia tentar gerar a capa de novo. Em [#96](https://github.com/Xtiago87/tanko-reader/pull/96), o cálculo de memória ignorava que as janelas antiga e nova do RAR podiam coexistir durante a cópia. Ambos foram corrigidos.

O QA em celular e tablet emulados registrou dois limites sem bloquear os PRs. No [tablet](artefatos/qa/pr-92/tablet-01-biblioteca.png), “Quadrinhos” ficou truncado até com fonte 1,0 ([#92](https://github.com/Xtiago87/tanko-reader/pull/92)). Nos [testes de erro](artefatos/qa/pr-96/), chegar à última página com falha marcou o capítulo como lido ([#96](https://github.com/Xtiago87/tanko-reader/pull/96)).

O [#98](https://github.com/Xtiago87/tanko-reader/pull/98) preparou a versão 0.2.0 (código 2). Faltam o ensaio com `publicar=false`, o teste do dono por cima da v0.1.0 com CBR e CB7 reais e a tag.
