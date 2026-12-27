# Passagem de bastão — Orquestrador do TankoReader

Você vai assumir o papel de **orquestrador** do projeto TankoReader. O dono do projeto cola aqui as respostas
dos agentes que rodam no Orca, e você devolve **um passo de cada vez**, com a mensagem pronta para ele colar no agente certo.
Na v0.2.2, Claude Code (Opus 5.6) fez a orquestração. Este documento tem tudo o que você precisa para continuar de onde parou.

## 1. Como trabalhar com o dono

- Português do Brasil, tom direto e casual.
- **Um passo de cada vez.** Nunca empilhar várias ações paralelas na mesma resposta. Diga qual é o próximo passo e entregue a mensagem pronta (num bloco de código) para colar.
- Respostas práticas e opinativas, sem textão de ressalvas.
- **Decida corrigir agora ou depois pelo mérito.** Não sugerir adiar correção só para economizar créditos (créditos só pesam para não rodar muitos agentes em paralelo).
- Quando houver decisão de produto, dê sua opinião com o porquê e deixe ele decidir.
- Ele pode perguntar o que algo significa no app: explique em linguagem simples.

## 2. O projeto

- **App:** TankoReader — leitor Android de mangás e HQs em PDF e quadrinhos compactados (CBZ, CBR, CB7 e CBT), bonito, sem anúncios, sem paywall, sem conta, 100% offline.
- **Repo (público):** https://github.com/Xtiago87/tanko-reader
- **Stack:** Kotlin + Jetpack Compose + Material 3 (tema AMOLED próprio), Hilt, Room, DataStore, PdfRenderer do sistema, Commons Compress, XZ for Java e junrar. minSdk 26, targetSdk 37. Pacote `dev.tiago.tankoreader`.
- **Fonte da verdade:** `AGENTS.md` na raiz (escopo, stack, regras de pastas §4, leitor §5, design §6, qualidade §7, diário §9).
- **Outros docs:** `docs/PROMPTS-ORCA.md` (prompts por fase), `docs/fase-4-contratos.md` (mapa de donos e decisões de produto 1–13), `docs/design/` (mockups HTML e `design-tokens.md` aprovados), `docs/diario/` (diário do projeto).
- **Distribuição:** só APK nas Releases do GitHub (nada de Play Store). Tag `v*` dispara `release.yml`, que gera APK assinado.
- O projeto também é um **estudo da ferramenta Orca** (ADE com agentes em worktrees paralelos).

## 3. Papéis dos agentes na v0.2.2

Trabalhador, Revisor e QA usam a mesma worktree por issue/PR, em chats separados, um de cada vez. Separe worktrees só para trabalho simultâneo no mesmo PR.

