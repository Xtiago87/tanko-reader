# Prompts das fases — Orca (TankoReader)

> **Arquivo histórico.** Estas instruções registram fases concluídas. Para trabalhar hoje, siga [AGENTS.md](../../AGENTS.md) e o [fluxo de PR](../FLUXO-DE-PR.md).

Prompts prontos para colar, sem placeholders nas tarefas (só no Revisor, Cronista e QA, que são reutilizáveis). Cada tarefa roda num worktree novo, criado a partir da `main` atualizada (`git pull` antes).

## Status das fases


| Fase                     | Issues                   | Status                                                                   |
| ------------------------ | ------------------------ | ------------------------------------------------------------------------ |
| 0 — Base do repo         | #3                       | Concluída (PR #23, diário #24)                                           |
| 1 — Design               | #4 a #7                  | Concluída: AMOLED venceu (PR #25), consolidado no PR #28, diário #29     |
| 2 — Projeto Android base | #8                       | Concluída (PR #30, diário #31)                                           |
| 3 — Duelo do motor       | #9, #10, #11             | Concluída: PdfRenderer venceu (PR #32), PDFium fechado (#33), diário #34 |
| 4 — Features             | #12 a #16                | Concluída: MVP aprovado no QA final (PRs #35 a #49), diário #50          |
| Diário                   | #17 a #21 (uma por fase) | Fases 0 a 8 registradas                                 |
| Release v0.1.0           | #22                      | Concluída: v0.1.0 publicada (PRs #67 a #69), diário #70                  |
| Fase 6 / v0.2.0         | —                        | Publicada em 26/12/2026 |
| Fase 7 / v0.2.1         | —                        | Publicada em 26/12/2026 |
| Fase 8 / v0.2.2         | —                        | Publicada em 27/12/2026 |


## Fluxo de cada tarefa

1. `git pull` na main → worktree novo com a branch indicada no prompt
2. Colar o prompt da tarefa
3. Peça a primeira revisão a outro agente em uma sessão separada. Após novos commits, peça ao Revisor que confira apenas o diff desde o último commit revisado.
   - **Sem QA visual**, inclusive em PRs de documentação, essa revisão restrita é obrigatória.
   - **Mudanças de lógica, segurança, progresso de leitura ou assinatura** sempre exigem nova revisão, mesmo que pequenas.
   - Nos demais casos, só siga direto para o QA visual se o ajuste for pequeno, pontual e limitado ao que o Revisor pediu. Registre no PR o ajuste e o motivo da dispensa.
4. Faça QA visual se o PR mexer em tela (a partir da Fase 2). Commit só de prints do QA dispensa nova revisão.
5. Squash and merge
6. No fim da fase: Cronista

## Regras aprendidas

- Trabalhador, Revisor e QA usam a mesma worktree por issue/PR, em chats separados, um de cada vez. Separe worktrees só para trabalho simultâneo no mesmo PR.
- Até dois agentes podem usar emuladores ao mesmo tempo. Cada um cria seu AVD com prefixo `w` (Trabalhador), `r` (Revisor) ou `q` (QA) seguido do número do PR e o apaga ao terminar. QA de um PR por vez. Agentes nunca usam aparelho físico.
- O servidor adb é compartilhado. Nunca rode `adb kill-server`.
- O repouso do Mac congela os emuladores. A pedido do dono, use `caffeinate` durante o trabalho dos agentes quando ele estiver fora. Com ele no computador, não é necessário.
- **Medições de performance só com um emulador ligado**, para um agente não roubar CPU do outro.
- **PDFs com direitos autorais nunca entram no repo.** Nos testes automáticos, PDF sintético; nos prints, página coberta.
- **Tudo que um agente publica com o gh da sua conta começa identificando a CLI e o modelo** (comentários em PR e issue, revisões), para a autoria não ficar escondida.
- **Branches de perdedores de duelo não são apagadas** (`design/5-b-papel`, `design/6-c-material-you`, `feat/10-motor-pdfium`): o diário aponta para os prints delas.
- **Itens fora do escopo do PR viram comentário na issue certa** (com arquivo:linha), em vez de commit extra.

---

## Agentes fixos

### Revisor — roda em cada PR (troque `<N>`)

