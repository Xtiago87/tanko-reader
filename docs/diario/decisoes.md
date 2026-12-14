# Decisões

Formato curto: contexto, opções, escolha, motivo, link. As entradas mais novas ficam no fim.

---

## D-001 — Numeração das issues deslocada em +2

- **Fase:** 0
- **Contexto:** o Dependabot abriu os PRs #1 e #2 antes de o script criar as issues. Issues e PRs dividem a mesma numeração, por isso a Fase 0 virou a issue #3, e não a #1 que o `PROMPTS-ORCA.md` citava.
- **Opções:** (a) manter os números do documento e conferir no GitHub a cada uso; (b) corrigir a tabela e os prompts somando +2.
- **Escolha:** (b).
- **Motivo:** com isso os prompts colados no Orca já trazem o `Closes #N` certo. O documento também ganhou uma nota que explica o deslocamento.
- **Link:** [PR #23](https://github.com/Xtiago87/tanko-reader/pull/23), commit `eedfd99`.

## D-002 — O Revisor publica com `gh pr review --comment`

- **Fase:** 0
- **Contexto:** o `gh` roda com a mesma conta que abriu o PR, e o GitHub não deixa essa conta aprovar nem pedir mudanças no próprio PR.
- **Opções:** (a) criar uma segunda conta ou um bot para o Revisor; (b) publicar a revisão como comentário e tratar a linha de veredito como aprovação.
- **Escolha:** (b). A revisão termina com "Veredito: aprovado | mudanças pedidas — <motivo>".
- **Motivo:** não registrado além da limitação do GitHub. A opção (a) não aparece discutida no PR.
- **Link:** [PR #23](https://github.com/Xtiago87/tanko-reader/pull/23), commit `02175ca`.

## D-003 — `.gitignore` curto e comentado

- **Fase:** 0
- **Contexto:** era preciso cobrir Android/Kotlin sem perder o `.DS_Store` que já estava no arquivo.
- **Opções:** (a) usar o template completo do GitHub para Android; (b) escrever uma lista curta e comentada.
- **Escolha:** (b), com os itens exigidos e mais `.cxx/`, `.externalNativeBuild/`, `.kotlin/` e `*.log`.
- **Motivo:** o template é longo e tem muitas entradas irrelevantes, como Eclipse e NDK antigo.
- **Link:** [PR #23](https://github.com/Xtiago87/tanko-reader/pull/23).

## D-004 — `docs/diario/README.md` criado fora do Cronista

- **Fase:** 0
- **Contexto:** a seção 9 do AGENTS.md diz que só o Cronista edita `docs/diario/`, mas a issue #3 pedia que o agente da Fase 0 criasse o README do diário.
- **Opções:** (a) deixar o README para o Cronista; (b) o agente da Fase 0 cria só o README e a pasta de artefatos, e deixa `decisoes.md`, `estudo-orca.md` e `fase-0-*.md` para o Cronista.
- **Escolha:** (b). O Revisor aceitou porque o pedido estava explícito na issue.
- **Motivo:** a estrutura do diário precisava existir antes da primeira rodada do Cronista.
- **Link:** [PR #23](https://github.com/Xtiago87/tanko-reader/pull/23), revisão do Revisor.

## D-005 — Branch da Fase 0 mantém o nome antigo

- **Fase:** 0
- **Contexto:** a branch se chama `chore/1-estrutura-repo`, mas a issue real é a #3 (ver D-001).
- **Opções:** (a) renomear a branch; (b) manter o nome.
- **Escolha:** (b).
- **Motivo:** o próprio `docs/PROMPTS-ORCA.md` registra esse nome para a Fase 0.
- **Link:** [PR #23](https://github.com/Xtiago87/tanko-reader/pull/23), seção Pendências.

## D-006 — Direção de design vencedora: A, Minimalista AMOLED

- **Fase:** 1
- **Contexto:** três agentes geraram, em paralelo, propostas completas de design (issues #4, #5 e #6).
- **Opções:** (a) Minimalista AMOLED, [PR #25](https://github.com/Xtiago87/tanko-reader/pull/25); (b) Editorial papel, [PR #27](https://github.com/Xtiago87/tanko-reader/pull/27); (c) Material You, [PR #26](https://github.com/Xtiago87/tanko-reader/pull/26).
- **Escolha:** (a). O #25 foi mergeado, e o #26 e o #27 foram fechados sem merge.
- **Motivo:** o AMOLED "combina mais comigo e com o estilo de leitura de quadrinhos e HQs". A direção B ficou em 2º lugar ("gostei bastante da sensação de estante") e fica como referência para um eventual tema alternativo. A direção C ficou "genérica demais, com cara de app da própria Google".
- **Link:** comentários de fechamento nos PRs [#26](https://github.com/Xtiago87/tanko-reader/pull/26) e [#27](https://github.com/Xtiago87/tanko-reader/pull/27).

## D-007 — Tema próprio; cor dinâmica só como opção no destaque

- **Fase:** 1
- **Contexto:** o AGENTS.md citava cor dinâmica. A direção C dependia dela, e a B apontou que ela não combina com uma paleta fixa.
- **Opções:** (a) cor dinâmica em todos os papéis; (b) tema próprio com neutros fixos e destaque fixo ("brasa" `#FF6B3D`), e a cor do sistema como opção só para o destaque (papéis `tertiary*`, Android 12+).
- **Escolha:** (b). A opção aparece nas Configurações como "Cor do sistema no destaque".
- **Motivo:** a cor dinâmica em tudo tiraria o preto puro, que é a base da direção escolhida (Registro do PR #25).
- **Link:** [PR #28](https://github.com/Xtiago87/tanko-reader/pull/28), AGENTS.md §3 e §6, `design-tokens.md`.

## D-008 — Três modos de encaixe: Página inteira, Largura e Altura

- **Fase:** 1
- **Contexto:** o prompt do duelo pedia "encaixe altura/largura". Os designers A e B notaram que, no celular em pé, encaixar uma página de mangá (~0,7) pela altura corta as laterais, porque a tela é mais estreita (~0,45).
- **Opções:** (a) manter "altura" como padrão, cortando a página; (b) "altura" significar página inteira; (c) três modos separados.
- **Escolha:** (c). "Página inteira" (padrão) mostra a página toda. "Largura" preenche a largura e rola na vertical, sem cortar as laterais. "Altura" preenche a altura, corta as laterais e permite arrastar na horizontal. O modo é lembrado por série.
- **Motivo:** deixa o padrão confortável e mantém os outros dois comportamentos para quem quiser. O texto da §5 foi corrigido na 1ª revisão, porque misturava Largura e Altura.
- **Link:** [PR #28](https://github.com/Xtiago87/tanko-reader/pull/28), tela `07b-modos-encaixe`, AGENTS.md §5.

## D-009 — Gestos em Largura e Altura

- **Fase:** 1
- **Contexto:** nos modos que passam do tamanho da tela, um swipe tanto pode mover a página quanto virar para a próxima.
- **Opções:** não registradas além da escolhida.
- **Escolha:** o arraste move a página primeiro. Ao chegar na borda da página, o próximo swipe vira a página. Tocar nas bordas da tela sempre vira a página.
- **Motivo:** é o padrão dos leitores de mangá e evita conflito entre rolar e virar a página. A decisão foi tomada pelo mantenedor no chat do agente, e o motivo foi informado depois, para o diário (PR #29).
- **Link:** [PR #28](https://github.com/Xtiago87/tanko-reader/pull/28), commits `70a362b` e `12579a2`, AGENTS.md §5.

## D-010 — Tela "Pastas da biblioteca"; remover pasta guarda o progresso

- **Fase:** 1
- **Contexto:** o MVP não tinha um lugar para gerenciar as pastas raiz depois do onboarding.
- **Opções:** para o ícone de remover: (a) lixeira; (b) `close` com diálogo de confirmação. Para o progresso ao remover: guardar ou descartar.
- **Escolha:** uma tela em Configurações para adicionar, remover e reordenar seções (regra 1b). O ícone é (b), com um diálogo que diz que nenhum arquivo é apagado. Remover a pasta guarda o progresso das séries, que volta se a pasta for adicionada de novo. Só o progresso de arquivo apagado do disco é descartado.
- **Motivo:** a lixeira sugere apagar arquivos. Guardar o progresso custa quase nada e evita perder o histórico se a pasta for adicionada de novo, por exemplo depois de trocar o cartão SD. Esse motivo foi informado pelo mantenedor para o diário (PR #29). A ressalva "apagado do disco" (`1aa209e`) separa os dois casos de "removido".
- **Link:** [PR #28](https://github.com/Xtiago87/tanko-reader/pull/28), telas `12a`–`12c` e `13a`/`13b`, AGENTS.md §4.

## D-011 — Direção de leitura definida pelo usuário por seção, com padrão esquerda → direita

- **Fase:** 1
- **Contexto:** a regra 8 da §4 dizia "(Mangá = RTL, HQ = LTR)", e o onboarding mostrava a pasta Mangá já em RTL. O Revisor apontou na 1ª revisão do #28 que isso contradizia a regra 1b.
- **Opções:** (a) deduzir a direção do nome da pasta; (b) toda seção começa em E → D e o usuário marca RTL num chip de direção.
- **Escolha:** (b). A direção nunca é deduzida do nome da pasta e pode ser sobrescrita por série. A §2 passou a dizer "Direção RTL e LTR, escolhida pelo usuário".
- **Motivo:** fica coerente com a regra 1b e evita adivinhar a partir de nomes.
- **Link:** [PR #28](https://github.com/Xtiago87/tanko-reader/pull/28), 1ª revisão, commits `72f05a1`, `4953f86` e `e6c59a3`.

## D-012 — Itens da tela de Configurações

- **Fase:** 1
- **Contexto:** a tela `11` precisava de uma lista fechada de opções, coerente com "poucas opções, todas boas".
- **Opções:** não registradas além da escolhida.
- **Escolha:** "Pastas da biblioteca", "Procurar arquivos novos", "Tema" (claro/escuro/sistema), "Cor do sistema no destaque" e "Sobre" (versão do app).
- **Motivo:** além das pastas e da cor do destaque, os itens extras se justificam assim: "Procurar arquivos novos" é um rescan manual útil, "Tema" dá controle sobre claro e escuro, e "Sobre" mostra a versão, para saber qual APK está instalado. A decisão foi tomada no chat, e o motivo foi informado pelo mantenedor para o diário (PR #29).
- **Link:** [PR #28](https://github.com/Xtiago87/tanko-reader/pull/28), commit `70a362b`, AGENTS.md §6.

## D-013 — Token `inverseAccent` para a ação do snackbar

- **Fase:** 1
- **Contexto:** a ação do snackbar estava presa ao hex `#C2410C`, e não havia regra para quando "Cor do sistema no destaque" estiver ligada (1ª revisão do #28).
- **Opções:** (a) manter o hex fixo; (b) criar um token em `TankoColors`.
- **Escolha:** (b). `inverseAccent` vale `#C2410C` no escuro e `#FF6B3D` no claro, ou seja, o `tertiary` do tema oposto. Com a cor do sistema ligada, ele usa o `tertiary` do esquema dinâmico oposto.
- **Motivo:** o snackbar tem fundo invertido, então o acento precisa vir do tema oposto para manter o contraste.
- **Pendência:** o contraste declarado (5,1:1 e 6,0:1) está acima do real (4,6:1 e 5,9:1). Ver [fase-1-design.md](fase-1-design.md), seção "O que o Revisor apontou".
- **Link:** [PR #28](https://github.com/Xtiago87/tanko-reader/pull/28), commit `72f05a1`, `design-tokens.md`.

## D-014 — O Revisor diz a CLI e o modelo, e revisa de novo depois de commits novos

- **Fase:** 1
- **Contexto:** na Fase 0, a CLI e o modelo do Revisor ficaram sem registro, e um commit entrou depois da revisão sem nova rodada (dicas no [estudo-orca.md](estudo-orca.md)).
- **Opções:** (a) manter o prompt; (b) exigir a identificação e uma nova rodada se entrar commit depois da revisão.
- **Escolha:** (b), no fim do prompt do Revisor em `docs/PROMPTS-ORCA.md`.
- **Motivo:** fechar as duas lacunas da Fase 0. Na Fase 1, as duas revisões do #28 já seguiram a regra.
- **Link:** [PR #28](https://github.com/Xtiago87/tanko-reader/pull/28), commit `e11decc`.

## D-015 — Projeto criado pelo template do Android Studio, não pelo agente

- **Fase:** 2
- **Contexto:** até a Fase 1, o prompt da Fase 2 em `docs/PROMPTS-ORCA.md` pedia ao agente "Crie o projeto conforme a seção 3".
- **Opções:** (a) o agente gera o projeto do zero; (b) o mantenedor cria o projeto no Android Studio (Empty Activity, `dev.tiago.tankoreader`, minSdk 26, Kotlin DSL) e o agente adapta.
- **Escolha:** (b). O agente primeiro commita o template sem alterações (`chore(8): template Empty Activity do Android Studio`) e depois adapta em commits separados. O prompt pede para conferir que `git diff .gitignore` está vazio depois do sync.
- **Motivo:** "achei loucura o agente escrever à mão cada arquivo que o Android Studio gera". O mantenedor preferiu a estrutura oficial do template, com o agente adaptando por cima. O commit separado do template deixa o diff do agente visível em relação ao padrão. Projeto criado entre 11:02 e 11:06 de 14/12. Motivo informado para o diário (PR #31).
- **Link:** [PR #30](https://github.com/Xtiago87/tanko-reader/pull/30), commit `docs(prompts): atualiza prompts para o estado atual do projeto`.

## D-016 — Versões do build e bibliotecas

- **Fase:** 2
- **Contexto:** o template veio com AGP 9.0.1 e Gradle 9.1, e o build quebrou com as versões atuais do AndroidX.
- **Opções:** manter o template, ou subir AGP/Gradle; Kotlin 2.5.0 ou 2.4.x; Navigation 3 ou Navigation Compose; `applicationIdSuffix = ".debug"` ou não.
- **Escolha:** AGP 9.5.3, Gradle 9.9.4, compileSdk/targetSdk 37 (minor 2), **Kotlin 2.4.21**, Navigation Compose 2.10 com rotas `@Serializable`, e o mesmo `applicationId` em todos os builds.
- **Motivo:** core 1.19 e Compose 1.13 exigem AGP ≥ 9.1 e compileSdk 37.1+. O Hilt 2.61 não lê metadados do Kotlin 2.5.0. Navigation Compose é a opção estável. O AGENTS.md define um único `applicationId`. Os 3 avisos de lint `NewerVersionAvailable` (Kotlin 2.5.0) ficam de propósito.
- **Link:** [PR #30](https://github.com/Xtiago87/tanko-reader/pull/30), Registro.

## D-017 — Fontes empacotadas e ícones como vector drawables

- **Fase:** 2
- **Contexto:** o design usa Inter, Inter Tight e Material Symbols Rounded.
- **Opções:** Downloadable Fonts ou fontes em `res/font/`; `material-icons-extended` ou vector drawables.
- **Escolha:** Inter e Inter Tight **variáveis** (2 arquivos, OFL, licenças em `assets/licenses/`) e ícones como vector drawables (Material Symbols Rounded, peso 300).
- **Motivo:** Downloadable Fonts dependem do Play Services (fora do escopo). `material-icons-extended` é grande e descontinuada para poucos ícones. As fontes somam ~1,4 MB no APK de 15,8 MB.
- **Link:** [PR #30](https://github.com/Xtiago87/tanko-reader/pull/30), Registro.

## D-018 — `PageRenderer` como fábrica de `RenderedDocument`

- **Fase:** 2
- **Contexto:** a interface do motor (AGENTS §3) precisa abrir, contar páginas, renderizar e fechar.
- **Opções:** (a) um objeto só com estado (open/pageCount/render/close); (b) `PageRenderer.open(uri)` devolve um `RenderedDocument` `Closeable`.
- **Escolha:** (b), com erros tipados (senha, corrompido, ilegível). Aprovado pelo Tiago "como está".
- **Motivo:** não existe o estado "não aberto" e dá para abrir dois documentos ao mesmo tempo, para pré-carregar o próximo capítulo.
- **Link:** [PR #30](https://github.com/Xtiago87/tanko-reader/pull/30), `render/PageRenderer.kt`.

## D-019 — "Travar orientação" é preferência global

- **Fase:** 2
- **Contexto:** a §5 do AGENTS.md citava a trava de orientação sem dizer se era por série ou global.
- **Opções:** (a) campo em `SeriesSettings` (Room); (b) preferência global no DataStore.
- **Escolha:** (b). `UserPreferences.lockOrientation`, ainda sem UI. `SeriesSettings` não ganhou campo de orientação.
- **Motivo:** o mantenedor lê sempre em pé, então configurar por série seria trabalho à toa. Decisão do Tiago na revisão do PR, registrada no AGENTS.md §5; o motivo foi informado para o diário (PR #31).
- **Link:** [PR #30](https://github.com/Xtiago87/tanko-reader/pull/30), commits `docs(agents): lock orientation is a global preference` e `feat(8): add global lock orientation preference`.

## D-020 — Nenhum dado sai do aparelho (backup e transferência desligados)

- **Fase:** 2
- **Contexto:** o template vinha com `allowBackup="true"` e regras vazias. O Revisor apontou que o Auto Backup mandaria Room e DataStore para o Google Drive e que um restore traria URIs do SAF sem permissão.
- **Opções:** (a) só `allowBackup="false"` (pedido do Revisor); (b) `allowBackup="false"` mais `data_extraction_rules.xml` excluindo todos os domínios de `cloud-backup` e `device-transfer`; (c) `fullBackupContent` para API < 31.
- **Escolha:** (b). (c) foi descartada por ser redundante com `allowBackup="false"`; o lint `DataExtractionRules` foi suprimido com justificativa.
- **Motivo:** no Android 12+, `allowBackup="false"` sozinho não bloqueia a transferência entre aparelhos. O app é 100% offline, e as permissões de pasta não sobrevivem a um restore. Decisão do Tiago, registrada no AGENTS.md §7. Verificado com `dumpsys package` e `aapt2 dump xmltree`.
- **Link:** [PR #30](https://github.com/Xtiago87/tanko-reader/pull/30), commits `ea1bf29`, `35ed5ff`, `93b3c92` e `9a95ef5`.

## D-021 — Abertura sem flash: só no Android 12+

- **Fase:** 2
- **Contexto:** a janela é preta antes do primeiro frame, e quem usa o tema claro via um quadro preto (~1,1 s medido).
- **Opções:** (a) `UiModeManager.setApplicationNightMode` com qualificador `notnight`; (b) biblioteca `core-splashscreen`; (c) `setSplashScreenTheme` da plataforma com o manifest no tema escuro e o primeiro frame segurado por `OnPreDrawListener`.
- **Escolha:** (c). No Android 8 a 11 o flash fica como pendência.
- **Motivo:** (a) foi testada e gerou uma splash branca de ~1 s na primeira abertura com o sistema claro. (b) é dependência desnecessária. No 8 a 11 não existe API de splash persistente. A pendência foi decisão do Tiago.
- **Link:** [PR #30](https://github.com/Xtiago87/tanko-reader/pull/30), commit `d62f0a1`.

## D-022 — Seletor de Tema: linha com chevron e diálogo M3; textos sem mockup aprovados provisoriamente

- **Fase:** 2
- **Contexto:** o mockup 11 mostra Tema como uma linha com chevron, mas não desenha o que abre ao tocar. A primeira versão usou um `SegmentedButton`, e o Revisor pediu para não inventar visual.
- **Opções:** (a) `SegmentedButton`; (b) linha do mockup abrindo o componente "Diálogo" do design-tokens §6.
- **Escolha:** (b), com 328 dp de largura em qualquer janela (`usePlatformDefaultWidth = false`). Os textos de estado vazio ("Nenhuma pasta adicionada", "Nenhuma busca ainda") e os textos provisórios das telas placeholder ficam como estão.
- **Motivo:** segue o mockup e o componente já desenhado. Os textos sem mockup foram aprovados pelo Tiago "por enquanto", com conferência do QA visual.
- **Link:** [PR #30](https://github.com/Xtiago87/tanko-reader/pull/30), commits `7cc8123` e `ce1d2d4`.

## D-023 — Texto neutro para "Cor do sistema no destaque"

- **Fase:** 2
- **Contexto:** o texto aprovado no mockup 11 ("…O fundo continua preto.") é falso no tema claro, onde o fundo é branco. O QA visual marcou como decisão de produto.
- **Opções:** (a) texto neutro; (b) texto que varia com o tema.
- **Escolha:** (a): "Só a cor de destaque muda; o fundo do tema continua o mesmo." Aplicado no app e nos mockups 11 e 13b, a única edição em `docs/design/` na fase.
- **Motivo:** o texto antigo ("o fundo continua preto") ficava errado no tema claro; o novo vale para os dois temas. Aprovado pelo Tiago; o motivo foi informado para o diário (PR #31).
- **Link:** [PR #30](https://github.com/Xtiago87/tanko-reader/pull/30), commit `7c3780e`, 1ª rodada do QA visual.

## D-024 — Navigation rail próprio no medium e no expanded, por tela

- **Fase:** 2
- **Contexto:** o QA visual mostrou que o tablet em pé (800 dp, medium) usava o layout de celular, enquanto os mockups 02a/13a e o design-tokens §3 pedem rail de 80 dp.
- **Opções:** rail só no medium ou também no expanded; `NavigationRail` do M3 ou rail próprio; rail numa casca única fora do NavHost ou em cada tela.
- **Escolha:** rail no medium e no expanded (no expanded, com os 2 painéis), decidido por `WIDTH_DP_MEDIUM_LOWER_BOUND`. Rail próprio, igual ao `.rail` do `amoled.css`. Em cada tela: Biblioteca, Configurações e Pastas. Configurações e Pastas ficam numa coluna centralizada de ~640 dp.
- **Motivo:** o 02b também põe o rail no expanded. O componente M3 brigaria com o visual do mockup (logo "T.", pílula 56×32). Com o rail por tela, as telas sem mockup de tablet (Agrupador, Série, Leitor) não ganham rail por acidente.
- **Link:** [PR #30](https://github.com/Xtiago87/tanko-reader/pull/30), commit `5df1363`.

## D-025 — Commits com o e-mail noreply do GitHub

- **Fase:** 2
- **Contexto:** o Revisor notou que os commits usavam um e-mail corporativo num repositório público. Todos os commits anteriores das branches tinham o mesmo e-mail.
- **Opções:** (a) manter; (b) reescrever só a branch do PR para o noreply; (c) reescrever também a `main`.
- **Escolha:** (b), com `git rebase --exec "git commit --amend --no-edit --reset-author"` e force-push só da `feat/8-projeto-base`. A `main` **não** será reescrita. Daqui para frente, os commits usam o noreply, e as branches antigas já mergeadas podem ser apagadas.
- **Motivo:** não expor o e-mail de trabalho daqui para frente. Reescrever a `main` não tiraria o e-mail dos commits guardados nos PRs antigos; só recriando o repositório, o que não vale o trabalho. É um e-mail de trabalho que já aparece em assinaturas e documentos. O commit `8568a31` continua com ele. Decisão e motivo informados para o diário (PR #31).
- **Cuidado:** `design/5-b-papel` e `design/6-c-material-you` não foram mergeadas e guardam os prints das direções B e C citados em [fase-1-design.md](fase-1-design.md). Apagá-las quebra esses links.
- **Link:** [PR #30](https://github.com/Xtiago87/tanko-reader/pull/30), 1ª e 2ª rodadas do Revisor.
