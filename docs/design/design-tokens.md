# Design tokens — TankoReader (tema AMOLED)

> **Fonte única do tema.** Design aprovado na Fase 1 (direção "AMOLED", escolhida na issue #7).
> O tema Compose (Fase 2 em diante) sai **só** deste arquivo. Se algo aqui mudar, atualize também `assets/amoled.css` e os mockups.
> Mockups: [`index.html`](index.html). Os valores do CSS dos mockups ([`assets/amoled.css`](assets/amoled.css)) espelham este arquivo; em caso de divergência, **vale este arquivo**.
> Unidades: `1px` no CSS = `1.dp` (ou `1.sp` para texto) no Compose.

## Princípios

1. **Preto puro (#000000)** em tudo que é fundo no tema escuro: economiza bateria no AMOLED e some com as bordas da tela.
2. **A cor vem do conteúdo.** Toda a UI é em escala de cinza; capas e páginas são o único elemento colorido.
3. **Um só acento** ("brasa", `tertiary`) para progresso, item em andamento e controle ativo. Nunca em superfícies grandes.
4. **Botão principal branco sobre preto** (`primary` = quase branco). O contraste fica com o branco e o acento fica com o progresso.
5. **Sem sombras.** Profundidade só por tons de superfície (`surfaceContainer*`). `surfaceTint` transparente.
6. **O leitor é sempre preto**, inclusive no tema claro. O tema claro só vale para biblioteca, onboarding e ajustes.

---

## 1. Cores → `ColorScheme` do Material 3

O mapeamento usa os nomes de papel do `androidx.compose.material3.ColorScheme`. Valores sem alfa, salvo indicação.

| Papel M3 | Escuro (padrão) | Claro | Uso nos mockups |
|---|---|---|---|
| `primary` | `#F2F2F2` | `#0A0A0A` | Botão principal ("Continuar", "Abrir biblioteca") |
| `onPrimary` | `#000000` | `#FFFFFF` | Texto do botão principal |
| `primaryContainer` | `#262626` | `#E0E0E0` | — (reserva) |
| `onPrimaryContainer` | `#F2F2F2` | `#0A0A0A` | — |
| `secondary` | `#9A9A9A` | `#5E5E5E` | Ícones secundários |
| `onSecondary` | `#000000` | `#FFFFFF` | — |
| `secondaryContainer` | `#1E1E1E` | `#E8E8E8` | Pílula do item ativo no rail, botão tonal |
| `onSecondaryContainer` | `#F2F2F2` | `#0A0A0A` | — |
| `tertiary` | `#FF6B3D` | `#C2410C` | **Acento**: barras de progresso, anel "lendo", aba ativa, switch ligado |
| `onTertiary` | `#000000` | `#FFFFFF` | Selo "NOVO", polegar do switch |
| `tertiaryContainer` | `#3A1A10` | `#FBE3D8` | — (reserva p/ destaque suave) |
| `onTertiaryContainer` | `#FFDBCF` | `#4A1604` | — |
| `error` | `#FF5A5F` | `#C62828` | Ícone do estado de erro |
| `onError` | `#000000` | `#FFFFFF` | — |
| `errorContainer` | `#2A0E10` | `#FDECEC` | Fundo do ícone de erro |
| `onErrorContainer` | `#FFDAD6` | `#5F1010` | — |
| `background` | `#000000` | `#FFFFFF` | Fundo de todas as telas |
| `onBackground` | `#F2F2F2` | `#0A0A0A` | Texto principal |
| `surface` | `#000000` | `#FFFFFF` | Igual ao background |
| `onSurface` | `#F2F2F2` | `#0A0A0A` | Texto principal |
| `surfaceVariant` | `#1E1E1E` | `#E8E8E8` | — |
| `onSurfaceVariant` | `#9A9A9A` | `#5E5E5E` | Texto secundário (meta, legendas) |
| `surfaceTint` | `Transparent` | `Transparent` | Desliga o tint de elevação |
| `outline` | `#2E2E2E` | `#D0D0D0` | Chips, botão outline, contorno do switch desligado |
| `outlineVariant` | `#1C1C1C` | `#EAEAEA` | Divisores |
| `scrim` | `#000000` (72%) | `#000000` (40%) | Fundo atrás do bottom sheet |
| `inverseSurface` | `#F2F2F2` | `#1E1E1E` | Balão do slider ("12"), snackbar |
| `inverseOnSurface` | `#0A0A0A` | `#F2F2F2` | — |
| `inversePrimary` | `#0A0A0A` | `#F2F2F2` | — |
| `surfaceDim` | `#000000` | `#E0E0E0` | — |
| `surfaceBright` | `#262626` | `#FFFFFF` | — |
| `surfaceContainerLowest` | `#0A0A0A` | `#FAFAFA` | — |
| `surfaceContainerLow` | `#111111` | `#F4F4F4` | Bottom sheet, cards do onboarding, linha "em andamento" |
| `surfaceContainer` | `#171717` | `#EEEEEE` | Série selecionada no painel de lista (tablet) |
| `surfaceContainerHigh` | `#1E1E1E` | `#E8E8E8` | Rail ativo, botão tonal |
| `surfaceContainerHighest` | `#262626` | `#E0E0E0` | Segmento selecionado, trilho do slider |

### Tokens extras (fora do `ColorScheme`)

Guardar num `data class TankoColors` exposto por `CompositionLocal`.

| Token | Escuro | Claro | Uso |
|---|---|---|---|
| `onSurfaceFaint` | `#767676` | `#767676` | Texto terciário: capítulo **lido**, contadores, aba inativa. 4,6:1 sobre `#000`/`#FFF` |
| `progressTrack` | `#262626` | `#E3E3E3` | Trilho das barras de progresso |
| `progressDone` | `#767676` | `#767676` | Barra de série **concluída** (cinza, não acento) |
| `readerBackground` | `#000000` | `#000000` | Fundo do leitor, nos dois temas |
| `readerScrim` | `#000000` a 92–94% | igual | Gradiente atrás dos controles do leitor |
| `coverStroke` | `#FFFFFF` a 6% | `#000000` a 6% | Fio interno de 1dp na capa, para capa escura não sumir no preto |
| `inverseAccent` | `#C2410C` | `#FF6B3D` | Ação do snackbar (texto sobre `inverseSurface`). É o `tertiary` do tema **oposto**: 5,1:1 sobre `#F2F2F2` e 6,0:1 sobre `#1E1E1E`. Com "Cor do sistema no destaque" ligada, vira o `tertiary` do esquema dinâmico oposto (ver abaixo) |

### Contraste (WCAG)

| Par | Razão |
|---|---|
| `onSurface` #F2F2F2 / #000 | 18,8:1 |
| `onSurfaceVariant` #9A9A9A / #000 | 7,5:1 |
| `onSurfaceFaint` #767676 / #000 | 4,6:1 (AA) |
| `tertiary` #FF6B3D / #000 | 7,4:1 |
| `tertiary` #C2410C / #FFF | 5,2:1 |
| `onSurfaceFaint` #767676 / `surfaceContainerLow` #111 | 4,2:1: **não** usar `onSurfaceFaint` para texto em cima de superfícies elevadas; usar `onSurfaceVariant` |

### Cor de destaque e cor dinâmica

- O app usa **tema próprio**: os neutros (preto puro e cinzas) são fixos e **o fundo é sempre `#000` no tema escuro**.
- A **cor de destaque é fixa por padrão** ("brasa", `tertiary` acima).
- Em Configurações há a opção **"Cor do sistema no destaque"** (desligada por padrão). Ligada, e só no Android 12+, a cor dinâmica do sistema substitui **apenas** `tertiary`/`onTertiary`/`tertiaryContainer`/`onTertiaryContainer`. Nenhum outro papel vem do esquema dinâmico.
- Abaixo do Android 12 a opção fica oculta.
- `inverseAccent` (ação do snackbar) segue a mesma regra, mas pelo tema oposto, porque o snackbar tem fundo invertido. Com a opção ligada, no tema escuro usa o `tertiary` de `dynamicLightColorScheme(context)`; no tema claro, o `tertiary` de `dynamicDarkColorScheme(context)`. Assim o contraste sobre `inverseSurface` se mantém.

---

## 2. Tipografia → `Typography` do Material 3

Fontes (Google Fonts, licença OFL): **Inter Tight** (títulos) e **Inter** (texto e rótulos).
Como o app é 100% offline e sem Play Services, as fontes vão **embutidas em `res/font/`**. Não usar Downloadable Fonts (`ui-text-google-fonts`), que depende do provedor do Google Play Services.

| Estilo M3 | Fonte | Peso | Tamanho / Altura de linha (sp) | Letter spacing (sp) | Uso |
|---|---|---|---|---|---|
| `displaySmall` | Inter Tight | 600 | 36 / 44 | −0.72 | Título da série no tablet, onboarding |
| `headlineMedium` | Inter Tight | 600 | 28 / 36 | −0.42 | Título da série (celular), agrupador, seção no tablet |
| `headlineSmall` | Inter Tight | 600 | 24 / 32 | −0.24 | Títulos de estado vazio/erro, painel de lista |
| `titleLarge` | Inter Tight | 600 | 22 / 28 | −0.22 | Abas de seção (Mangá/HQ), título do bottom sheet, "continuar lendo" |
| `titleMedium` | Inter | 600 | 16 / 24 | 0 | Título no leitor, nome de arco |
| `titleSmall` | Inter | 600 | 14 / 20 | 0 | Nome da série na lista |
| `bodyLarge` | Inter | 400 | 16 / 24 | 0 | Texto do onboarding |
| `bodyMedium` | Inter | 400 | 14 / 20 | 0 | Texto corrido |
| `bodySmall` | Inter | 400 | 12 / 16 | 0 | Metadados ("47/52", "pág. 12 de 38") |
| `labelLarge` | Inter | 600 | 14 / 20 | 0.14 | Botões |
| `labelMedium` | Inter | 500 | 12 / 16 | 0.24 | Chips, rail, ordenação |
| `labelSmall` | Inter | 500 | 11 / 16 | 0.66 | Ações rápidas do leitor |

Estilos extras:

| Nome | Definição | Uso |
|---|---|---|
| `overline` | Inter 600, 11/16 sp, letter spacing 1.54 sp, **maiúsculas**, cor `onSurfaceVariant` | Rótulos de grupo: "CONTINUAR LENDO", "SÉRIES", "DIREÇÃO" |
| `coverTitle` | Inter Tight 800, 13 sp (22 sp na capa grande), maiúsculas | Só nos placeholders de capa dos mockups; no app a capa é a imagem real |
| `wordmark` | Inter Tight 700, 20 sp, −0.6 sp; "Tanko" em `onSurface` + "Reader" em `onSurfaceFaint` | App bar da biblioteca |

Números em contadores e páginas: `fontFeatureSettings = "tnum"` (algarismos tabulares).

---

## 3. Espaçamento

Grade base de 4 dp.

| Token | dp | Uso típico |
|---|---|---|
| `space1` | 4 | Entre ícone e rótulo |
| `space2` | 8 | Capa ↔ texto no grid, gaps pequenos |
| `space3` | 12 | Gutter horizontal do grid (celular) |
| `space4` | 16 | **Margem lateral (celular)**, padding de linha |
| `space5` | 20 | Gutter vertical do grid |
| `space6` | 24 | Margem lateral do bottom sheet, blocos |
| `space8` | 32 | Entre seções, margem direita no tablet |
| `space12` | 48 | Topo do onboarding |

### Layout por window size class

| Classe | Largura | Estrutura | Grid de séries |
|---|---|---|---|
| Compact | < 600 dp | App bar + abas Mangá/HQ (texto) | 3 colunas, gutter 12, margem 16 |
| Medium | 600–839 dp | Navigation rail (80 dp) + 1 painel | 4 colunas, gutter 20 / 32 vertical |
| Expanded | ≥ 840 dp | Rail + lista de séries (400 dp) + detalhe com capítulos (2 colunas de lista) | — |

O leitor é igual em todas as classes.

---

## 4. Formas → `Shapes` do Material 3

| Token M3 | dp | Uso |
|---|---|---|
| `extraSmall` | 4 | Capas pequenas (lista, mini), selo "NOVO" |
| `small` | 8 | Balão do slider |
| `medium` | 12 | Linha "em andamento", segmented, card de arquivo |
| `large` | 16 | Cards do onboarding, ícone de erro |
| `extraLarge` | 28 | Bottom sheet (só cantos de cima) |
| `full` | 50% | Botões, chips, switch |
| `cover` (extra) | 6 | Capa no grid e no "continuar lendo" |

---

## 5. Elevação

Sem sombra em nenhum componente (`shadowElevation = 0.dp`). Profundidade só por cor de superfície, com `surfaceTint = Transparent` para o Compose não misturar o primário.

| Nível | Superfície | Exemplos |
|---|---|---|
| 0 | `surface` #000 | Telas, leitor |
| 1 | `surfaceContainerLow` #111 | Bottom sheet, cards do onboarding, linha "em andamento" |
| 2 | `surfaceContainer` #171717 | Item selecionado no painel de lista |
| 3 | `surfaceContainerHigh` #1E1E1E | Pílula ativa do rail, botão tonal |
| 4 | `surfaceContainerHighest` #262626 | Segmento selecionado, pílula "Próximo: cap. 48" |

Separação de capas escuras: fio interno de 1 dp (`coverStroke`) em vez de sombra.

---

## 6. Componentes (especificação rápida)

| Componente | Especificação |
|---|---|
| **Capa** | Proporção 2:3, raio 6 dp, `ContentScale.Crop`, fio interno `coverStroke`. Selo opcional no canto superior direito |
| **Barra de progresso** | Linear, 2 dp (3 dp no "continuar lendo"), trilho `progressTrack`, indicador `tertiary`; série concluída = `progressDone`. Fica **logo abaixo da capa**, colada nela |
| **Abas de seção** | Texto `titleLarge`; ativa em `onSurface` + traço de 16×2 dp em `tertiary`; inativa em `onSurfaceFaint`. Contador em sobrescrito `labelMedium` |
| **Linha de capítulo** | 60 dp. Ícone de estado 20 dp à esquerda: **lido** = check `onSurfaceFaint` e texto todo em `onSurfaceFaint`; **não lido** = aro de 10 dp em `onSurfaceVariant`, texto em `onSurface`; **em andamento** = anel de progresso `tertiary` (18 dp, traço ~3 dp), fundo `surfaceContainerLow`, raio 12, altura 64 dp, legenda em `tertiary`, ícone play à direita. Páginas à direita em `bodySmall` |
| **Botão principal** | Pílula de 48 dp (40 dp no compacto), `primary`/`onPrimary`, ícone de 20 dp |
| **Chip informativo** | 28 dp, contorno `outline` de 1 dp, texto `labelMedium` em `onSurfaceVariant` |
| **Controles do leitor** | Topo e base com gradiente `readerScrim` (opaco até ~70% e depois transparente). Topo: voltar, título (`titleMedium`) + capítulo (`bodySmall`), atalho de ajustes. Base: "Pág. X de Y", pílula "Próximo: cap. N" (`surfaceContainerHighest` a 90%, seta em `tertiary` apontando para o lado em que a leitura avança), slider, 4 ações rápidas (direção, encaixe, vertical, orientação) |
| **Slider de página** | Trilho de 4 dp; ativo `tertiary`; polegar barra vertical de 4×28 dp em `onSurface`; balão `inverseSurface` com o número da página. **Em RTL o slider espelha**: página 1 na direita, ativo cresce da direita |
| **Bottom sheet de leitura** | `surfaceContainerLow`, raio 28 em cima, handle 32×4. Grupos com `overline` + segmented (56 dp, ícone + rótulo; selecionado = `surfaceContainerHighest` + ícone `tertiary`): Direção (2), Modo (2), **Encaixe (3: Página inteira · Largura · Altura)**, com uma linha `bodySmall` em `onSurfaceVariant` explicando o modo selecionado. Switch "Travar orientação". Rodapé mostra o padrão da seção + "Restaurar" |
| **Modos de encaixe** | **Página inteira** (padrão): a página cabe toda na tela, sobra em `readerBackground`. **Largura**: preenche a largura; se a página for mais alta que a tela, rola na vertical. **Altura**: preenche a altura, corta as laterais e permite arrastar na horizontal. **Gestos em Largura/Altura:** o arraste move a página primeiro; ao chegar na borda da página, o próximo swipe vira a página. Toque nas bordas da tela sempre vira a página. Ícones: `fit_screen`, `height` girado 90°, `height`. Lembrado por série. Referência: `07b-modos-encaixe.html` |
| **Linha de ajuste** | 72 dp mín., padding 12/16. Ícone 24 dp `onSurfaceVariant`; título `bodyLarge` (16/24) `onSurface`; subtítulo `bodyMedium` (14/20) `onSurfaceVariant`; chevron `onSurfaceFaint` quando abre outra tela; switch à direita quando é liga/desliga. Selecionada (painel de lista no tablet) = `surfaceContainer`, raio 12. Segue o list item do M3 |
| **Card de pasta raiz** | `surfaceContainerLow`, raio 16, padding 12. Da esquerda para a direita: alça `drag_indicator` 24 dp (`onSurfaceFaint`), ícone de pasta 40 dp em `surfaceContainerHigh` raio 12, nome em `titleMedium` (16/24), caminho legível em `bodySmall` (12/16) `onSurfaceFaint` (1 linha com reticências), linha com "N séries" em `labelMedium` `onSurfaceVariant` + **chip de direção**; à direita, botão `close` para remover. Arrastando: fundo `surfaceContainerHighest`, contorno `outline` 1 dp, escala 1,02, alça em `tertiary` (sem sombra). No onboarding o mesmo card aparece sem a alça e sem o caminho |
| **Chip de direção** | 28 dp, `surfaceContainerHigh`, texto `labelMedium` `onSurface`; ícone 16 dp: `tertiary` quando direita → esquerda, `onSurfaceVariant` quando esquerda → direita. Toque alterna |
| **Adicionar pasta** | 56 dp, raio 16, contorno tracejado 1,5 dp `outline`, ícone `create_new_folder` + rótulo `labelLarge` (14/20, 600) |
| **Diálogo** | M3 basic dialog: `surfaceContainerHigh`, raio 28, largura 328 dp, padding 24. Ícone 24 dp centralizado, título `headlineSmall` centralizado, texto `bodyMedium` `onSurfaceVariant`. Ações à direita: texto + botão principal |
| **Snackbar** | `inverseSurface`/`inverseOnSurface`, raio 4, 48 dp, texto `bodyMedium`; ação em `labelLarge` com cor `inverseAccent` |
| **Switch** | M3; ligado = trilho `tertiary` + polegar `onTertiary` |
| **Estados vazio/erro** | Centralizados, ilustração em contorno (sem imagem), `headlineSmall` + `bodyMedium` em `onSurfaceVariant`, 1 ação principal + 1 secundária. Erro no leitor continua em fundo preto. Biblioteca vazia: ação principal abre **Pastas da biblioteca** |

---

## 7. Movimento

Pouco e rápido, para não competir com o conteúdo.

| Ação | Especificação |
|---|---|
| Mostrar/esconder controles do leitor | Fade 150 ms (`FastOutSlowIn`) |
| Troca de página (swipe) | Pager padrão, sem efeito 3D/curl |
| Fim do capítulo → próximo | Página final + cartão preto "Próximo: cap. 48" com fade de 250 ms |
| Bottom sheet | Padrão do M3 `ModalBottomSheet` |

---

## 8. Telas e navegação

| Tela | Arquivo | Acesso |
|---|---|---|
| Biblioteca | `01`, `02a`, `02b`, `10` | Início do app |
| Série / agrupador | `03`, `04` | Toque numa capa |
| Leitor | `05`, `06`, `07`, `07b` | Toque num capítulo / "Continuar" |
| Onboarding | `08` | Primeira abertura |
| Configurações | `11` (celular), `13b` (tablet deitado, painel da esquerda) | Ícone ⚙ da app bar (celular) ou "Ajustes" no rail (tablet) |
| Pastas da biblioteca | `12a`, `12b`, `12c`, `13a`, `13b` | Configurações → Pastas da biblioteca; ação principal do estado "biblioteca vazia" (`09a`) |
| Estados | `09a`, `09b` | — |

Pastas da biblioteca:
- Lista as pastas raiz na **ordem das seções** da biblioteca; arrastar pela alça reordena as abas/itens do rail.
- **Adicionar pasta** abre o seletor do sistema (`ACTION_OPEN_DOCUMENT_TREE`). A pasta nova entra no fim, com direção **esquerda → direita**, inclusive no onboarding. A direção **nunca é deduzida do nome da pasta** ("Mangá" também começa em esquerda → direita); um snackbar oferece "Trocar direção". O chip de direção de cada pasta alterna a qualquer momento.
- **Remover** pede confirmação e deixa claro que **nenhum arquivo é apagado**: a pasta só sai da biblioteca. O **progresso das séries fica guardado** e volta se a pasta for adicionada de novo.
- No compact e no medium é uma tela própria (com voltar); no expanded fica no painel de detalhe, ao lado da lista de configurações.

Configurações (itens aprovados, nesta ordem):
- **Biblioteca:** Pastas da biblioteca · Procurar arquivos novos (rescan manual, mostra a última varredura).
- **Aparência:** Tema (claro / escuro / sistema) · Cor do sistema no destaque (switch, desligado por padrão).
- **Sobre:** versão do app.
