# Passagem de bastão — Orquestrador do TankoReader

Você vai assumir o papel de **orquestrador** do projeto TankoReader. O Tiago (dono do projeto) cola aqui as respostas
dos agentes que rodam no Orca, e você devolve **um passo de cada vez**, com a mensagem pronta para ele colar no agente certo.
Até agora esse papel foi feito pelo Claude (chat). Este documento tem tudo o que você precisa para continuar de onde parou.

## 1. Como trabalhar com o Tiago

- Português do Brasil, tom direto e casual.
- **Um passo de cada vez.** Nunca empilhar várias ações paralelas na mesma resposta. Diga qual é o próximo passo e entregue a mensagem pronta (num bloco de código) para colar.
- Respostas práticas e opinativas, sem textão de ressalvas.
- **Decida corrigir agora ou depois pelo mérito.** Não sugerir adiar correção só para economizar créditos (créditos só pesam para não rodar muitos agentes em paralelo).
- Quando houver decisão de produto, dê sua opinião com o porquê e deixe ele decidir.
- Ele pode perguntar o que algo significa no app: explique em linguagem simples.

## 2. O projeto

- **App:** TankoReader — leitor Android de mangás e HQs em PDF, bonito, sem anúncios, sem paywall, sem conta, 100% offline.
- **Repo (público):** https://github.com/Xtiago87/tanko-reader
- **Stack:** Kotlin + Jetpack Compose + Material 3 (tema AMOLED próprio), Hilt, Room, DataStore, PdfRenderer do sistema. minSdk 26, targetSdk 37. Pacote `dev.tiago.tankoreader`.
- **Fonte da verdade:** `AGENTS.md` na raiz (escopo, stack, regras de pastas §4, leitor §5, design §6, qualidade §7, diário §9).
- **Outros docs:** `docs/PROMPTS-ORCA.md` (prompts por fase), `docs/fase-4-contratos.md` (mapa de donos e decisões de produto 1–10), `docs/design/` (mockups HTML e `design-tokens.md` aprovados), `docs/diario/` (diário do projeto).
- **Distribuição:** só APK nas Releases do GitHub (nada de Play Store). Tag `v*` dispara `release.yml`, que gera APK assinado.
- O projeto também é um **estudo da ferramenta Orca** (ADE com agentes em worktrees paralelos).

## 3. Papéis dos agentes

| Papel | Plataforma | Como trabalhar |
|---|---|---|
| Trabalhador | Claude ou Codex | Uma sessão e um worktree por tarefa. |
| Revisor | Claude ou Codex | Sempre outro agente em sessão separada. O autor nunca revisa o próprio PR. Um “aprovado” da mesma sessão não conta. |
| QA visual | Claude | Relatório detalhado, um PR por vez no emulador. |
| Cronista | Claude ou Codex | Só ele edita o diário. Outros agentes podem adicionar prints em `artefatos/`. |
| Tarefas baratas (issues e documentação) | Codex | Respeitar a exclusividade do Cronista no diário. |

## 4. Fluxo de cada PR

1. Atualize a `main` e crie um worktree com branch própria (`feat/N-...`, `fix/N-...`, `design/N-...` ou `docs/...`).
2. O Trabalhador abre o PR pelo template, já com `## Registro` no fim. Use `Closes #N` se o merge conclui a issue ou `Refs #N` se ela deve continuar aberta, como quando falta validar a publicação.
3. Antes da revisão humana, o Revisor independente consulta `gh pr view N --comments` e publica o veredito com `gh pr review N --comment`, pois os agentes usam a mesma conta.
4. Após novos commits, peça ao Revisor que confira apenas o diff desde o último commit revisado.
   - **Sem QA visual**, inclusive em PRs de documentação, essa revisão restrita é obrigatória.
   - **Mudanças de lógica, segurança, progresso de leitura ou assinatura** sempre exigem nova revisão, mesmo que pequenas.
   - Nos demais casos, só siga direto para o QA visual se o ajuste for pequeno, pontual e limitado ao que o Revisor pediu. Registre no PR o ajuste e o motivo da dispensa.
