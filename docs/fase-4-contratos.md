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
| `domain/repository/ReadingSettingsRepository.kt` | **#15** | #13 (chips da série, chip de direção da pasta), #14 |

## Implementações e injeção

- `data/placeholder/PlaceholderRepositories.kt`: implementações vazias (biblioteca vazia, escritas sem efeito) para cada branch compilar e rodar sozinha. Cada dono troca a sua e apaga a classe correspondente; o último a entrar apaga o arquivo.
- Um módulo Hilt por dono: `di/LibraryModule.kt` (#12), `di/ReaderModule.kt` (#14), `di/ReadingSettingsModule.kt` (#15).
- **Banco (Room):** só o #12 muda o schema (versão 2 já inclui `document.added_at`, para o selo "NOVO"). Quem precisar de coluna nova pede ao #12. Queries novas nos DAOs: cada um pode adicionar, de preferência perto do fim do arquivo e em commit separado.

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

## Textos

Strings novas vão no arquivo da tarefa: `values/strings_scanner.xml` (#12), `strings_library.xml` (#13), `strings_reader.xml` (#14), `strings_settings.xml` (#15). As strings `debug_*` vão para `src/debug/res` (#14).

## Ordem de merge sugerida

#12 → #13 → #14 → #15. Se um PR ficar em conflito depois do merge de outro, o dono faz rebase na main.
