# Fase 4 — contratos entre as tarefas

Mapa de quem é dono de quê na Fase 4, para os worktrees #12, #13, #14 e #15 não se pisarem.
Regra geral: **cada arquivo tem um dono**. Quem não é dono só usa (chama, importa); se precisar mudar uma assinatura compartilhada, combina antes com o dono (comentário na issue dele).

## Camada de domínio (`domain/`)

| Arquivo | Dono | Usam |
|---|---|---|
| `domain/model/*` (modelos) | contratos (mudança = combinar com todos) | todos |
| `domain/progress/SeriesProgress.kt` (regra de progresso da série, já implementada e testada) | contratos | #12 (monta os resumos), #13 (mostra), #14 (grava o progresso) |
| `domain/repository/LibraryRepositories.kt`: `LibraryRepository`, `LibraryRootsRepository`, `LibraryScanner`, `CoverRepository` | **#12** | #13, #15 |
| `domain/repository/ReaderRepository.kt` | **#14** | — |
| `domain/repository/ReadingSettingsRepository.kt` | **#15** | #13 (chips da série via `SeriesUiState.Ready.settings`, chip de direção da pasta), #14 |

`SeriesDetail` (de `LibraryRepository.observeSeries`) traz só dados da biblioteca: capítulos, progresso, caminho. As configurações de leitura da série vêm à parte de `ReadingSettingsRepository.observeSeriesSettings` (#15); a tela da série (#13) junta as duas no ViewModel, em `SeriesUiState.Ready.settings`. Assim o #12 não depende do #15.

## Implementações e injeção

- `data/placeholder/PlaceholderRepositories.kt`: implementações vazias (biblioteca vazia, escritas sem efeito) para cada branch compilar e rodar sozinha. Cada dono troca a sua e apaga a classe correspondente; o último a entrar apaga o arquivo.
- Um módulo Hilt por dono: `di/LibraryModule.kt` (#12), `di/ReaderModule.kt` (#14), `di/ReadingSettingsModule.kt` (#15).
- **Banco (Room):** só o #12 muda o schema. A versão 2 (criada nos contratos, `AutoMigration(1 → 2)`) inclui três colunas: `document.added_at` (selo "NOVO"), `folder.added_at` (ordenação "Adicionados recentemente") e `library_root.series_sort` (ordenação salva por seção). **O #12 continua na v2 enquanto ela não estiver na main:** se precisar de mais colunas, acrescenta na própria v2 e regenera `app/schemas/.../2.json`, sem criar v3. **Depois do merge, mudança de schema vira nova versão** (v3, v4...) com migração automática do Room (`AutoMigration(from = N, to = N + 1)`) e o JSON da nova versão em `app/schemas/`. **Nunca alterar uma versão que já está na main.** Quem precisar de coluna nova pede ao #12. Queries novas nos DAOs: cada um pode adicionar, de preferência perto do fim do arquivo e em commit separado (ver "Arquivos sem dono").

## UI

| Arquivo | Dono | Observação |
|---|---|---|
| `ui/library/*`, `ui/group/*`, `ui/series/*`, `ui/onboarding/*` | **#13** | UiStates em `*UiState.kt` |
| `ui/folders/*` (`LibraryFoldersScreen` e `LibraryFoldersPane`) | **#13** | `LibraryFoldersPane(modifier)` é embutido pelo #15 no painel de detalhe das Configurações no expanded (13b) |
| `ui/components/NavigationRail.kt` (itens de seção no rail) | **#13** | parâmetros `sections`/`selectedSectionId`/`onOpenSection` já existem; o #15 só passa as seções |
| `ui/reader/*`, `ui/debug/*` (mover para `src/debug`) | **#14** | `LibraryScreen` mantém o parâmetro `onOpenRendererDebug`; o #14 só muda de onde a NavHost tira a entrada |
| `ui/settings/*` | **#15** | |
| `ui/readingsettings/ReadingSettingsSheet.kt` (bottom sheet "Leitura", mockup 07) | **#15** | `ReadingSettingsSheet(seriesFolderId, onDismiss)`, aberto pelo leitor (#14) e pela série (#13) |
| `ui/navigation/*` | contratos | callbacks finais; as telas leem seus argumentos (`Route.Library.rootId`, `folderId`, `documentId`) do `SavedStateHandle` |

## Arquivos sem dono

Arquivos que não aparecem nas tabelas acima não têm dono na Fase 4. Eles **só mudam com combinação prévia num comentário na issue #16** (quem precisa explica o que vai mudar e por quê; o coordenador confirma antes):

- `ui/components/*`, exceto `NavigationRail.kt` (dono #13);
- `ui/theme/*`;
- `data/prefs/*` (DataStore);
- os DAOs (`data/db/dao/*`) — a exceção é acrescentar uma query nova, como descrito em "Banco (Room)";
- `AndroidManifest.xml`;
- arquivos do Gradle (`build.gradle.kts`, `app/build.gradle.kts`, `settings.gradle.kts`, `gradle/libs.versions.toml`, `gradle.properties`);
- `MainActivity.kt`.

## Textos

Strings novas vão no arquivo da tarefa: `values/strings_scanner.xml` (#12), `strings_library.xml` (#13), `strings_reader.xml` (#14), `strings_settings.xml` (#15). As strings `debug_*` vão para `src/debug/res` (#14).

## Decisões de produto (confirmadas pelo Tiago em 16/12, na revisão do PR #35)

Não estavam no AGENTS.md nem no design. Valem para todas as tarefas da Fase 4.

1. **Progresso da série:** "lidos" conta os capítulos concluídos **e** o que está em leitura ("47 de 52 lidos" com o Cap 47 aberto, mockups 02b e 03). Um capítulo está concluído quando a última página foi alcançada. A barra e a % seguem a decisão 10. Implementado em `domain/progress/SeriesProgress.kt`.
2. **"Continuar":** retoma o capítulo salvo por último, na página salva. Se ele já foi terminado, vai para o próximo não lido depois dele; se não houver, para o primeiro não lido desde o início. Nunca aberta: primeiro capítulo, página 1. Série toda lida: sem "Continuar". Implementado em `SeriesProgress`.
3. **Selo "NOVO":** a série tem um arquivo achado por um **rescan** (não pela primeira varredura da pasta) depois da última vez que foi lida (`document.added_at > 0` e mais novo que o último progresso salvo). **Série nunca lida** (sem nenhum progresso): basta um arquivo achado num rescan para ganhar o selo, como "Lâmina Azul" (0/24) no mockup 01. Uma pasta recém-adicionada não aparece toda como "NOVO". Implementação: #12.
4. **"Cap" × "Vol"** (`ChapterUnit`): VOLUME quando a maioria dos nomes de arquivo da série começa com "vol" (sem diferenciar maiúsculas e acentos); senão, CHAPTER. Só afeta os textos, nunca a direção. Implementação: #12; textos: #13.
5. **Ordem dos capítulos** ("Crescente" / decrescente): só na tela, não é salva (`SeriesUiState.chapterOrder`). #13.
6. **Ordenação das séries** (menu "A–Z" dos mockups 01, 02a, 02b): três opções, e a escolha é **salva por seção** (`LibrarySection.seriesSort`, coluna `library_root.series_sort`, gravada por `LibraryRepository.setSeriesSort`). Vale para os itens do topo da seção (séries e agrupadores).
   - **"A–Z"** (padrão, `NAME`): ordem natural, sem diferenciar maiúsculas e acentos (AGENTS.md §4.6).
   - **"Lidos recentemente"** (`RECENTLY_READ`): último progresso salvo primeiro; as nunca lidas vão para o fim, em A–Z. Um agrupador vale pela série lida mais recentemente dentro dele.
   - **"Adicionados recentemente"** (`RECENTLY_ADDED`): pela data em que a pasta foi achada pela primeira vez numa varredura (`folder.added_at`, data real também na primeira varredura), mais nova primeiro; empates em A–Z.
   - Gravação e ordenação: #12; menu: #13. Os textos das opções vão em `strings_library.xml`.
7. **Pastas com PDFs soltos** (decidida pelo Tiago em 16/12, no passo 2, a partir de pergunta do #12). Completa as regras 2 e 3 do AGENTS.md §4:
   - **Pasta só com PDFs, inclusive a raiz**, vira uma série com o nome da própria pasta. Ex.: a raiz "Lâmina do Vento" é a série "Lâmina do Vento" (a seção Lâmina do Vento tem só essa série).
   - **Pasta com subpastas e PDFs soltos juntos** (agrupador ou raiz): os PDFs soltos viram uma série chamada **"Avulsos"**, mostrada **por último** dentro daquele agrupador ou seção, em qualquer ordenação. Ex.: `Capitã Aurora/` com `Arco 1/` e `Especial.pdf` vira o agrupador Capitã Aurora com as séries "Arco 1" e "Avulsos"; `Mangá/` com `oneshot.pdf` ganha a série "Avulsos" no fim da seção Mangá.
   - Implementação: #12 (classificação, posição no fim, nome "Avulsos" vindo de `strings_scanner.xml`). A série "Avulsos" é uma série comum para as telas (#13) e o leitor (#14): progresso, "Continuar", capa e configurações por série funcionam igual.
8. **"Procurar arquivos novos" durante a varredura** (decidida pelo Tiago em 16/12, a partir de pergunta do #15 no PR #37): enquanto a varredura roda (`LibraryScanner.state` é `Scanning`), o subtítulo da linha vira **"Procurando arquivos…"**, com um indicador de progresso pequeno ao lado; ao terminar, volta a mostrar quando foi a última varredura. Implementação: #15 (texto em `strings_settings.xml`).
9. **Ajuste da série igual ao padrão da seção** (confirmada pelo Tiago em 16/12, PR #37): escolher na série o mesmo valor do padrão da seção **remove o ajuste próprio**, e a série volta a seguir a seção (se o padrão da seção mudar depois, ela acompanha). "Restaurar" só fica ativo quando há ajuste próprio. Implementação: #15.
10. **Barra e % da série só chegam a 100% com tudo concluído** (decidida pelo Tiago em 18/12, issue #43, a partir do QA do PR #37). A contagem "N de N lidos" continua como na decisão 1 e nos mockups 03 e 02b: conta o capítulo em leitura. A **barra**, a **%** e o estado **"concluída"** só chegam a 100% quando todos os capítulos estão concluídos.
    - Fórmula: cada capítulo concluído vale 1, o capítulo em leitura vale a fração lida (página atual ÷ total de páginas) e o não lido vale 0. A soma é dividida pelo total de capítulos. Ex.: Cap 01 e Cap 02 lidos e Cap 03 na pág. 2 de 5 dão "3 de 3 lidos · 80%". No mockup 03, "47 de 52 lidos" com o Cap 47 na pág. 12 de 38 daria 89% (o mockup mostra 90%).
    - Agrupador: a barra de cada série pesa pelo número de capítulos dela.
    - % exibida: arredondada para baixo e no máximo 99% enquanto houver capítulo não concluído (99,6% aparece como 99%). 100% só com todos concluídos. A regra é uma só para série, agrupador e biblioteca: `SeriesProgress.percent` (revisão do PR #44).
    - Motivo: com a regra antiga (barra = lidos ÷ total), uma série com o último capítulo pela metade mostrava 100%, como se tivesse terminado.
    - Implementação: `domain/progress/SeriesProgress.kt` (série) e `data/library/LibraryIndex.kt` (agrupador).

11. **PDF renomeado na mesma pasta** (issue #66; duplicados decididos pelo Tiago em 24/12): mantém página, "lido" e "continuar lendo" quando o tamanho e a impressão digital do conteúdo (`document.fingerprint`) são iguais aos do arquivo que sumiu.
    - **Cópias idênticas** que não dá para distinguir são emparelhadas pela ordem natural dos nomes: a 1ª antiga vira a 1ª nova. O que sobrar é tratado como novo ou apagado.
    - Renomeado **e** editado: é um arquivo novo, e o progresso antigo é descartado como em uma exclusão.
    - Arquivo que não pôde ser lido fica marcado (`document.fingerprint_failed`) e só é tentado de novo quando o tamanho ou a data mudar. Até lá, a renomeação dele não é reconhecida.
    - Limite: dois PDFs de mesmo tamanho **e** mesma data que trocam de nome entre si não são percebidos, porque a varredura não relê arquivos sem mudança aparente.
    - Implementação: `data/library/RenameMatcher.kt`.
12. **Pastas e arquivos movidos** (issue #83; cópias decididas pelo Tiago em 26/12): vale a mesma prova da decisão 11, tamanho e impressão digital. Só se compara o que **sumiu** com o que **apareceu** na mesma varredura. Na dúvida, começa do zero: é pior dar o progresso ao arquivo errado do que perdê-lo.
    - **Nome reutilizado:** antes de tratar um arquivo como edição do que tinha aquele nome, vale ver se o conteúdo antigo apareceu em outro lugar. Se apareceu, o que está ali agora não herda nada, e o antigo segue para o lugar novo. É o caso de inserir um arco ou capítulo no começo e renumerar os outros. Vale também na própria pasta (decisão 11). Se o conteúdo antigo não apareceu, é edição ou troca de versão, e o progresso fica com o nome.
    - **Conteúdo com duas origens ou dois destinos possíveis:** ninguém herda. Duas pastas que perderam o mesmo conteúdo contam como duas origens; duas que ganharam, como dois destinos. Vale para série, arquivo solto e também para o arquivo renomeado na própria pasta (decisão 11) quando uma cópia dele aparece em outra na mesma varredura.
    - **Série em outra pasta** (ela ou um agrupador foi renomeado ou movido): mantém o progresso de cada capítulo, o "continuar lendo" e as configurações próprias quando mais da metade dos arquivos dela está na pasta nova e eles são mais da metade dessa pasta. Só contam conteúdos que estavam em uma única série e agora estão em uma única pasta, e a pasta antiga conta como lugar: se sobrou nela algo que só essa série tinha, ou se sobrou qualquer arquivo e nada novo chegou, a série não saiu. Um arquivo que ficou no lugar nunca perde o progresso só porque os outros saíram. Outra coisa ocupar o lugar antigo não impede. A pasta nova não pode ser de outra série que continua lá.
    - **Mesma pasta:** vale a decisão 11, menos para arquivos repetidos quando há mais prova de que a pasta virou outra série do que de que é a mesma.
    - **Um arquivo em outra série:** leva só o próprio progresso, e apenas se o conteúdo estava em um único arquivo e está em um único arquivo, em todas as raízes. As configurações da série de destino não mudam, a não ser que não tenha sobrado nenhum arquivo dela: aí a pasta conta como série nova.
    - **Limites:** série renomeada enquanto uma cópia idêntica fica no lugar começa do zero. Quem guarda uma cópia do arquivo antigo na mesma varredura em que troca o original por uma versão nova vê o progresso ir com a cópia: no disco, é igual a renomear e pôr outro no lugar.
    - **Entre duas pastas raiz:** igual, quando as duas são lidas na mesma varredura (ao abrir o app, ao voltar para ele ou em "Procurar arquivos novos"). Toda varredura lista todas as raízes antes, compara como uma biblioteca só e grava tudo junto; o pedido de uma raiz só muda qual delas a tela mostra como "lendo". A que não pôde ser aberta fica de fora, como está.
    - **Listagem incompleta** (o provedor avisa que ainda está carregando ou que houve erro, ou uma pasta de uma raiz acessível falhou): a raiz não perde arquivos que faltarem na lista; se faltar algo que a biblioteca tem, ou se uma pasta falhou, fica como está. E, na varredura inteira, nada passa de uma pasta para outra: só vale a decisão 11. O que foi movido entre pastas nessa hora começa do zero, inclusive dois arquivos que trocaram de lugar entre si.
    - Implementação: `data/library/RenameMatcher.kt` e `RoomLibraryScanner.scanRoots`.

13. **Capítulo aberto durante a varredura** ([#108](https://github.com/Xtiago87/tanko-reader/issues/108), 27/12). Se tamanho e data conferem com a biblioteca, o capítulo abre na hora. Caso contrário, o leitor espera até 10 segundos pela varredura e consulta a biblioteca de novo. Se o arquivo estiver disponível, mas ainda sem confirmação, a leitura pode começar. A página só é salva depois da confirmação, para não gravar no capítulo errado. Se o arquivo sumiu e não há varredura prevista, o erro aparece na hora.

## Ordem de merge sugerida

#12 → #13 → #14 → #15. Se um PR ficar em conflito depois do merge de outro, o dono faz rebase na main.