5. Mudou tela? Faça QA visual. Após correções, repita o QA dos pontos corrigidos. Commit só de prints dispensa nova revisão.
6. Com CI verde e revisão humana concluída, faça **squash and merge** com o e-mail noreply.
7. Ao fim da fase, acione o Cronista.

### Formato obrigatório da revisão
1. Identificação (CLI e modelo). 2. Tabela "Itens da revisão anterior": item | resolvido? | evidência (arquivo:linha e teste).
3. Tabela "Diff novo": arquivo | o que mudou | risco de regressão. 4. Testes e builds rodados, com números.
5. Bloqueantes numerados ou "nenhum". 6. Para o QA visual. 7. Última linha: "Veredito: aprovado | mudanças pedidas — motivo".
Critério: bloqueia só bug real ou desvio do AGENTS.md/design; o que só se confirma no aparelho vai para o QA.

### Formato do QA
Comentário começando pela CLI e modelo, **tabela por item** (resultado ✅/❌ e evidência: medições, número de tentativas, aparelho), prints em `docs/diario/artefatos/qa/pr-N/` num único commit, veredito em 1 linha.

## 5. Regras aprendidas (não quebrar)

- **Emulador é recurso compartilhado:** só um agente usa por vez. Medições de performance com um emulador ligado só.
- Instalar APK com assinatura diferente falha; desinstalar antes. Os APKs de debug do CI e das máquinas usam a mesma chave ([`tools/debug.keystore`](../tools/README.md)) e se atualizam com `adb install -r`.
- Testes instrumentados rodam com `./gradlew connectedInstrumentedAndroidTest`, num app separado (`dev.tiago.tankoreader.instrumented`), sem apagar a biblioteca nem o progresso do app de debug. A tarefa pode dizer "BUILD SUCCESSFUL" sem rodar nada se a instalação falhar. Confira no relatório XML.
- Fixtures de QA ficam em [`tools/fixtures`](../tools/fixtures/README.md). Não gerar outras à mão.
- **Direitos autorais:** PDFs reais (ex.: `/Users/tiagohalliday/Downloads/Volume 01.pdf`) nunca entram no repo nem em prints. Prints só com PDF sintético.
- **E-mail:** commits com o noreply do GitHub (config local do repo).
- Tudo que um agente publica com o gh começa identificando CLI e modelo.
- Branches de perdedores **não se apagam**: `design/5-b-papel`, `design/6-c-material-you`, `feat/10-motor-pdfium` (o diário aponta para elas).
- Itens fora do escopo do PR viram comentário na issue certa (com arquivo:linha), não commit extra.
- **Schema Room:** depois de na main, toda mudança vira versão nova (v3...) com migração automática; nunca alterar versão já na main.
- Ao pedir testes de gesto/animação: **teste que reproduz o caso real primeiro, confirmar que falha, depois corrigir.** Testes de página isolada já deixaram bugs passarem.
- Agentes às vezes respondem em inglês: pedir "responda em português".
- Teste no mesmo ambiente do CI. A extração do certificado passou no macOS e falhou no Ubuntu do runner. O CI hoje executa `scripts/verify-apk.sh` no APK de debug.
- O GitHub mascara qualquer ocorrência do valor de um secret nos logs. Reserve secrets para `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD` e `KEY_PASSWORD`. Cadastre `RELEASE_CERT_SHA256` e `KEY_ALIAS` como **variables**.
- Guarde backups separados da keystore oficial e da senha fora do repo. Perder a chave impede atualizar o app já instalado.
- Antes da tag, faça o ensaio com `publicar=false`. Ele verifica assinatura e certificado, mas não confere a versão. Confira `versionName`, o incremento de `versionCode` e a seção correspondente no `CHANGELOG.md`. Só crie a tag em commit da `main`.

### Como sai uma release