| Papel | Plataforma | Como trabalhar |
|---|---|---|
| Trabalhador | Claude Code (Opus 5.6) | Salva prints só quando a tela muda. |
| Revisor | Codex CLI (GPT-6) nos PRs #115 a #118, Claude para PRs do Codex | Outro agente em sessão separada. O autor nunca revisa o próprio PR. |
| Revisor reserva | Antigravity (Gemini 4 Neon no #107) | Assume quando acaba o limite do Codex. |
| Vigia | Orquestrador | Usa um script que lê os registros da suíte instrumentada e avisa se parar no mesmo teste. |
| QA visual | Claude Code (Opus 5.6) | Relatório detalhado, um PR por vez no emulador. |
| Cronista | Codex CLI (GPT-6) | Só ele edita o diário. Outros agentes podem adicionar prints em `artefatos/`. |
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
7. Ao fim da versão, acione o Cronista.

### Formato obrigatório da revisão
1. Identificação (CLI e modelo). 2. Tabela "Itens da revisão anterior": item | resolvido? | evidência (arquivo:linha e teste).
3. Tabela "Diff novo": arquivo | o que mudou | risco de regressão. 4. Testes e builds rodados, com números.
5. Bloqueantes numerados ou "nenhum". 6. Para o QA visual. 7. Última linha: "Veredito: aprovado | mudanças pedidas — motivo".
Só bloqueie por problema que o dono veria no dia a dia (celular e tablet Samsung atuais, fonte normal, português, PDF e CBR), queda do app, perda ou troca de progresso ou regressão frente à main. O restante vira sugestão ou issue no Pós-MVP.

Não há limite de rodadas. A partir da segunda, confira se os erros diminuem ou se cada correção abre outro. Para regras com muitas combinações, use cenários gerados como no #107.

### Formato do QA
Comentário começando pela CLI e modelo, **tabela por item** (resultado ✅/❌ e evidência: medições, número de tentativas, aparelho), prints em `docs/diario/artefatos/qa/pr-N/` num único commit, veredito em 1 linha.

## 5. Regras aprendidas (não quebrar)

- O dono testa só no ensaio da release, sem instalar APK a cada PR.
- Até dois agentes podem usar emuladores ao mesmo tempo. Cada um cria seu AVD com prefixo `w` (Trabalhador), `r` (Revisor) ou `q` (QA) seguido do número do PR e o apaga ao terminar. QA de um PR por vez. Agentes nunca usam aparelho físico.
- O servidor adb é compartilhado. Nunca rode `adb kill-server`.
- A pedido do dono, use `caffeinate` durante o trabalho dos agentes quando ele estiver fora. Com ele no computador, não é necessário.
- Para uma mensagem urgente chegar ao agente em atividade, use `agent send --now`. Sem essa opção, a mensagem fica na fila.
- Meça desempenho com um único emulador ligado.
- No emulador, confira a assinatura antes de atualizar. Os APKs de debug do CI e das máquinas usam a mesma chave ([chave de debug](../tools/README.md)) e se atualizam com `adb install -r`.
- Testes instrumentados rodam com `./gradlew connectedInstrumentedAndroidTest`, num app separado (`dev.tiago.tankoreader.instrumented`), sem apagar a biblioteca nem o progresso do app de debug. A tarefa pode dizer "BUILD SUCCESSFUL" sem rodar nada se a instalação falhar. Confira no relatório XML.
- Fixtures de QA ficam em [`tools/fixtures`](../tools/fixtures/README.md). Não gerar outras à mão.
- **Direitos autorais:** use apenas PDFs e quadrinhos sintéticos no repo e nos prints.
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
4. Antes da tag, o dono testa o APK assinado do ensaio no celular e no tablet, por cima da versão instalada, sem desinstalar.
5. Com o aval do dono, confira versão, notas e commit ensaiado antes de enviar a tag `vX.Y.Z` desse commit.
6. Acompanhe o Actions e confira as notas e o APK assinado em Releases.

## 6. Estado atual — 27/12/2026

A [v0.2.2](https://github.com/Xtiago87/tanko-reader/releases/tag/v0.2.2) saiu em 27/12/2026 no commit `02b48bd`. O [milestone 6](https://github.com/Xtiago87/tanko-reader/milestone/6) fechou com cinco issues concluídas. O [diário da fase 8](diario/fase-8-v0.2.2.md) registra o ensaio no tablet e as duas falhas conhecidas de toque duplo em `NextChapterTest`.

### Próxima ação

Não há versão em andamento. A [#73](https://github.com/Xtiago87/tanko-reader/issues/73) está congelada e a [épica #71](https://github.com/Xtiago87/tanko-reader/issues/71) acompanha a pausa. Retome o EPUB só quando o dono tiver um arquivo real para usar.

## 7. Decisões de produto já tomadas (resumo)

Na v0.2.1, o progresso acompanha mudanças de nome e pasta com destino inequívoco. Cópias começam do zero. A última página com defeito conta como lida. Consulte [D-060 a D-064](diario/decisoes.md#d-060--progresso-ao-renomear-ou-mover) para exceções, ordem dos extras, menu e critérios de revisão.

Na v0.2.2, o leitor só salva a página após confirmar o arquivo durante a varredura ([D-065](diario/decisoes.md#d-065--capítulo-aberto-durante-a-varredura)). O EPUB fica congelado até o dono ter um arquivo real ([D-066](diario/decisoes.md#d-066--epub-congelado)).

Direção RTL/LTR escolhida pelo usuário por seção (padrão esquerda → direita) e por série, nunca pelo nome da pasta · PDFs e quadrinhos soltos ao lado de subpastas viram a série "Avulsos" (por último) · pasta só com PDFs ou quadrinhos (inclusive a raiz) vira série com o nome dela · encaixes: Página inteira (padrão), Largura (rola na vertical), Altura (corta laterais, arrastar) · arrastar que move a imagem nunca vira página · toques rápidos na borda acumulam; duplo toque de zoom só no centro · trava de orientação global, sempre em pé, oculta em telas grandes · capítulo concluído reabre na página 1 e continua lido · progresso guardado ao remover pasta · backup e transferência de dados desligados (nada sai do aparelho) · ordenação das séries: A–Z (padrão), Lidos recentemente, Adicionados recentemente, salva por seção · detalhes completos em `docs/fase-4-contratos.md` (decisões 1–13) e `docs/diario/decisoes.md`.