```
Leia o AGENTS.md inteiro. Revise o PR #<N> com `gh pr view <N>` e `gh pr diff <N>`.

Verifique:
- aderência ao AGENTS.md: escopo do MVP, stack, regras de pastas (seção 4) e do leitor (seção 5)
- fidelidade ao design aprovado em docs/design/
- bugs, performance (main thread, bitmaps, varredura de pastas com DocumentsContract)
- testes exigidos pela seção 7
- se o PR mexe só no que a issue pede (sem escopo extra)
- se a seção "## Registro" está completa e verdadeira em relação ao diff
- se nada sensível foi commitado (*.jks, *.keystore, local.properties, senhas)

Publique a revisão com `gh pr review <N> --comment` (o gh usa a mesma conta que abriu o PR,
e o GitHub não deixa aprovar nem pedir mudanças no próprio PR; o veredito vale como aprovação).
Comece o comentário identificando a CLI e o modelo que você está usando.
Se houver problemas, liste itens numerados e acionáveis. Não altere código. Termine com a linha:
"Veredito: aprovado | mudanças pedidas — <motivo em 1 frase>".
Após novos commits, revise apenas o diff desde o último commit revisado. Essa rodada é obrigatória
em PRs sem QA visual e para alterações de lógica, segurança, progresso de leitura ou assinatura.
Nos demais casos, um ajuste pequeno e pontual que atenda exclusivamente ao seu pedido pode seguir
direto ao QA visual, com a justificativa registrada no PR. Commit só de prints do QA dispensa revisão.

```

Quando houver nova rodada, no mesmo chat do Revisor:

```
Há novos commits no PR #<N>. Confira apenas o diff desde o último commit que você revisou.
Revise de novo seguindo as mesmas instruções e publique uma nova revisão com o veredito.

```

### Cronista — roda ao fim de cada fase (troque `<F>`, `<nome>` e `<ISSUE>`)


| Fase | `<F>` | `<nome>` | `<ISSUE>` |
| ---- | ----- | -------- | --------- |
| 2    | 2     | fundacao | 19        |
| 3    | 3     | motor    | 20        |
| 4    | 4     | features | 21        |


Branch: `docs/diario-fase-<F>`.

```
Leia o AGENTS.md (seção 9). Você é o Cronista do TankoReader e o único que edita docs/diario/.
Tarefa: registrar a Fase <F> (issue #<ISSUE>). Branch: docs/diario-fase-<F>.

Reúna o que aconteceu desde a última entrada do diário usando:
- `gh issue list --state all` e `gh pr list --state all` (inclua PRs fechados sem merge: são os perdedores dos duelos)
- `gh pr view <N> --comments` de cada PR da fase (seção Registro, revisões do Revisor, comentários do QA e humanos)
- `git log` da main
- prints em docs/diario/artefatos/

Crie/atualize:
1. docs/diario/fase-<F>-<nome>.md: página curta por versão com mudanças, agentes, revisão, QA, resultado, limites e links para os PRs.
2. docs/diario/decisoes.md: uma entrada por decisão nova (contexto, opções, escolha, motivo, link).
3. docs/diario/estudo-orca.md: só aprendizados novos.
4. docs/diario/README.md: adicione a fase na linha do tempo.

Português, tom de diário técnico, direto. Não invente nada: se faltar informação, escreva "não registrado".
Abra o PR com o label `diario`, "Closes #<ISSUE>" e a seção "## Registro" preenchida.

```

PR de diário também passa pelo Revisor.

### QA visual — roda em PRs que mexem em tela (troque `<N>`)

```
Leia o AGENTS.md (seções 4, 5 e 6). Teste o PR #<N>.
Baixe o APK de debug do PR (`gh run download` do artefato app-debug-pr-<N>) e instale nos emuladores
de celular e de tablet (use o tablet em pé, que é o uso principal).
Use PDFs de teste numa estrutura de pastas igual à da seção 4 do AGENTS.md (Mangá/Lâmina do Vento, HQ/Capitã Aurora/Arco 1).

Navegue pelas telas alteradas no PR, tire prints e compare com os mockups em docs/design/.
Teste também, quando se aplicar: RTL, toque nas bordas, zoom, modos de encaixe, fim de capítulo,
pasta vazia, PDF corrompido, adicionar/remover pasta.

Salve os prints em docs/diario/artefatos/qa/pr-<N>/ (num commit na própria branch do PR)
e comente com `gh pr comment <N>`: comece identificando a CLI e o modelo, depois liste
divergências do design (com print), bugs encontrados e um veredito em 1 linha. Não altere código do app.

```

