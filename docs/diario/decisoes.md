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

## D-026 — Motor de renderização: PdfRenderer do sistema

- **Fase:** 3
- **Contexto:** o AGENTS.md §3 deixou o motor para a Fase 3, atrás da interface `PageRenderer`. Dois agentes implementaram um motor cada, em paralelo: PdfRenderer (#9) e PDFium (#10).
- **Opções:** (a) `android.graphics.pdf.PdfRenderer`, do sistema e sem dependência ([PR #32](https://github.com/Xtiago87/tanko-reader/pull/32)); (b) PDFium pela binding `io.legere:pdfiumandroid` 2.0.3 ([PR #33](https://github.com/Xtiago87/tanko-reader/pull/33)). O próprio #33 já tinha descartado as bindings `barteksc` (2018) e `mhiew` (2022) por falta de manutenção.
- **Escolha:** (a). O #33 foi fechado sem merge.
- **Motivo:** nas palavras do Tiago, no tablet real a diferença entre os dois foi imperceptível, então ficou o nativo, que não depende de mantenedor externo, e as otimizações valem para qualquer motor. O fechamento do #33 cita ainda os +18 MB de bibliotecas nativas do PDFium. A medição posterior no mesmo harness deu empate nos frames perdidos (6,2–6,6% × 6,2–7,0%) e o PdfRenderer à frente no render por página (64,8 × 70,6 ms) e no zoom (55,9 × 63,8 ms). Ela confirmou a decisão, mas veio depois dela. O teste no tablet real (14/12, ~17:40–17:48, um Samsung Galaxy Tab S10 FE, APKs de debug dos dois PRs, Volume 01) foi subjetivo: lendo e virando páginas com zoom, sem números medidos no aparelho e sem comparar a nitidez de forma específica.
- **Cuidado:** a branch `feat/10-motor-pdfium` guarda os prints do PDFium linkados em [fase-3-motor.md](fase-3-motor.md) e não será apagada, pela mesma regra de `design/5-b-papel` e `design/6-c-material-you`.
- **Link:** [issue #11](https://github.com/Xtiago87/tanko-reader/issues/11) (comentário de fechamento), [PR #33](https://github.com/Xtiago87/tanko-reader/pull/33) (comentário de fechamento), merge em `f499438`.

## D-027 — `PageRenderer` ganha `pageSize` e `renderRegion`; zoom re-renderiza só a região visível

- **Fase:** 3
- **Contexto:** o prompt pedia re-render em alta resolução ao dar zoom. Re-renderizar a página inteira a 2,5× no tablet daria ~90–96 MB por bitmap.
- **Opções:** (a) re-renderizar a página inteira ampliada; (b) renderizar só a região visível, num bitmap do tamanho da tela.
- **Escolha:** (b), nos dois PRs, cada agente por conta própria. A interface ganhou `pageSize(index)` e `renderRegion(...)`. A assinatura do #32 (`PageSize(Int)`, `PageRegion`) ficou; a do #33 (`PageSize(Float)`, `android.graphics.Rect`) não foi copiada.
- **Motivo:** memória limitada ao tamanho da tela em qualquer nível de zoom, com 40–64 ms por tile. Trocar a assinatura seria mudança sem ganho, porque o comportamento é o mesmo. A unificação fica para o #14, se fizer falta.
- **Link:** [PR #32](https://github.com/Xtiago87/tanko-reader/pull/32) ("Atualização de 15/12"), `render/PageRenderer.kt`.

## D-028 — Upload antecipado para a GPU com `prepareToDraw()`, sem `recycle()`

- **Fase:** 3
- **Contexto:** o upload da textura caía no primeiro frame em que a página aparecia, e isso aumentava os frames perdidos e a cauda (P90/P99).
- **Opções:** deixar o upload para o desenho ou chamar `Bitmap.prepareToDraw()` logo depois do render. Para liberar memória: `recycle()` ao sair da janela ou só soltar a referência.
- **Escolha:** `prepareToDraw()` nas páginas da janela e no tile de zoom, com a thread de render em prioridade de background. Os bitmaps fora da janela só perdem a referência (no #33, o `recycle()` vinha 300 ms depois).
- **Motivo:** no #32, P90/P99 caíram de 28,5/73 ms para ~20/36 ms; no #33, os frames perdidos no tablet caíram de ~9,5% para ~6,9%. O `recycle()` imediato arrisca crash se o Compose ainda estiver desenhando o bitmap. O pool de bitmaps (`inBitmap`) ficou como pendência.
- **Link:** [PR #32](https://github.com/Xtiago87/tanko-reader/pull/32), [PR #33](https://github.com/Xtiago87/tanko-reader/pull/33) (commit `dcfa048`).

## D-029 — Teste de jank com `FrameMetrics`, frames reais e linha de base na mesma execução

- **Fase:** 3
- **Contexto:** o prompt pedia um teste instrumentado que vira 50 páginas medindo frames perdidos. O emulador perde frames mesmo sem renderizar nada.
- **Opções:** `JankStats` ou Macrobenchmark (dependência ou módulo novo) × `FrameMetrics` do sistema; relógio de teste do Compose × `ActivityScenario` com frames reais; limite absoluto × comparação com uma linha de base (o mesmo pager, sem PDF) medida na mesma execução.
- **Escolha:** `FrameMetrics`, `ActivityScenario` e linha de base na mesma execução. O teste falha acima de +15 p.p. sobre a linha de base. Em 15/12, a animação passou para o `rememberCoroutineScope()` da composição.
- **Motivo:** sem dependência nova (AGENTS.md §8). O relógio de teste não gera frames reais, e um limite absoluto é instável no emulador. Animar em `AndroidUiDispatcher.Main` somava um frame de latência: até a linha de base perdia ~17%, e com a correção caiu para 6,5–7,9%. O Revisor sugeriu apertar a margem para ~8 p.p., e isso não foi feito.
- **Link:** [PR #32](https://github.com/Xtiago87/tanko-reader/pull/32), commit `00e9d43` (`test(9)`).

## D-030 — Comparar os motores no mesmo harness, emulador e sessão, em sequência

- **Fase:** 3
- **Contexto:** em 14/12, o #32 mostrava ~15% de frames perdidos no tablet e o #33 ~7%. Cada agente usou o seu próprio teste e a sua própria tela de debug, e os dois disputaram o mesmo emulador.
- **Opções:** (a) comparar os números publicados nos PRs; (b) rodar os dois motores no mesmo harness (o do #33), no mesmo emulador e na mesma sessão, em execuções alternadas.
- **Escolha:** (b), feita pelo agente do #32 na rodada de 15/12, com 3 execuções alternadas no `Pixel_Tablet`. O adaptador ficou fora do repositório.
- **Motivo:** com harnesses diferentes, os números não são comparáveis. A diferença vinha do teste e da tela de debug do #32, não do motor. Medir em sequência evita que um motor roube CPU do outro.
- **Link:** [PR #32](https://github.com/Xtiago87/tanko-reader/pull/32) ("Atualização de 15/12"), commit `fe40f76` (`perf(9)`).

## D-031 — Itens da revisão do #32 vão para o leitor completo (#14), não para a tela de debug

- **Fase:** 3
- **Contexto:** o Revisor aprovou o #32 com 4 problemas de robustez não bloqueantes: documento que não fecha, exceções e OOM que derrubam o app, zoom que não zera ao girar e código de debug no APK de release.
- **Opções:** (a) corrigir na tela de debug antes do merge; (b) registrar na issue do leitor completo e corrigir lá.
- **Escolha:** (b). Um comentário na issue #14 traz cada item com arquivo:linha no commit `652df39`, sugestão de correção e teste esperado. Os nits 5 (teste de jank) e 6 (nome dos prints) não foram levados.
- **Motivo:** o Revisor disse que os itens 1 e 2 "devem ir junto para o leitor de verdade, #14", e a tela de debug não é o leitor do produto. Segue a dica da Fase 2: não bloqueante vira issue, não pendência no PR. Decisão do Tiago: ele pediu ao agente do #32 (Claude Code / Opus 5.5) que escrevesse o comentário, publicado com o `gh` da conta dele. Outro motivo além desses: não registrado.
- **Link:** [comentário na issue #14](https://github.com/Xtiago87/tanko-reader/issues/14#issuecomment-7751859167), revisão do [PR #32](https://github.com/Xtiago87/tanko-reader/pull/32).

## D-032 — PDF com direitos autorais fora do repositório; prints com a página coberta; PDF sintético nos testes

- **Fase:** 3
- **Contexto:** a medição real precisava de um mangá de verdade (o "Volume 01.pdf", 197 páginas, 79 MB), que tem direitos autorais, e o repositório é público.
- **Opções:** não registradas além da escolha.
- **Escolha:** o PDF vai só para o emulador, por `adb push`, e nunca entra no repositório. As telas de debug têm uma chave "Cobrir página", e os prints do Volume 01 saem com a página coberta (só nome e métricas aparecem). Os testes instrumentados e os prints de nitidez e RTL usam um PDF sintético gerado com `PdfDocument`.
- **Motivo:** não publicar conteúdo de terceiros. O Revisor conferiu os prints e que não há `.pdf` no `git ls-files`.
- **Link:** [PR #32](https://github.com/Xtiago87/tanko-reader/pull/32), [PR #33](https://github.com/Xtiago87/tanko-reader/pull/33) (commit `c3201f6`).

## D-033 — Contratos e mapa de donos antes dos trabalhadores em paralelo

- **Fase:** 4
- **Contexto:** quatro tarefas (#12 a #15) em worktrees paralelos precisavam das mesmas interfaces, modelos e UiStates, e iam mexer em arquivos comuns (NavHost, strings, DAOs, schema do Room).
- **Opções:** (a) cada trabalhador define o que precisa e resolve no merge; (b) um passo de contratos antes, com só interfaces; (c) contratos com placeholders que compilam e não fazem nada, um módulo Hilt por dono, e um mapa de donos por arquivo.
- **Escolha:** (c), no PR #35. O schema fica só com o #12; arquivos sem dono só mudam depois de combinar na issue #16; depois do merge, mudança de schema vira versão nova com `AutoMigration`.
- **Motivo:** só interfaces não compilariam sem os bindings do Hilt até o merge do dono; stubs com `TODO()` derrubariam o app no QA de um PR que entrasse antes do outro. Na prática, os conflitos do passo 2 foram triviais (ícones copiados byte a byte, queries no fim dos DAOs), e as duas mudanças em código de outro dono (#40 no `LibraryIndex`, #37 no `TankoNavHost`) foram registradas na #16.
- **Link:** [PR #35](https://github.com/Xtiago87/tanko-reader/pull/35), `docs/fase-4-contratos.md`.

## D-034 — Decisões de produto 1 a 6 (progresso, "Continuar", "NOVO", Cap/Vol, ordens)

- **Fase:** 4
- **Contexto:** o AGENTS.md e o design não diziam como contar o progresso da série, o que o "Continuar" retoma, quando aparece o selo "NOVO", quando é "Cap" ou "Vol" e como ordenar.
- **Opções:** propostas pelo coordenador no PR #35.
- **Escolha:** 1 a 5 confirmadas como propostas pelo Tiago em 16/12; a 6 (três ordenações das séries, salva por seção em `library_root.series_sort`) definida por ele. Texto completo em `docs/fase-4-contratos.md`.
- **Motivo:** fixar a regra antes de quatro agentes a implementarem em paralelo. A regra de progresso entrou já testada no #35, porque o #12 e o #14 dependiam dela.
- **Link:** [PR #35](https://github.com/Xtiago87/tanko-reader/pull/35), decisões 1–6 de `docs/fase-4-contratos.md`.

## D-035 — PDFs soltos ao lado de subpastas viram a série "Avulsos" (decisão 7)

- **Fase:** 4
- **Contexto:** o trabalhador do #12 parou para perguntar o que fazer com uma pasta que tem subpastas e PDFs juntos, e com PDFs na raiz. As regras 2 e 3 da §4 não cobriam o caso.
- **Opções:** (a) a proposta do #12: série extra com o nome da pasta, no topo da seção; (b) série "Avulsos", sempre por último.
- **Escolha:** (b), decidida pelo Tiago. Pasta só com PDFs, inclusive a raiz, vira série com o próprio nome. A série é marcada pelo fragmento `#avulsos` na URI, sem coluna nova.
- **Motivo:** o nome "Avulsos" e a posição fixa no fim deixam claro que são sobras da pasta, em qualquer ordenação. O fragmento na URI evitou uma migração do Room.
- **Link:** [PR #36](https://github.com/Xtiago87/tanko-reader/pull/36), [PR #38](https://github.com/Xtiago87/tanko-reader/pull/38).

## D-036 — "Procurando arquivos…" durante a varredura e ajuste igual ao padrão remove a sobrescrita (decisões 8 e 9)

- **Fase:** 4
- **Contexto:** o trabalhador do #15 perguntou como mostrar uma varredura em andamento (não estava no design) e o que fazer quando a série escolhe o mesmo valor da seção.
- **Escolha:** (8) o subtítulo vira "Procurando arquivos…" com um indicador pequeno e volta à última varredura ao terminar; (9) escolher o valor da seção remove o ajuste próprio, e "Restaurar" só fica ativo com ajuste próprio.
- **Motivo:** (9) gravar o valor igual prenderia a série, e uma mudança posterior na seção não chegaria nela.
- **Link:** [PR #36](https://github.com/Xtiago87/tanko-reader/pull/36), [PR #37](https://github.com/Xtiago87/tanko-reader/pull/37).

## D-037 — "Largura" só rola na vertical; capítulo concluído reabre na página 1 e continua lido

- **Fase:** 4
- **Contexto:** duas perguntas abertas pelo trabalhador do #14: arrastar para baixo além do fim da página em "Largura" vira a página? Reabrir um capítulo concluído começa onde?
- **Escolha:** em "Largura", o arraste vertical só rola; virar é swipe horizontal ou toque nas bordas, e só o modo vertical passa de página com arraste vertical. Concluído reabre na página 1 e reler não desfaz o "lido". Decisões do Tiago, escritas no AGENTS.md §5.
- **Motivo:** não registrado além da decisão. Gravar a releitura numa coluna nova foi descartado pelo agente para não mudar o schema.
- **Link:** [PR #39](https://github.com/Xtiago87/tanko-reader/pull/39), 3ª rodada.

## D-038 — Trava de orientação sempre em retrato e em toda a tela do leitor

- **Fase:** 4
- **Contexto:** a 1ª versão usava `SCREEN_ORIENTATION_LOCKED` (trava na orientação atual) e só valia no estado `Ready`. O mockup 07 diz "Mantém em pé enquanto lê". O Revisor (Claude) apontou a divergência e a perda da trava na troca de capítulo.
- **Opções:** (a) travar em retrato; (b) mudar o subtítulo do mockup.
- **Escolha:** (a), decidida pelo Tiago: `SCREEN_ORIENTATION_USER_PORTRAIT`, aplicada em carregamento, erro, leitura e troca de capítulo (`OrientationLocks` junta os pedidos dos dois leitores durante a troca).
- **Motivo:** fiel ao mockup aprovado. `USER_PORTRAIT` em vez de `PORTRAIT` para respeitar a rotação automática de 180°.
- **Link:** [PR #39](https://github.com/Xtiago87/tanko-reader/pull/39), 4ª rodada; AGENTS.md §5.

## D-039 — Esconder "Travar orientação" em telas com menor largura ≥ 600 dp

- **Fase:** 4
- **Contexto:** o QA visual do #39 viu a trava sem efeito no tablet. No Android 16+, com targetSdk ≥ 36 e menor largura ≥ 600 dp, o sistema ignora pedidos de orientação (`ignoreOrientationRequest=true`). É o uso principal do app.
- **Opções:** (a) opt-out `PROPERTY_COMPAT_ALLOW_RESTRICTED_RESIZABILITY`; (b) esconder a opção em telas grandes; (c) manter e documentar.
- **Escolha:** (b), decidida pelo Tiago. O leitor não pede trava, a barra mostra 3 ações e a folha "Leitura" esconde o switch. O limite usa a menor largura da **tela** (`maximumWindowMetrics`), para o tablet em split-screen continuar tablet.
- **Motivo:** o opt-out não vale com targetSdk 37; uma opção que não faz nada confunde. No tablet, a rotação fica com o bloqueio do próprio sistema.
- **Link:** [PR #39](https://github.com/Xtiago87/tanko-reader/pull/39), 8ª rodada; [PR #37](https://github.com/Xtiago87/tanko-reader/pull/37); AGENTS.md §5.

## D-040 — Barra e % da série só chegam a 100% com tudo concluído (decisão 10)

- **Fase:** 4
- **Contexto:** o QA do #37 viu "3 de 3 lidos · 100%" com o último capítulo em leitura. A contagem estava certa pela decisão 1; a % seguia lidos ÷ total.
- **Opções:** (1) manter; (2) contar só os concluídos em "lidos"; (3) manter a contagem e mudar só a barra e a %.
- **Escolha:** (3), do Tiago. O capítulo em leitura vale a fração lida. Na revisão do #44, o Codex completou: arredondar para baixo, no máximo 99% enquanto houver capítulo não concluído.
- **Motivo:** uma série com o último capítulo pela metade parecia terminada; 99,6% aparecia como 100%.
- **Link:** [PR #44](https://github.com/Xtiago87/tanko-reader/pull/44), decisão 10 de `docs/fase-4-contratos.md`.

## D-041 — Zoom no modo vertical: área limitada às páginas; cartão "Próximo" só a 1×

- **Fase:** 4
- **Contexto:** o fim do capítulo com zoom no vertical passou por 7 rodadas (3 no #39 e 4 no #44). Cada correção (voltar a 1×, ir ao cartão se ele ocupa ≥ 50%, recuar e compensar na camada, `userMoved`) abria um caso de canto novo, apontado pelo QA ou pelo Codex.
- **Opções:** (a) corrigir o caso do `userMoved` (rolagem antiga a 1× que transformava o duplo toque em avanço); (b) trocar a mecânica por uma regra simples de limite.
- **Escolha:** (b), do Tiago, interrompendo (a) pela metade. Com zoom, a área visível termina no fim da última página e o cartão sai da lista; para seguir, o usuário tira o zoom e rola.
- **Motivo:** a regra elimina a classe de bugs em vez de cada caso, e a implementação tirou código (`cardShare`, `scrollBackOffCard`, `userMoved`). Limite aceito e escrito no AGENTS.md §5: uma página mais baixa que a área ampliada ainda pode mostrar parte preta.
- **Link:** [PR #44](https://github.com/Xtiago87/tanko-reader/pull/44), 5ª rodada, commit `7f1e08e`.

## D-042 — Um agente por vez depois do estouro de créditos; um emulador por vez

- **Fase:** 4
- **Contexto:** o passo 2 rodou quatro trabalhadores em paralelo, mais Revisor e QA. Segundo o Tiago, com 4 agentes juntos o crédito estourou, e ele colocou R$ 20 a mais.
- **Opções:** continuar em paralelo; rodar em fila.
- **Escolha:** rodar um agente por vez, com o orquestrador entregando um passo de cada vez. A economia de créditos só pesa para não rodar muitos agentes juntos, nunca para adiar uma correção. O emulador continua com um usuário só (só o QA, ou o trabalhador quando liberado) e um emulador ligado por vez.
- **Motivo:** custo. O paralelismo fica para quando valer o gasto (duelos, tarefas realmente independentes). Momento exato do estouro: não registrado.
- **Link:** `docs/HANDOFF-ORQUESTRADOR.md` (§1 e §5), `docs/PROMPTS-ORCA.md` ("Regras aprendidas").

## D-043 — Codex (GPT-6) como Revisor do trabalho do Claude

- **Fase:** 4
- **Contexto:** até a Fase 3, o Revisor era o mesmo modelo de quem implementava (Claude Code / Opus 5.5).
- **Escolha:** a partir da 2ª revisão do #39 (16/12), o Revisor passa a ser o Codex CLI / GPT-6, num chat separado, com revisões restritas ao diff desde o último commit revisado e um formato fixo (tabelas de itens anteriores e de risco do diff, bloqueantes numerados, "Para o QA visual"). O QA visual continua com o Claude: o Codex fez um QA (reteste do #37), a saída foi enxuta demais e o QA voltou para o Claude.
- **Motivo:** poupar o limite do Claude, que ficou com o trabalho e o QA (relato do Tiago). No fim do MVP o limite semanal do Claude estava em ~14%, e o `docs/HANDOFF-ORQUESTRADOR.md` foi criado para o Codex assumir a orquestração se preciso. O resultado da troca: no #39, depois de 5 itens do Revisor Claude, o Codex pediu mais 16 em 5 rodadas.
- **Link:** revisões do [PR #39](https://github.com/Xtiago87/tanko-reader/pull/39) e do [PR #44](https://github.com/Xtiago87/tanko-reader/pull/44); `docs/HANDOFF-ORQUESTRADOR.md` §3 e §4.

## D-044 — Ícone e splash: variação A

- **Fase:** 4 (fechamento)
- **Contexto:** o app ainda tinha o ícone do template. A issue #45 pediu 3 variações a partir do logo "T." do rail.
- **Opções:** A (fiel ao rail, "T" claro e ponto brasa sobre preto), B (invertida), C (ponto como pé).
- **Escolha:** A, do Tiago. Splash com `androidx.core:core-splashscreen` 1.2.0, a única dependência nova da fase, justificada no PR.
- **Motivo:** de ter escolhido A: não registrado além de "fiel ao rail". Da dependência: API oficial do AndroidX, leva a splash aos Android 8–11, sem Play Services.
- **Link:** [PR #46](https://github.com/Xtiago87/tanko-reader/pull/46), `docs/design/identidade/`.

## D-045 — Direção de leitura independente do idioma do app

- **Fase:** 4 (fechamento)
- **Contexto:** o QA final viu, com o app em árabe, swipe, slider e seta "Próximo" invertidos: o Compose já espelha em layout RTL e o código invertia de novo pela direção de leitura.
- **Opções:** (a) forçar `LocalLayoutDirection = Ltr` no pager inteiro; (b) compensar só o que precisa (`xor` no `reverseLayout`, slider com layout LTR fixo, gestos em coordenadas de tela).
- **Escolha:** (b), no #49, com testes para as 4 combinações layout × leitura.
- **Motivo:** (a) deixaria o cartão "Próximo" e as páginas com o texto em LTR num idioma RTL. A direção de leitura vem só da configuração de leitura (AGENTS.md §4.8).
- **Link:** [PR #49](https://github.com/Xtiago87/tanko-reader/pull/49), issue [#48](https://github.com/Xtiago87/tanko-reader/issues/48).

## D-046 — Distribuir pelo GitHub Releases, com notas do CHANGELOG e um só APK

- **Fase:** 5 (release)
- **Contexto:** o AGENTS.md §2 permite só APK nas Releases do GitHub. O workflow do kit da Fase 0 publicava o que achasse na pasta de saída.
- **Opções:** (a) anexar o que o Gradle gerar, com notas escritas na hora; (b) notas da seção `## vX.Y.Z` do `CHANGELOG.md` e um único arquivo, `TankoReader-vX.Y.Z.apk`, escolhido pelo nome.
- **Escolha:** (b), no #67. Tag sem notas falha, e a versão do APK precisa bater com a tag. O README explica a instalação direta e pelo Obtainium.
- **Motivo:** o CHANGELOG dá notas para quem lê, e a seleção explícita evita anexar um APK sem assinatura (Registro do #67). Com um arquivo só, o Obtainium não precisa de filtro (revisão do Claude).
- **Link:** [PR #67](https://github.com/Xtiago87/tanko-reader/pull/67), `CHANGELOG.md`.

## D-047 — Certificado oficial fixado em `RELEASE_CERT_SHA256`

- **Fase:** 5 (release)
- **Contexto:** o `apksigner verify` só prova que o APK está assinado, não com qual chave. A revisão do Claude no #67 apontou isso (sugestão 2).
- **Opções:** (a) confiar na validade da assinatura; (b) guardar o SHA-256 do certificado numa variável do repositório e comparar antes de publicar.
- **Escolha:** (b). Sem a variável, o workflow para antes de assinar e mostra o comando do `keytool`. Desde o #68, a comparação ignora espaços, dois-pontos e maiúsculas, e a divergência mostra os dois valores.
- **Motivo:** publicar com uma keystore errada quebraria as atualizações de quem já instalou (o Android recusa atualizar com outra chave). A impressão digital é pública, então fica em variável, não em secret.
- **Link:** [PR #67](https://github.com/Xtiago87/tanko-reader/pull/67) (`43baea8`), [PR #68](https://github.com/Xtiago87/tanko-reader/pull/68).

## D-048 — Tag só da `main`; `Refs #22` em vez de `Closes #22`

- **Fase:** 5 (release)
- **Contexto:** na 1ª versão do #67, uma tag em qualquer branch publicaria a Release, e o `Closes #22` fecharia a issue no merge, antes da tag, dos secrets e da instalação nos aparelhos (sugestões 3 e 4 do Claude).
- **Escolha:** o workflow busca o histórico completo e exige que o commit da tag pertença à `main`. O PR passa a usar `Refs #22`, e a issue é fechada à mão depois da validação.
- **Motivo:** a `main` é protegida e só recebe PR com CI verde (AGENTS.md §8). A Release tem de sair dela. A issue só termina com o app instalado.
- **Link:** [PR #67](https://github.com/Xtiago87/tanko-reader/pull/67) (`43baea8`), `docs/RELEASE.md` §5.

## D-049 — Keystore PKCS12 com uma senha, backup fora do repo, guia para macOS

- **Fase:** 5 (release)
- **Contexto:** o PR #67 apagou os únicos comandos de release que havia no repositório, e um deles (`base64 -w0`) não existe no macOS, onde o dono trabalha.
- **Opções:** (a) deixar os comandos num comentário do `release.yml`; (b) um guia próprio, `docs/RELEASE.md`.
- **Escolha:** (b), validado no macOS com JDK 21. Chave RSA 4096 em PKCS12 (padrão do `keytool`), com uma só senha (`KEY_PASSWORD` = `KEYSTORE_PASSWORD`). Backup do arquivo e da senha em lugares separados, fora do repositório.
- **Motivo:** perder a chave é perder as atualizações compatíveis. Com o PKCS12 padrão do `keytool`, a senha da chave é a do arquivo, por isso os dois secrets têm de ser iguais (revisão do Claude).
- **Link:** [PR #67](https://github.com/Xtiago87/tanko-reader/pull/67) (`dacba4d`), revisão do Claude (sugestão 1).

## D-050 — `KEY_ALIAS` vira variável

- **Fase:** 5 (release)
- **Contexto:** o alias `tanko` estava num secret. O GitHub mascara nos logs qualquer ocorrência do valor de um secret, e o nome do repositório aparecia como `***-reader`. A dica do workflow virava `-keystore ~/***-release.jks -alias ***`.
- **Opções:** (a) manter em secret e conviver com os logs mascarados; (b) passar para `vars.KEY_ALIAS`.
- **Escolha:** (b). A keystore e as senhas continuam em secrets. O `RELEASE.md` manda apagar o secret antigo depois de criar a variável.
- **Motivo:** o alias é público (fica no APK), e mascará-lo só atrapalhava o diagnóstico. Regra que fica: o que é público vai em variável, o que é segredo em secret.
- **Link:** [PR #68](https://github.com/Xtiago87/tanko-reader/pull/68).

## D-051 — Verificação num script testado no CI Linux e modo de teste sem publicar

- **Fase:** 5 (release)
- **Contexto:** a extração do SHA-256 testada no macOS voltava vazia no Ubuntu do runner ("encontrado: \<ausente\>"). Cada tentativa exigia apagar e recriar a tag.
- **Opções:** (a) uma expressão ancorada em `Signer #1`; (b) buscar a linha `certificate SHA-256 digest` em qualquer prefixo, com o `apksigner` executável do Build Tools mais recente, pelo caminho completo.
- **Escolha:** (b), em `scripts/verify-apk.sh`, usado pelo Release e por um passo novo do CI dos PRs, que roda no APK de debug com o certificado de debug. Mais o `workflow_dispatch` com `publicar` (padrão `false`), que assina com a chave oficial, confere e só envia o artefato `TankoReader-release-test`.
- **Motivo:** a expressão ancorada depende do formato do prefixo (Registro do #69). O runner do CI testa no Linux sem expor a chave oficial no PR. O modo de teste tira a tag do ciclo de tentativa e erro.
- **Link:** [PR #69](https://github.com/Xtiago87/tanko-reader/pull/69), runs [50520908262](https://github.com/Xtiago87/tanko-reader/actions/runs/50520908262) (falha) e [50521978248](https://github.com/Xtiago87/tanko-reader/actions/runs/50521978248) (teste verde).

## D-052 — Licença do projeto

Apache-2.0, sem dependências GPL ou incompatíveis ([#87](https://github.com/Xtiago87/tanko-reader/pull/87)). Alternativas: não registradas.

## D-053 — CBZ, CB7 e CBT

Commons Compress e XZ for Java via `PageRenderer`. Com `java.util.zip`, abrir o CBZ por `ZipFile` exigiria cópia ([#92](https://github.com/Xtiago87/tanko-reader/pull/92)).

## D-054 — CBR somente para leitura

O dono aceitou a licença UnRAR do junrar só para leitura, nunca para compactar ([#87](https://github.com/Xtiago87/tanko-reader/pull/87), [#96](https://github.com/Xtiago87/tanko-reader/pull/96)). libarchive não lê RAR4 sólido ([#72](https://github.com/Xtiago87/tanko-reader/issues/72)).

## D-055 — Dois PRs para quadrinhos

A [#72](https://github.com/Xtiago87/tanko-reader/issues/72) separou a base comum e três formatos ([#92](https://github.com/Xtiago87/tanko-reader/pull/92)) do suporte específico a RAR ([#96](https://github.com/Xtiago87/tanko-reader/pull/96)). Alternativas: não registradas.

## D-056 — Progresso após renomear

Na mesma pasta, tamanho e hash parcial já calculado identificam o arquivo. Pastas ficam para [#83](https://github.com/Xtiago87/tanko-reader/issues/83). Tamanho e data não bastam e o hash integral custa caro ([#82](https://github.com/Xtiago87/tanko-reader/pull/82)).

## D-057 — EPUB na v0.3.0

Quadrinhos na v0.2.0 e EPUB na v0.3.0 ([#73](https://github.com/Xtiago87/tanko-reader/issues/73), [#87](https://github.com/Xtiago87/tanko-reader/pull/87)). Alternativas: não registradas. O EPUB foi congelado pela [D-066](#d-066--epub-congelado).

## D-058 — Splash no Android 17

Em 25/12/2026, o dono confirmou ao orquestrador, fora do PR, que aceitou o fundo preto no tema claro na primeira abertura após atualizar com o app nos recentes. Trocar o tema do manifest afetaria instalações novas ([#94](https://github.com/Xtiago87/tanko-reader/pull/94)).

## D-059 — Fixtures de CBR

O dono manteve os CBR sintéticos do RAR de avaliação no repo, fora do APK. Gerá-los em Python exigiria escrever um compactador RAR ([#96](https://github.com/Xtiago87/tanko-reader/pull/96)).

## D-060 — Progresso ao renomear ou mover

Decisões D-060 a D-064 do dono em 26/12/2026.

A [#83](https://github.com/Xtiago87/tanko-reader/issues/83) amplia a D-056 e muda a [#66](https://github.com/Xtiago87/tanko-reader/issues/66). O progresso acompanha arquivos e pastas renomeados ou movidos quando a varredura identifica origem e destino sem ambiguidade ([#107](https://github.com/Xtiago87/tanko-reader/pull/107)).

- Copiar uma série mantém a original e inicia a cópia do zero. Renomear a série enquanto uma cópia idêntica fica parada zera a renomeada.
- Renomear e também copiar para outra pasta na mesma varredura deixa dois destinos possíveis. Nenhum herda.
- Editar e criar uma cópia do original com outro nome na mesma varredura leva o progresso para a cópia, que preserva o conteúdo. Se a cópia já existia, o progresso fica no editado.
- Limites aceitos pelo dono incluem perda de progresso se o destino estiver sem acesso e uso das preferências antigas até reabrir o arquivo movido durante a leitura.

## D-061 — Última página com defeito

Chegar à última página conta como leitura concluída mesmo se ela falhar. O [#106](https://github.com/Xtiago87/tanko-reader/pull/106) manteve a regra e cobriu os modos paginado e vertical ([#97](https://github.com/Xtiago87/tanko-reader/issues/97)). Segundo o dono, sem essa regra o capítulo nunca terminaria e a série não chegaria a 100%.

## D-062 — Ordem dos extras

Lista e próximo capítulo seguem Cap 10, Cap 10_extra, Cap 10a, Cap 10.5, Cap 11. A ordem das imagens dentro dos quadrinhos foi preservada para que a página salva continue apontando para a mesma imagem ([#59](https://github.com/Xtiago87/tanko-reader/issues/59), [#100](https://github.com/Xtiago87/tanko-reader/pull/100)).

## D-063 — Nomes no menu lateral

Até duas linhas, depois “…” ([#90](https://github.com/Xtiago87/tanko-reader/issues/90), [#111](https://github.com/Xtiago87/tanko-reader/pull/111)). Para evitar partir palavras, a fonte ampliada pode diminuir até o tamanho de 1,0. Se a palavra ainda não couber, o nome fica em uma linha com “…”.

## D-064 — Prioridade do uso diário

O dono usa celular e tablet Samsung atuais, fonte normal, português, PDF e CBR. Só bloqueiam o PR problemas visíveis nesse uso, quedas do app, perda ou troca de progresso e regressões frente à main. O restante vira sugestão ou issue no Pós-MVP.

As issues [#58](https://github.com/Xtiago87/tanko-reader/issues/58), [#95](https://github.com/Xtiago87/tanko-reader/issues/95) e [#110](https://github.com/Xtiago87/tanko-reader/issues/110) foram para o Pós-MVP. A #110 voltou para a v0.2.1 após nova falha no CI da main e foi corrigida no [#112](https://github.com/Xtiago87/tanko-reader/pull/112).

## D-065 — Capítulo aberto durante a varredura

Para evitar salvar a página no capítulo errado, um arquivo que a biblioteca não reconhece espera a varredura. Se continuar sem confirmação, o leitor permite ler e só salva a página quando confirmar o arquivo. Se o arquivo sumiu e não há varredura prevista, o erro aparece na hora ([#108](https://github.com/Xtiago87/tanko-reader/issues/108)).

## D-066 — EPUB congelado

O dono ainda não tem um EPUB para usar. A [#73](https://github.com/Xtiago87/tanko-reader/issues/73) fica congelada até ele ter um arquivo real para ler e testar.
