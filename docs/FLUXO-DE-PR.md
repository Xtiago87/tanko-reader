# Fluxo de PR

Comece pelas [regras do projeto](../AGENTS.md). Este fluxo também vale para documentação, diário e scripts.

## Papéis

- **Orquestrador** envia as tarefas diretamente aos chats e acompanha os resultados. O Vigia usa um script para monitorar os registros da suíte instrumentada e avisa se ela parar no mesmo teste.
- **Trabalhador** prepara a mudança, os testes e o texto do PR. Se mudou tela, gera o APK de debug local após a aprovação da revisão. Só salva prints da implementação se mudar a tela, em `docs/diario/artefatos/<fase>/`.
- **Revisor** é outra IA, em sessão independente e somente leitura. O autor nunca revisa a própria entrega. Se o revisor ficar indisponível, outra IA independente assume.
- **QA visual** testa uma entrega por vez nos emuladores antes do commit. Usa o APK local e entrega o relatório e os prints ao Trabalhador sem alterar o app.
- **Cronista** registra a versão no diário. O **mantenedor** decide questões de produto, autoriza a entrega e faz a revisão humana, o merge e a tag.

Trabalhador, Revisor e QA usam o mesmo worktree em chats separados, um por vez. Separe worktrees se houver trabalho simultâneo na mesma entrega. Cada publicação de agente no GitHub começa pela ferramenta e pelo modelo usados.

## Da mudança local ao PR

