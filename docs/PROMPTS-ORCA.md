# Prompts das fases — Orca (TankoReader)

Todos os prompts já mandam o agente ler o [`AGENTS.md`](http://AGENTS.md). Cole cada um num worktree novo do Orca.

## Antes de usar: números das issues

Os prompts usam os números que o `scripts/[setup-github.sh](http://setup-github.sh)` gera, na ordem em que cria as issues. **Confira no GitHub e ajuste se algum número estiver diferente.**


| #   | Issue                              | #   | Issue                        |
| --- | ---------------------------------- | --- | ---------------------------- |
| 1   | Fase 0 — Estrutura inicial         | 11  | Fase 4 — Telas da biblioteca |
| 2   | Fase 1 — Design A (AMOLED)         | 12  | Fase 4 — Leitor completo     |
| 3   | Fase 1 — Design B (Papel)          | 13  | Fase 4 — Configurações       |
| 4   | Fase 1 — Design C (Material You)   | 14  | Fase 4 — QA visual do MVP    |
| 5   | Fase 1 — Escolher e refinar design | 15  | Diário — Fase 0              |
| 6   | Fase 2 — Projeto Android base      | 16  | Diário — Fase 1              |
| 7   | Fase 3 — Motor PdfRenderer         | 17  | Diário — Fase 2              |
| 8   | Fase 3 — Motor PDFium              | 18  | Diário — Fase 3              |
| 9   | Fase 3 — Comparar motores          | 19  | Diário — Fase 4              |
| 10  | Fase 4 — Scanner da biblioteca     | 20  | Release v0.1.0               |


## Regras de entrega

Todo prompt de tarefa abaixo já traz as regras de entrega no final (branch, PR com template, `Closes #N`, Registro, prints). É só copiar o bloco inteiro.

---

## Agentes fixos

### Revisor — roda em cada PR aberto

```
Leia o AGENTS.md inteiro. Revise o PR #<N> com `gh pr view <N>` e `gh pr diff <N>`.

Verifique:
- aderência ao AGENTS.md: escopo do MVP, stack, regras de pastas (seção 4) e do leitor (seção 5)
- fidelidade ao design em docs/design/ (quando existir)
- bugs, performance (main thread, bitmaps, varredura de pastas com DocumentsContract)
- testes exigidos pela seção 7
- se o PR mexe só no que a issue pede (sem escopo extra)
- se a seção "## Registro" está completa e verdadeira em relação ao diff
- se nada sensível foi commitado (*.jks, *.keystore, local.properties, senhas)

Publique a revisão com `gh pr review <N>`:
--approve se estiver ok, ou --request-changes com itens numerados e acionáveis.
Não altere código. Termine com a linha:
"Veredito: aprovado | mudanças pedidas — <motivo em 1 frase>".

```

### Cronista — roda ao fim de cada fase

Troque `<F>` pelo número da fase e `<ISSUE>` pela issue do diário daquela fase (15 a 19).

```
Leia o AGENTS.md (seção 9). Você é o Cronista do TankoReader e o único que edita docs/diario/.
Tarefa: registrar a Fase <F> (issue #<ISSUE>). Branch: docs/diario-fase-<F>.

Reúna o que aconteceu desde a última entrada do diário usando:
- `gh issue list --state all` e `gh pr list --state all` (inclua PRs fechados sem merge: são os perdedores dos duelos)
- `gh pr view <N> --comments` de cada PR da fase (seção Registro, revisões do Revisor, comentários do QA e humanos)
- `git log` da main
- prints em docs/diario/artefatos/

Crie/atualize:
1. docs/diario/fase-<F>-<nome>.md: objetivo da fase, quantos agentes rodaram e com qual CLI/modelo,
   o que cada um gerou (links para PRs e prints), o que foi escolhido e por quê,
   o que o Revisor e o QA apontaram, quantas rodadas de ajuste, resultado final.
2. docs/diario/decisoes.md: uma entrada por decisão nova (contexto, opções, escolha, motivo, link).
3. docs/diario/estudo-orca.md: o que funcionou bem no Orca, atritos, dicas e números
   (agentes usados, PRs abertos/mergeados/descartados, rodadas de revisão por PR).
4. docs/diario/README.md: adicione a fase na linha do tempo.

Português, tom de diário técnico, direto. Não invente nada: se faltar informação, escreva "não registrado".
Abra o PR com o label `diario`, "Closes #<ISSUE>" e a seção "## Registro" preenchida.

```

### QA visual — roda em PRs que mexem em tela (a partir da Fase 2)

```
Leia o AGENTS.md (seções 4, 5 e 6). Teste o PR #<N>.
Baixe o APK de debug do PR (`gh run download` do artefato app-debug-pr-<N>) e instale num emulador
em dois tamanhos: celular (412x915) e tablet em pé (800x1280).
Use PDFs de teste numa estrutura de pastas igual à da seção 4 do AGENTS.md (Mangá/Kaiju, HQ/Demolidor/Arco X).

Navegue pelas telas alteradas no PR, tire prints e compare com os mockups em docs/design/.
Teste também, quando se aplicar: RTL, toque nas bordas, zoom, fim de capítulo, pasta vazia, PDF corrompido.

Salve os prints em docs/diario/artefatos/qa/pr-<N>/ (num commit na própria branch do PR)
e comente com `gh pr comment <N>`: divergências do design (com print), bugs encontrados
e um veredito em 1 linha. Não altere código do app.

```

Dica: dá pra agendar o Cronista como automação no Orca (ex.: toda noite), além de rodar no fim de cada fase.

---

## Fase 0 — Base do repo (1 agente)

```
Leia o AGENTS.md inteiro antes de começar.
Tarefa: Fase 0 — estrutura inicial do repositório (issue #1). Branch: chore/1-estrutura-repo.

Crie:
- docs/design/README.md: explica que ali ficam os mockups HTML aprovados e o design-tokens.md (Fase 1)
- docs/diario/README.md: explica o diário do projeto (seção 9 do AGENTS.md) e começa a linha do tempo com a Fase 0
- docs/diario/artefatos/.gitkeep
- .gitignore para Android/Kotlin. O arquivo já existe com .DS_Store: complemente sem apagar nada.
  Garanta que ignore: build/, .gradle/, local.properties, .idea/, *.iml, captures/,
  *.jks, *.keystore, keystore.properties e .DS_Store
- README.md curto (o que é, stack, status: em desenvolvimento), baseado no AGENTS.md

Não crie o projeto Android ainda.
Regras de entrega:
- Trabalhe só na branch indicada. Nunca faça push na main.
- Se houver projeto Android, rode ./gradlew lintDebug testDebugUnitTest assembleDebug antes de abrir o PR e garanta que passa.
- Abra o PR com `gh pr create` usando o template .github/pull_request_template.md, com "Closes #<issue>"
  e a seção "## Registro" preenchida (fase, agente/CLI/modelo, resumo do prompt, artefatos,
  alternativas descartadas, problemas). Sem o Registro o CI barra o PR.
- Se gerar algo visual, salve prints em docs/diario/artefatos/<fase>/ e cite no Registro.
- Não edite nada em docs/diario/ além de artefatos/ (o diário é do Cronista).

```

Depois do merge: rode o Revisor neste PR, adicione os status checks no ruleset e rode o Cronista (Fase 0, issue #15).

---

## Fase 1 — Design (3 agentes em paralelo)

Mesmo prompt nos 3 worktrees, trocando só `<DIRECAO>`, `<slug>` e `<ISSUE>`:


| Agente | DIREÇÃO                                                                                               | slug             | issue |
| ------ | ----------------------------------------------------------------------------------------------------- | ---------------- | ----- |
| 1      | Minimalista AMOLED: preto puro, conteúdo em destaque, UI quase invisível, acentos discretos           | `a-amoled`       | 2     |
| 2      | Editorial "papel": tons quentes, títulos com serifa, sensação de estante/livraria                     | `b-papel`        | 3     |
| 3      | Material You: cor dinâmica, superfícies tonais, formas arredondadas, cara de app nativo Samsung/Pixel | `c-material-you` | 4     |


```
Leia o AGENTS.md, principalmente as seções 2, 4, 5 e 6.
Tarefa: Fase 1 — design na direção "<slug>" (issue #<ISSUE>). Branch: design/<ISSUE>-<slug>.

Você é o designer do TankoReader. Gere mockups em HTML/CSS (um arquivo por tela, sem frameworks,
Google Fonts permitido) em docs/design/<slug>/.

DIREÇÃO: <DIRECAO>

Telas obrigatórias:
1. Biblioteca — celular (412x915): seções Mangá/HQ, "continuar lendo" no topo, grid de séries com capa e barra de progresso
2. Biblioteca — tablet em pé (800x1280) e deitado (1280x800, 2 painéis: séries | capítulos)
3. Série — lista de capítulos (lido / em andamento / não lido), botão continuar
4. Agrupador — ex.: Demolidor com seus arcos
5. Leitor — página limpa, sem UI (placeholder de página de mangá em tons de cinza), uma página por tela
6. Leitor — controles abertos (título, slider de página, "Próximo: cap. 48", atalho de configurações)
7. Configurações de leitura (bottom sheet): direção RTL/LTR, encaixe altura/largura, modo vertical, travar orientação
8. Onboarding — escolher pastas raiz (Mangá, HQ)
9. Estados: biblioteca vazia, erro ao abrir PDF

Inclua docs/design/<slug>/index.html com todas as telas lado a lado.
Escreva docs/design/<slug>/design-tokens.md com cores (claro e escuro), tipografia, espaçamentos,
raios e elevações, num formato fácil de virar tema Material 3 em Compose.
Tire um print de cada tela e salve em docs/diario/artefatos/fase-1/<slug>/.
Não escreva código Android.
Regras de entrega:
- Trabalhe só na branch indicada. Nunca faça push na main.
- Se houver projeto Android, rode ./gradlew lintDebug testDebugUnitTest assembleDebug antes de abrir o PR e garanta que passa.
- Abra o PR com `gh pr create` usando o template .github/pull_request_template.md, com "Closes #<issue>"
  e a seção "## Registro" preenchida (fase, agente/CLI/modelo, resumo do prompt, artefatos,
  alternativas descartadas, problemas). Sem o Registro o CI barra o PR.
- Se gerar algo visual, salve prints em docs/diario/artefatos/<fase>/ e cite no Registro.
- Não edite nada em docs/diario/ além de artefatos/ (o diário é do Cronista).

```

### Fase 1 — Escolha e refinamento (issue #5)

Você abre o `index.html` de cada PR e escolhe a vencedora. Depois:

```
Leia o AGENTS.md (seção 6).
Tarefa: Fase 1 — consolidar o design escolhido (issue #5). Branch: design/5-consolidar.
A direção vencedora é "<slug>", do PR #<N_VENCEDOR>.

- Traga os arquivos de docs/design/<slug>/ para a raiz de docs/design/ (sem a subpasta)
- Aplique os ajustes que eu pedir neste chat (vou usar o modo design do Orca)
- Consolide docs/design/design-tokens.md como fonte única do tema
- Mantenha os prints da vencedora em docs/diario/artefatos/fase-1/
Regras de entrega:
- Trabalhe só na branch indicada. Nunca faça push na main.
- Se houver projeto Android, rode ./gradlew lintDebug testDebugUnitTest assembleDebug antes de abrir o PR e garanta que passa.
- Abra o PR com `gh pr create` usando o template .github/pull_request_template.md, com "Closes #<issue>"
  e a seção "## Registro" preenchida (fase, agente/CLI/modelo, resumo do prompt, artefatos,
  alternativas descartadas, problemas). Sem o Registro o CI barra o PR.
- Se gerar algo visual, salve prints em docs/diario/artefatos/<fase>/ e cite no Registro.
- Não edite nada em docs/diario/ além de artefatos/ (o diário é do Cronista).

```

Depois: feche os PRs das direções perdedoras **sem merge** (comente o motivo, o Cronista usa isso) e rode o Cronista (Fase 1, issue #16).

---

## Fase 2 — Fundação (1 agente, issue #6)

```
Leia o AGENTS.md inteiro e docs/design/design-tokens.md.
Tarefa: Fase 2 — projeto Android base (issue #6). Branch: feat/6-projeto-base.

Crie o projeto conforme a seção 3 do AGENTS.md (nome TankoReader, applicationId dev.tiago.tankoreader):
- módulo app com Compose, Material 3, Hilt, Room, DataStore, Gradle wrapper e version catalog
- tema Compose a partir dos design tokens (claro, escuro e cor dinâmica)
- navegação: Onboarding -> Biblioteca -> Agrupador -> Série -> Leitor (telas placeholder)
- entidades Room iniciais: LibraryRoot, Folder (agrupador/série), Document (arquivo), ReadingProgress, SeriesSettings
- interface PageRenderer (abrir documento, contar páginas, renderizar página N em W x H para Bitmap, fechar), sem implementação
- signingConfig de release lendo SIGNING_STORE_FILE, SIGNING_STORE_PASSWORD, SIGNING_KEY_ALIAS e
  SIGNING_KEY_PASSWORD de variáveis de ambiente; sem essas variáveis, o build de debug continua funcionando
- um teste unitário simples e um @Preview por tela

O CI (.github/workflows/ci.yml) precisa ficar verde e gerar o APK de debug.
Regras de entrega:
- Trabalhe só na branch indicada. Nunca faça push na main.
- Se houver projeto Android, rode ./gradlew lintDebug testDebugUnitTest assembleDebug antes de abrir o PR e garanta que passa.
- Abra o PR com `gh pr create` usando o template .github/pull_request_template.md, com "Closes #<issue>"
  e a seção "## Registro" preenchida (fase, agente/CLI/modelo, resumo do prompt, artefatos,
  alternativas descartadas, problemas). Sem o Registro o CI barra o PR.
- Se gerar algo visual, salve prints em docs/diario/artefatos/<fase>/ e cite no Registro.
- Não edite nada em docs/diario/ além de artefatos/ (o diário é do Cronista).

```

Depois: Revisor + QA visual no PR, merge, Cronista (Fase 2, issue #17).

---

## Fase 3 — Duelo do motor (2 agentes em paralelo)


| Agente | MOTOR                                                                                      | slug          | issue |
| ------ | ------------------------------------------------------------------------------------------ | ------------- | ----- |
| 1      | `[android.graphics](http://android.graphics).pdf.PdfRenderer` do sistema, sem dependências | `pdfrenderer` | 7     |
| 2      | PDFium via uma binding Android mantida (escolha e justifique a lib no PR)                  | `pdfium`      | 8     |


```
Leia o AGENTS.md (seções 3 e 5).
Tarefa: Fase 3 — motor de renderização "<slug>" (issue #<ISSUE>). Branch: feat/<ISSUE>-motor-<slug>.

Implemente a interface PageRenderer usando: <MOTOR>
E um leitor mínimo de teste (tela de debug, acessível por um botão escondido na Biblioteca) que:
- abre um PDF escolhido pelo usuário
- mostra uma página por tela com HorizontalPager, com opção RTL
- pré-carrega 2 páginas à frente e 1 atrás, liberando bitmaps fora da janela
- renderiza na resolução real da tela e re-renderiza em alta ao dar zoom
- tem pinch-zoom e double-tap
- mostra métricas: tempo médio de renderização por página e memória usada
Inclua um teste instrumentado que vira 50 páginas seguidas medindo frames perdidos.
Documente no PR os números obtidos e os prós/contras do motor.
Salve prints da tela de debug em docs/diario/artefatos/fase-3/<slug>/.
Regras de entrega:
- Trabalhe só na branch indicada. Nunca faça push na main.
- Se houver projeto Android, rode ./gradlew lintDebug testDebugUnitTest assembleDebug antes de abrir o PR e garanta que passa.
- Abra o PR com `gh pr create` usando o template .github/pull_request_template.md, com "Closes #<issue>"
  e a seção "## Registro" preenchida (fase, agente/CLI/modelo, resumo do prompt, artefatos,
  alternativas descartadas, problemas). Sem o Registro o CI barra o PR.
- Se gerar algo visual, salve prints em docs/diario/artefatos/<fase>/ e cite no Registro.
- Não edite nada em docs/diario/ além de artefatos/ (o diário é do Cronista).

```

### Fase 3 — Decisão (issue #9)

Você instala os dois APKs no tablet, abre o mesmo volume de mangá e compara. Depois faça merge do vencedor, feche o outro **sem merge** comentando os números e o motivo, e feche a issue #9 com um comentário resumindo a decisão. Em seguida, Cronista (Fase 3, issue #18).

---

## Fase 4 — Features (coordenador + trabalhadores)

```
Leia o AGENTS.md inteiro e o design em docs/design/.
O motor de renderização já está na main. Você é o coordenador da Fase 4.

Antes de iniciar os trabalhadores, defina e faça merge (branch chore/fase-4-contratos, PR com Registro)
dos contratos entre as tarefas: interfaces de repositório, modelos de domínio e UiStates,
para evitar conflitos entre worktrees.

Depois inicie um agente trabalhador por tarefa, cada um no seu worktree:
1. Issue #10 — branch feat/10-scanner-biblioteca: seleção de pastas raiz, varredura com DocumentsContract,
   classificação agrupador/série/arquivo, ordenação natural, cache em Room, rescan incremental,
   geração e cache de capas. Testes unitários obrigatórios. (AGENTS.md seção 4)
2. Issue #11 — branch feat/11-telas-biblioteca: seções, continuar lendo, grid de séries, agrupador,
   lista de capítulos, layout adaptativo (1 ou 2 painéis), estados vazio/erro, fiel ao design.
3. Issue #12 — branch feat/12-leitor: UI imersiva, toque nas bordas, controles, encaixe altura/largura,
   modo vertical, travar orientação, progresso, próximo capítulo automático. (AGENTS.md seção 5)
4. Issue #13 — branch feat/13-configuracoes: direção padrão por seção, sobrescrita por série, preferências globais.

Repasse a cada trabalhador estas regras, trocando <issue> pelo número da tarefa dele:
Regras de entrega:
- Trabalhe só na branch indicada. Nunca faça push na main.
- Se houver projeto Android, rode ./gradlew lintDebug testDebugUnitTest assembleDebug antes de abrir o PR e garanta que passa.
- Abra o PR com `gh pr create` usando o template .github/pull_request_template.md, com "Closes #<issue>"
  e a seção "## Registro" preenchida (fase, agente/CLI/modelo, resumo do prompt, artefatos,
  alternativas descartadas, problemas). Sem o Registro o CI barra o PR.
- Se gerar algo visual, salve prints em docs/diario/artefatos/<fase>/ e cite no Registro.
- Não edite nada em docs/diario/ além de artefatos/ (o diário é do Cronista).

Ao final, comente na issue #14 um resumo do que cada trabalhador entregou, com links dos PRs.

```

Depois: QA visual do MVP completo (issue #14), Cronista (Fase 4, issue #19) e release v0.1.0 (issue #20).