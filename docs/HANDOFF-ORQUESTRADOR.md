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

## 3. Papéis dos agentes (sprint final)

| Papel | Agente | Observação |
|---|---|---|
| Trabalhador (implementa) | Claude Code no Orca → **migrar para Codex** se o limite do Claude acabar | um chat por tarefa/worktree |
| Revisor | Codex (GPT-6) | chat separado de quem implementou |
| QA visual (emulador) | Claude (relatório detalhado) → Codex com formato detalhado se o Claude acabar | um PR por vez no emulador |
| Cronista (diário) | Claude → Codex se necessário | só ele edita `docs/diario/` (exceto `artefatos/`) |

Se for o Codex fazendo o trabalho de implementação, abra um **chat novo** para ele (o contexto vem do PR: `gh pr view N --comments`).

## 4. Fluxo de cada PR

1. `git pull` na main → worktree novo com branch no padrão (`feat/N-...`, `fix/N-...`, `design/N-...`, `docs/...`).
2. Trabalhador implementa → PR com `Closes #N` e seção `## Registro` (o CI falha sem ela).
3. **Revisor** (Codex) → `gh pr review N --comment` (o gh usa a mesma conta, então não dá para aprovar formalmente; o veredito vale como aprovação).
4. Correções → **revisão restrita** só ao diff novo desde o commit revisado.
5. **QA visual** se mexe em tela → correções → QA só dos pontos corrigidos.
6. **Squash and merge** com e-mail noreply (conferir no dropdown). Commit só de prints do QA não precisa de nova revisão.
7. Fim de fase → **Cronista**.

### Formato obrigatório da revisão do Codex
1. Identificação (CLI e modelo). 2. Tabela "Itens da revisão anterior": item | resolvido? | evidência (arquivo:linha e teste).
3. Tabela "Diff novo": arquivo | o que mudou | risco de regressão. 4. Testes e builds rodados, com números.
5. Bloqueantes numerados ou "nenhum". 6. Para o QA visual. 7. Última linha: "Veredito: aprovado | mudanças pedidas — motivo".
Critério: bloqueia só bug real ou desvio do AGENTS.md/design; o que só se confirma no aparelho vai para o QA.

### Formato do QA
Comentário começando pela CLI e modelo, **tabela por item** (resultado ✅/❌ e evidência: medições, número de tentativas, aparelho), prints em `docs/diario/artefatos/qa/pr-N/` num único commit, veredito em 1 linha.

## 5. Regras aprendidas (não quebrar)

- **Emulador é recurso compartilhado:** só um agente usa por vez. Medições de performance com um emulador ligado só.
- Instalar APK com assinatura diferente falha; desinstalar antes. O `connectedDebugAndroidTest` diz "BUILD SUCCESSFUL" sem rodar nada se a instalação falhar — conferir no relatório XML. Os testes instrumentados desinstalam o app ao terminar.
- **Direitos autorais:** PDFs reais (ex.: `/Users/tiagohalliday/Downloads/Volume 01.pdf`) nunca entram no repo nem em prints. Prints só com PDF sintético.
- **E-mail:** commits com o noreply do GitHub (config local do repo).
- Tudo que um agente publica com o gh começa identificando CLI e modelo.
- Branches de perdedores **não se apagam**: `design/5-b-papel`, `design/6-c-material-you`, `feat/10-motor-pdfium` (o diário aponta para elas).
- Itens fora do escopo do PR viram comentário na issue certa (com arquivo:linha), não commit extra.
- **Arquivos sem dono** (ver `docs/fase-4-contratos.md`): mudança neles exige comentário na issue #16.
- **Schema Room:** depois de na main, toda mudança vira versão nova (v3...) com migração automática; nunca alterar versão já na main.
- Ao pedir testes de gesto/animação: **teste que reproduz o caso real primeiro, confirmar que falha, depois corrigir.** Testes de página isolada já deixaram bugs passarem.
- Agentes às vezes respondem em inglês: pedir "responda em português".

## 6. Estado atual (18/12/2026)