1. Parta da `main` atualizada em branch própria (`feat/N-...`, `fix/N-...`, `design/N-...` ou `docs/...`). Prepare mudanças pequenas e descritivas. Para algo fora do escopo, prepare um comentário na issue correspondente com arquivo e linha. Avalie a prioridade pelo impacto da correção.
2. Valide a entrega e prepare o [template](../.github/pull_request_template.md) com mudanças, como testar, pendências e Registro. Use `Closes #N` se o merge resolver a issue ou `Refs #N` se faltar validação, por exemplo a publicação.
3. **Antes do commit**, salvo a exceção para prints do passo 8, peça a outra IA que revise a entrega local completa. Inclua o diff em relação à base, arquivos novos ainda fora do Git, resultados e o texto proposto. Se já houver PR, consulte também `gh pr view N --comments`.
4. Se houver bloqueios, corrija, teste e peça uma segunda revisão. Confira os pontos anteriores e apenas o que mudou desde a primeira leitura, inclusive arquivos novos. Compare se a correção introduziu regressões. **Se a segunda revisão ainda apontar qualquer bloqueio, pare e chame o mantenedor** com os itens e as evidências. Não inicie outra rodada por conta própria.
5. **Com a revisão aprovada**, se mudou tela, gere o APK local e faça o [QA visual](#qa-visual-e-emuladores) antes do commit. Inclua os prints e o relatório na entrega. Se o QA pedir correções, siga o passo 8 e repita o QA dos pontos afetados após a nova aprovação. Sem mudança de tela, siga direto ao passo 6.
6. **Pare e peça autorização** após a aprovação da revisão e, quando aplicável, do QA. Mostre mudanças por arquivo, vereditos, prints, correções, testes e lacunas, mensagem de commit sugerida, branch e confirmação da conta de autoria conferida localmente. Pergunte “Posso commitar, subir e abrir o PR?”. Um único ok explícito cobre o commit com os prints, o push e a abertura do PR. Se já houver PR, peça o ok para commitar, subir e atualizar o existente. Aprovar o plano ou a revisão não autoriza o Git.
7. Com o ok, confira a identidade antes do commit e a conta antes do push. Pare se divergirem da conta prevista. Use o endereço noreply do GitHub. Faça **um único commit com a mudança e os prints**, suba a branch e abra ou atualize o PR. Antes de `## Registro`, inclua o veredito da outra IA com ferramenta, modelo e justificativa, além do relatório de QA quando aplicável.
8. **Mudanças após a aprovação da revisão** iniciam um novo ciclo de até duas revisões do novo diff (passos 2 a 4), mesmo com PR aberto. Se a segunda ainda apontar bloqueios, pare e chame o mantenedor. A única exceção é uma mudança só de prints, que dispensa nova revisão. Confira as imagens antes de incluí-las. Se a entrega mudar após o ok do mantenedor, peça novo ok no passo 6, inclusive para prints.

Com CI verde, revisão independente, QA aplicável e revisão humana concluídos, o mantenedor faz **squash and merge** com noreply. Para publicar, siga [RELEASE.md](RELEASE.md).

## Relatório de revisão

Confira escopo, regras, design, desempenho, testes e fidelidade do Registro ao diff. Confira também os arquivos locais e os prints. **Qualquer exposição de segredo ou dado pessoal bloqueia a entrega**, inclusive nos prints dispensados de nova revisão. Em documentação, confira referências e instruções executáveis. Para o produto, siga [D-064](diario/decisoes.md#d-064--prioridade-do-uso-diário). Bloqueiam problemas de uso diário, crashes, perda ou troca de progresso e regressões frente à base. Diferencie sugestões de bloqueios pelo impacto.

1. Identifique ferramenta e modelo.
2. Na segunda rodada, use a tabela “Itens da revisão anterior” com item, resolução e evidência (arquivo, linha e teste).
3. Apresente a tabela “Diff novo” com arquivo, mudança e risco de regressão.
4. Informe testes e builds executados, números e o que ficou sem verificação.
5. Numere os bloqueios com evidências e correção esperada ou escreva “nenhum”.
6. Indique o que conferir no QA visual ou explique por que não se aplica.
7. Termine com `Veredito: aprovado — motivo` ou `Veredito: mudanças pedidas — motivo`. Entregue o relatório ao autor para incluir o veredito no PR.

## QA visual e emuladores

- No worktree aprovado, rode `./gradlew assembleDebug` e instale `app/build/outputs/apk/debug/app-debug.apk` nos emuladores de celular e tablet, com prioridade para o tablet em pé. Compare com [os mockups](design/README.md). Cubra os gestos, modos de leitura, RTL, fim de capítulo, pastas e erros afetados.
- Use apenas as [fixtures sintéticas](../tools/fixtures/README.md). Não crie arquivos de teste à mão. Nunca use aparelho físico como agente.
- No máximo dois agentes usam emuladores simultaneamente. Cada um cria e remove seu próprio AVD com prefixo `w` (Trabalhador), `r` (Revisor) ou `q` (QA) seguido do número da issue ou de um identificador curto da branch se não houver issue. Para medir desempenho, mantenha um único emulador ligado. O adb é compartilhado. Nunca rode `adb kill-server`.
- Antes de atualizar, confira a assinatura. CI e ambiente local usam a [mesma chave de debug](../tools/README.md), compatível com `adb install -r`.
- Rode `./gradlew connectedInstrumentedAndroidTest` no app instrumentado separado para preservar biblioteca e progresso do debug. Confira a contagem no XML. Uma falha de instalação pode produzir `BUILD SUCCESSFUL` sem executar testes.
- Para gestos e animações, reproduza o caso real em teste e confirme a falha antes de corrigir. Para muitas combinações, use cenários gerados, como no [#107](https://github.com/Xtiago87/tanko-reader/pull/107).
- No relatório local de QA, identifique ferramenta e modelo, apresente uma tabela por item com resultado, aparelho, medições, tentativas e evidência. Liste divergências e bugs. Termine com o veredito em uma linha. Salve os prints em `docs/diario/artefatos/qa/issue-N/` ou, sem issue, em `docs/diario/artefatos/qa/<nome-curto-da-branch>/`. Entregue-os junto com a mudança no passo 6.

## Registro e memória

O CI exige `## Registro`. Preencha fase e issue, ferramenta e modelo, resumo do pedido em 1–3 linhas, artefatos e medições, alternativas descartadas com motivos e problemas com soluções.

Só o Cronista edita os textos do diário. Ao final da versão, ele atualiza o [índice](diario/README.md) e escreve uma página curta com links para PRs, mudanças, agentes, revisão, QA, resultado e limites. Registra contexto, opções, escolha e motivo nas [decisões](diario/decisoes.md) e só aprendizados novos no [estudo do Orca](diario/estudo-orca.md). Outros agentes só adicionam prints em `artefatos/` no diário.

Preserve `design/5-b-papel`, `design/6-c-material-you` e `feat/10-motor-pdfium`. O diário referencia esses experimentos.