---

## Fase 2 — Projeto Android base (issue #8)

**Antes de colar:** no worktree `feat/8-projeto-base`, crie o projeto pelo Android Studio (New Project → Empty Activity · Name: TankoReader · Package: dev.tiago.tankoreader · Save location: a raiz do worktree, sem subpasta · Minimum SDK: API 26 · Kotlin DSL). Depois do primeiro Gradle sync, feche o Android Studio e confira que `git diff .gitignore` está vazio.

```
Leia o AGENTS.md inteiro e docs/design/design-tokens.md.
Tarefa: Fase 2 — projeto Android base (issue #8). Branch: feat/8-projeto-base.

O projeto base já foi criado por mim com o template "Empty Activity" do Android Studio, na raiz deste worktree.
Primeiro, faça um commit só com os arquivos do template, sem alterações ("chore(8): template Empty Activity do Android Studio").
Depois adapte o projeto conforme a seção 3 do AGENTS.md (nome TankoReader, applicationId dev.tiago.tankoreader):
- Compose, Material 3, Hilt, Room, DataStore, Gradle wrapper e version catalog
- tema Compose a partir dos design tokens (escuro AMOLED como padrão, claro, e opção de cor dinâmica só no destaque)
- fontes do design empacotadas no app (res/font), sem download em tempo de execução
- navegação: Onboarding -> Biblioteca -> Agrupador -> Série -> Leitor, mais Configurações e Pastas da biblioteca (telas placeholder)
- entidades Room iniciais: LibraryRoot, Folder (agrupador/série), Document (arquivo), ReadingProgress, SeriesSettings
- interface PageRenderer (abrir documento, contar páginas, renderizar página N em W x H para Bitmap, fechar), sem implementação
- signingConfig de release lendo SIGNING_STORE_FILE, SIGNING_STORE_PASSWORD, SIGNING_KEY_ALIAS e
  SIGNING_KEY_PASSWORD de variáveis de ambiente; sem essas variáveis, o build de debug continua funcionando
- um teste unitário simples e um @Preview por tela

Rode ./gradlew lintDebug testDebugUnitTest assembleDebug e garanta que passa.
Instale o APK no emulador e confirme que o app abre e navega entre as telas placeholder.
O CI (.github/workflows/ci.yml) precisa ficar verde e gerar o APK de debug.
Anote no Registro a hora de início e de fim da tarefa.

Regras de entrega:
- Trabalhe só na branch indicada. Nunca faça push na main.
- Abra o PR com `gh pr create` usando o template .github/pull_request_template.md, com "Closes #8"
  e a seção "## Registro" preenchida (fase, agente/CLI/modelo, resumo do prompt, artefatos,
  alternativas descartadas, problemas, hora de início e fim). Sem o Registro o CI barra o PR.
- Salve prints das telas placeholder em docs/diario/artefatos/fase-2/ e cite no Registro.
- Não edite nada em docs/diario/ além de artefatos/ (o diário é do Cronista).

```