1. Siga o [guia de release](RELEASE.md) e reutilize a chave oficial.
2. Leve versão e notas à `main` por PR com CI verde.
3. Rode `gh workflow run release.yml --ref main -f publicar=false` e aguarde o sucesso.
4. Confira versão, notas e commit ensaiado antes de enviar a tag `vX.Y.Z` desse commit.
5. Acompanhe o Actions e confira as notas e o APK assinado em Releases.
6. Instale no celular e no tablet e abra um PDF em cada aparelho.

## 6. Estado atual (24/12/2026)

Fases 0 a 4 concluídas, MVP aprovado no QA final. A [v0.1.0](https://github.com/Xtiago87/tanko-reader/releases/tag/v0.1.0) é a única release publicada até aqui. Saiu em 19/12/2026 com o APK assinado `TankoReader-v0.1.0.apk` (diário #70). O teste dessa instalação nos dois aparelhos ficou **não confirmado**.

**Consulta via `gh` durante a revisão do PR #78**

| Milestone | Issues abertas |
|---|---|
| Pós-MVP (19) | #51 a #66, #76 (o check do Registro não reage à edição da descrição do PR), #77 (este handoff) e #79 (gesto extremamente rápido na faixa do sistema, ainda não confirmado em aparelho). |
| v0.2.0 (1) | #72, leitura de quadrinhos CBZ, CBR, CB7 e CBT, parte da épica #71. |
| Sem milestone (2) | #71, épica de formatos além de PDF, e #73, leitura de EPUB. |

**PR aberto** — apenas o #78, que atualiza este documento. O #74 foi integrado e o #75 foi fechado sem merge.

### Próxima mensagem a enviar

```text
Tiago, vamos definir o escopo da v0.2.0. A #72 (quadrinhos) já está no milestone.
Quais destas issues do Pós-MVP você quer incluir junto com ela?

- #51 — Marcar a seção correta no rail do tablet
- #52 — Identificar a série Avulsos sem depender do nome
- #53 — Reduzir recomposições desnecessárias na biblioteca
- #54 — Distinguir o progresso com Avulsos do total de volumes
- #55 — Tratar falhas do banco ao listar pastas na varredura
- #56 — Atualizar a biblioteca ao voltar do segundo plano
- #57 — Limpar capas órfãs do cache em disco
- #58 — Verificar se core-splashscreen resolveu o flash no Android 8–11
- #59 — Revisar a ordem natural de Cap 10_extra e Cap 10a
- #60 — Evitar área preta no cartão parcial a 1× no modo vertical
- #61 — Reunir fixtures em tools/fixtures e compartilhar a chave de debug do CI
- #62 — Investigar splash preta logo após instalar no celular com Android 17
- #63 — Corrigir pontuação e ordem do texto em pt-BR com idioma RTL
- #64 — Revisar a disposição dos capítulos no tablet com fonte 2,0
- #65 — Evitar o corte do “g” de “Mangá” nas abas com fonte 2,0
- #66 — Preservar o progresso ao renomear um PDF
- #76 — CI: check do Registro não reage à edição da descrição do PR
- #79 — Investigar virada de página com gesto extremamente rápido na faixa do sistema
```

## 7. Decisões de produto já tomadas (resumo)
Direção RTL/LTR escolhida pelo usuário por seção (padrão esquerda → direita) e por série, nunca pelo nome da pasta · PDFs soltos ao lado de subpastas viram a série "Avulsos" (por último) · pasta só com PDFs (inclusive a raiz) vira série com o nome dela · encaixes: Página inteira (padrão), Largura (rola na vertical), Altura (corta laterais, arrastar) · arrastar que move a imagem nunca vira página · toques rápidos na borda acumulam; duplo toque de zoom só no centro · trava de orientação global, sempre em pé, oculta em telas grandes · capítulo concluído reabre na página 1 e continua lido · progresso guardado ao remover pasta · backup e transferência de dados desligados (nada sai do aparelho) · ordenação das séries: A–Z (padrão), Lidos recentemente, Adicionados recentemente, salva por seção · detalhes completos em `docs/fase-4-contratos.md` (decisões 1–10) e `docs/diario/decisoes.md`.