**Concluído e na main:** Fases 0 a 3 (diários #24, #29, #31, #34); Fase 4: contratos (#35), decisões (#36), scanner #12 (PR #38), telas da biblioteca #13 (PR #40), ordem natural #41 (PR #42), leitor #14 (PR #39, 15 rodadas), configurações #15 (PR #37).

**Em andamento:**
- **PR #44 — `fix/43-leitor` (issue #43, 3 bugs do leitor).** Bugs 1 (swipe vertical abrindo controles) e 3 (% da série; decisão 10: % máx. 99% com capítulo em andamento) aprovados no QA. Bug 2 (fim preto com zoom no modo vertical) corrigido na 3ª rodada, mas o Codex pediu mudança: **em capítulo curto o recuo da lista é incompleto** (usar o retorno de `animateScrollBy` e compensar no deslocamento da camada de zoom, VerticalReader.kt:216–217; teste com capítulo de 1 página). Mensagem já enviada ao trabalhador. **Próximo:** revisão restrita do Codex → QA só do bug 2 (arraste lento e fling, celular e tablet, capítulo curto) → merge.
- **Identidade (ícone + splash):** prompt enviado a um agente de design (worktree `design/identidade`, issue a criar por ele): 3 variações do ícone adaptativo baseadas no logo "T." do rail (ponto na cor de destaque), versão monocromática, splash Android 12+ escuro/claro, em `docs/design/identidade/index.html`. **Verificar o status do PR.** Depois: Tiago escolhe a variação → implementação (adaptive icon com foreground/background/monochrome + `androidx.core:core-splashscreen`, fundo AMOLED) → Revisor → QA → merge.

**Pendente (nesta ordem):**
1. Fechar #44 e a identidade.
2. **QA final do MVP (issue #16):** o app inteiro na main, celular e tablet, com PDFs sintéticos (prompt em `docs/PROMPTS-ORCA.md`, seção Fase 4). Inclui as pendências: RTL, Largura/Altura, modo vertical, gestos durante transições, TalkBack do switch "Cor do sistema no destaque" (conferir à mão no aparelho), split-screen.
3. **Cronista da Fase 4 (issue #21)**, branch `docs/diario-fase-4`. Registrar também: custo de rodar 4 agentes em paralelo (estourou créditos), Codex revisando Claude (achou bem mais), QA do Codex mais enxuto que o do Claude, trava de orientação ignorada pelo Android 16 em telas grandes (opção escondida no tablet), 15 rodadas do leitor.
4. **Release v0.1.0 (issue #22):** Tiago gera keystore com `keytool` (guardar bem arquivo e senha), cadastra 4 secrets no GitHub (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`), cria a tag `v0.1.0` → APK nas Releases → instalar via Obtainium no celular e tablet.

**Follow-ups conhecidos (não bloqueiam o MVP; viram issues):** rail marcado pelo nome da seção (duas raízes de mesmo nome); "Avulsos" reconhecido pelo nome na tela; recomposições extras na biblioteca; progresso conta Avulsos mas total de volumes não; `try/catch` se o banco falhar ao listar pastas no scan; rescan ao voltar do segundo plano; capas de séries removidas ficam no cache; flash preto no tema claro no Android 8–11; ordenação de "Cap 10_extra"/"Cap 10a"; dica do Revisor sobre gesto extremamente rápido na faixa do sistema.

## 7. Decisões de produto já tomadas (resumo)
Direção RTL/LTR escolhida pelo usuário por seção (padrão esquerda → direita) e por série, nunca pelo nome da pasta · PDFs soltos ao lado de subpastas viram a série "Avulsos" (por último) · pasta só com PDFs (inclusive a raiz) vira série com o nome dela · encaixes: Página inteira (padrão), Largura (rola na vertical), Altura (corta laterais, arrastar) · arrastar que move a imagem nunca vira página · toques rápidos na borda acumulam; duplo toque de zoom só no centro · trava de orientação global, sempre em pé, oculta em telas grandes · capítulo concluído reabre na página 1 e continua lido · progresso guardado ao remover pasta · backup e transferência de dados desligados (nada sai do aparelho) · ordenação das séries: A–Z (padrão), Lidos recentemente, Adicionados recentemente, salva por seção · detalhes completos em `docs/fase-4-contratos.md` (decisões 1–10) e `docs/diario/decisoes.md`.