Depois: Revisor (#PR) → QA visual → merge → Cronista Fase 2 (#19).

---

## Fase 3 — Duelo do motor de renderização (2 agentes em paralelo)

Crie os dois worktrees a partir da main atualizada (com a Fase 2 já mergeada) e cole um prompt em cada.

### Agente 1 — PdfRenderer (issue #9) · branch `feat/9-motor-pdfrenderer`

```
Leia o AGENTS.md (seções 3 e 5).
Tarefa: Fase 3 — motor de renderização "pdfrenderer" (issue #9). Branch: feat/9-motor-pdfrenderer.

Implemente a interface PageRenderer usando android.graphics.pdf.PdfRenderer (do sistema, sem dependências).
E um leitor mínimo de teste (tela de debug, acessível por um botão escondido na Biblioteca) que:
- abre um PDF escolhido pelo usuário
- mostra uma página por tela com HorizontalPager, com opção RTL
- pré-carrega 2 páginas à frente e 1 atrás, liberando bitmaps fora da janela
- renderiza na resolução real da tela e re-renderiza em alta ao dar zoom
- tem pinch-zoom e double-tap
- mostra métricas: tempo médio de renderização por página e memória usada
Inclua um teste instrumentado que vira 50 páginas seguidas medindo frames perdidos.
Documente no PR os números obtidos e os prós/contras do motor.
Anote no Registro a hora de início e de fim da tarefa.

Regras de entrega:
- Trabalhe só na branch indicada. Nunca faça push na main.
- Rode ./gradlew lintDebug testDebugUnitTest assembleDebug antes de abrir o PR e garanta que passa.
- Abra o PR com `gh pr create` usando o template .github/pull_request_template.md, com "Closes #9"
  e a seção "## Registro" preenchida (fase, agente/CLI/modelo, resumo do prompt, artefatos,
  alternativas descartadas, problemas, hora de início e fim). Sem o Registro o CI barra o PR.
- Salve prints da tela de debug em docs/diario/artefatos/fase-3/pdfrenderer/ e cite no Registro.
- Não edite nada em docs/diario/ além de artefatos/ (o diário é do Cronista).

```

### Agente 2 — PDFium (issue #10) · branch `feat/10-motor-pdfium`

```
Leia o AGENTS.md (seções 3 e 5).
Tarefa: Fase 3 — motor de renderização "pdfium" (issue #10). Branch: feat/10-motor-pdfium.

Implemente a interface PageRenderer usando PDFium via uma binding Android mantida (escolha e justifique a lib no PR).
E um leitor mínimo de teste (tela de debug, acessível por um botão escondido na Biblioteca) que:
- abre um PDF escolhido pelo usuário
- mostra uma página por tela com HorizontalPager, com opção RTL
- pré-carrega 2 páginas à frente e 1 atrás, liberando bitmaps fora da janela
- renderiza na resolução real da tela e re-renderiza em alta ao dar zoom
- tem pinch-zoom e double-tap
- mostra métricas: tempo médio de renderização por página e memória usada
Inclua um teste instrumentado que vira 50 páginas seguidas medindo frames perdidos.
Documente no PR os números obtidos e os prós/contras do motor.
Anote no Registro a hora de início e de fim da tarefa.

Regras de entrega:
- Trabalhe só na branch indicada. Nunca faça push na main.
- Rode ./gradlew lintDebug testDebugUnitTest assembleDebug antes de abrir o PR e garanta que passa.
- Abra o PR com `gh pr create` usando o template .github/pull_request_template.md, com "Closes #10"
  e a seção "## Registro" preenchida (fase, agente/CLI/modelo, resumo do prompt, artefatos,
  alternativas descartadas, problemas, hora de início e fim). Sem o Registro o CI barra o PR.
- Salve prints da tela de debug em docs/diario/artefatos/fase-3/pdfium/ e cite no Registro.
- Não edite nada em docs/diario/ além de artefatos/ (o diário é do Cronista).

```

### Decisão (issue #11) — feita por você

1. Instale os dois APKs no tablet e abra o mesmo volume de mangá nos dois.
2. Compare fluidez, nitidez e os números da tela de debug.
3. Revisor no PR vencedor → merge.
4. Feche o PR perdedor **sem merge**, comentando os números e o motivo.
5. Feche a issue #11 com um comentário resumindo a decisão.
6. Cronista Fase 3 (#20).

---

## Fase 4 — Features (coordenador + trabalhadores)

Crie um worktree `chore/fase-4-contratos` a partir da main atualizada e cole:

```
Leia o AGENTS.md inteiro e o design aprovado em docs/design/.
O motor de renderização (PdfRenderer, interface PageRenderer com pageSize/renderRegion) já está na main.
Você é o coordenador da Fase 4.

Antes de começar, leia os comentários das issues #12 a #16 com `gh issue view <N> --comments`:
a #14 tem itens herdados da revisão do motor (PR #32), com arquivo e linha, que fazem parte da tarefa do leitor.
Leia também as Pendências dos PRs #30 e #32 (`gh pr view <N>`): o que ficou "para a Fase 4" entra nas tarefas abaixo.

Passo 1 — contratos: na branch chore/fase-4-contratos, defina as interfaces de repositório,
os modelos de domínio e os UiStates que as tarefas abaixo vão compartilhar, para evitar conflito entre worktrees.
Rode ./gradlew lintDebug testDebugUnitTest assembleDebug. Abra um PR com a seção "## Registro"
(sem "Closes"; cite que prepara as issues #12 a #15) e pare. Eu reviso, faço o merge e te aviso.

Passo 2 — trabalhadores: depois que eu avisar do merge dos contratos, inicie um agente trabalhador por tarefa,
cada um no seu worktree criado a partir da main atualizada:
1. Issue #12 — branch feat/12-scanner-biblioteca: seleção de pastas raiz, varredura com DocumentsContract,
   classificação agrupador/série/arquivo, ordenação natural, cache em Room, rescan incremental,
   geração e cache de capas, gerenciar pastas (regra 1b), progresso guardado ao remover pasta.
   Testes unitários obrigatórios (ordenação natural, classificação de pastas). (AGENTS.md seção 4)
2. Issue #13 — branch feat/13-telas-biblioteca: seções, continuar lendo, grid de séries, agrupador,
   lista de capítulos, layout adaptativo (rail no tablet em pé, 2 painéis no expanded), Agrupador e Série no tablet,
   estados vazio/erro, tela Pastas da biblioteca, fiel ao design.
3. Issue #14 — branch feat/14-leitor: leitor imersivo (sem status bar; controles só com toque no centro),
   toque nas bordas, controles, 3 modos de encaixe com os gestos da seção 5, modo vertical, travar orientação (global),
   progresso, próximo capítulo automático, e os 4 itens herdados do PR #32 descritos na issue #14
   (inclui mover a tela de debug do motor para src/debug).
   Testes unitários obrigatórios (próximo capítulo, progresso por série).
4. Issue #15 — branch feat/15-configuracoes: direção por seção e por série, tema, cor do sistema no destaque,
   procurar arquivos novos, sobre (versão do app), Configurações no tablet deitado como no mockup 13b,
   TalkBack anunciando o estado do switch "Cor do sistema no destaque" (Modifier.toggleable).

Repasse a cada trabalhador estas regras, com o número da issue dele:
- Trabalhe só na branch indicada. Nunca faça push na main.
- Valide com ./gradlew lintDebug testDebugUnitTest assembleDebug e com @Preview. Para emuladores, siga as regras de AVD acima.
- Abra o PR com `gh pr create` usando o template .github/pull_request_template.md, com "Closes #<número da issue>"
  e a seção "## Registro" preenchida (fase, agente/CLI/modelo, resumo do prompt, artefatos,
  alternativas descartadas, problemas, hora de início e fim). Sem o Registro o CI barra o PR.
- Se precisar de uma decisão de produto que não está no AGENTS.md ou no design, pare e pergunte em vez de inventar.
- Não edite nada em docs/diario/ além de artefatos/ (o diário é do Cronista).
- Tudo que publicar com o gh começa identificando a CLI e o modelo.

Ao final, comente na issue #16 um resumo do que cada trabalhador entregou, com links dos PRs
(começando o comentário com a CLI e o modelo).

```

**Ordem de merge sugerida:** #12 (scanner) → #13 (telas da biblioteca) → #14 (leitor) → #15 (configurações). Cada PR: Revisor → QA visual (um por vez no emulador) → merge. Se um PR ficar em conflito depois do merge de outro, peça ao trabalhador dele para fazer rebase na main.

### QA visual do MVP completo (issue #16)

Depois dos 4 merges, com o emulador de tablet e de celular:

```
Leia o AGENTS.md (seções 4, 5 e 6). Faça o QA visual do MVP completo na main (issue #16).
Gere o APK de debug da main (./gradlew assembleDebug) e instale nos emuladores de celular e de tablet (tablet em pé é o uso principal).
PDF de teste: "<arquivo-sintético>.pdf" (fora do repo). Monte com adb push uma estrutura de pastas
como a da seção 4 (Mangá/Lâmina do Vento com alguns capítulos copiando o mesmo PDF, HQ/Capitã Aurora/Arco 1). Nunca copie o PDF para o repositório.

Percorra o app inteiro: onboarding, adicionar/remover/reordenar pastas, biblioteca, agrupador, série,
leitor (RTL e LTR, toque nas bordas, zoom, 3 modos de encaixe, modo vertical, fim de capítulo e próximo capítulo,
progresso ao reabrir), configurações, tema claro/escuro, girar o tablet.
Compare com os mockups em docs/design/. Nos prints, cubra as páginas do mangá.
Salve os prints em docs/diario/artefatos/qa/mvp/ numa branch qa/16-mvp e abra um PR com "Closes #16",
o Registro e a lista de divergências e bugs (comece identificando a CLI e o modelo).

```

Depois: correções que o QA apontar → Cronista Fase 4 (#21) → release v0.1.0 (#22).
