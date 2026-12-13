# Design tokens — Direção B · Papel

Tokens da direção **Papel** (editorial, tons quentes, serifa nos títulos, sensação de estante).
Formato pensado para virar `ColorScheme`, `Typography` e `Shapes` do Material 3 em Compose quase 1:1.
A fonte da verdade dos valores nos mockups é `papel.css` (mesmos números). **1 px no mockup = 1 dp.**

---

## 1. Cores

Dois esquemas: **Claro · papel** (padrão) e **Escuro · luz de leitura** (marrom-tinta, nunca preto azulado).
O **leitor** é sempre preto (`#000000`), independente do tema (AGENTS.md §5); os controles dele usam a paleta escura.

### 1.1 Roles do Material 3

| Role M3 | Claro | Escuro | Uso |
|---|---|---|---|
| `primary` | `#A63D2A` | `#E57A5E` | Botão principal, aba ativa, progresso, "lendo" (vermelhão de carimbo) |
| `onPrimary` | `#FFF8F1` | `#2D0E05` | Texto/ícone sobre primary |
| `primaryContainer` | `#F2DACD` | `#4D261B` | Opção selecionada, chip RTL, selo "Lendo" |
| `onPrimaryContainer` | `#4A160B` | `#FFDACD` | Texto sobre primaryContainer |
| `secondary` | `#9A6B1F` | `#DDB067` | Ocre: realces raros (ex.: "novo") |
| `onSecondary` | `#FFFFFF` | `#2E2008` | |
| `secondaryContainer` | `#F0E1C2` | `#45351A` | |
| `onSecondaryContainer` | `#3A2806` | `#F6E0B6` | |
| `tertiary` | `#34506B` | `#A9C2DA` | Tinta azul: HQ / esquerda → direita, agrupadores |
| `onTertiary` | `#FFFFFF` | `#11263A` | |
| `tertiaryContainer` | `#DCE3EA` | `#2A3B4C` | Chip LTR, ícone da pasta HQ |
| `onTertiaryContainer` | `#34506B` | `#DCE8F3` | |
| `background` | `#F3ECDF` | `#17130F` | Fundo de todas as telas (papel) |
| `onBackground` | `#2A231C` | `#EFE6D6` | Texto principal (tinta) |
| `surface` | `#F3ECDF` | `#17130F` | = background (superfícies "planas" de papel) |
| `onSurface` | `#2A231C` | `#EFE6D6` | |
| `surfaceVariant` | `#E9DFCC` | `#26201A` | |
| `onSurfaceVariant` | `#5E5246` | `#C2B5A3` | Texto secundário, ícones de app bar |
| `surfaceContainerLowest` | `#FBF7EF` | `#1F1A15` | Cartões (continuar lendo, arcos, linha selecionada) |
| `surfaceContainerLow` | `#F7F1E5` | `#1B1612` | Caixas informativas (árvore no onboarding) |
| `surfaceContainer` | `#EFE7D8` | `#221C17` | |
| `surfaceContainerHigh` | `#E9DFCC` | `#26201A` | Botão-ícone tonal, prateleira (topo) |
| `surfaceContainerHighest` | `#E1D5BF` | `#2F2820` | Prateleira (base), trilho do switch |
| `outline` | `#A99B86` | `#5E5246` | Bordas de botão outline, switch desligado |
| `outlineVariant` | `#DCD0BC` | `#3A3129` | Fios divisórios, trilho de progresso |
| `error` | `#B3261E` | `#F2B8B5` | |
| `onError` | `#FFFFFF` | `#601410` | |
| `errorContainer` | `#F9DEDA` | `#5C1F1B` | |
| `onErrorContainer` | `#410E0B` | `#F9DEDA` | |
| `inverseSurface` | `#2A231C` | `#EFE6D6` | Snackbar |
| `inverseOnSurface` | `#F3ECDF` | `#2A231C` | |
| `inversePrimary` | `#E57A5E` | `#A63D2A` | |
| `scrim` | `#1C140C` @ 48% | `#000000` @ 62% | Atrás do bottom sheet |

### 1.2 Cores extras (fora do `ColorScheme`)

Colocar num `@Immutable data class PapelColors` exposto por `CompositionLocal`.

| Token | Claro | Escuro | Uso |
|---|---|---|---|
| `inkMuted` | `#8A7D6E` | `#8F8373` | Texto terciário, capítulo lido, eyebrow |
| `shelfTop` / `shelfBottom` | `#E9DFCC` / `#E1D5BF` | `#26201A` / `#2F2820` | Gradiente da prateleira sob cada fileira de capas |
| `shadowTint` | `rgb(74,52,28)` | `rgb(0,0,0)` | Cor das sombras (quente no claro) |
| `paperGrain` | ruído 35% multiply | ruído 18% screen | Textura opcional de papel (ver §6) |

**Leitor (fixo, não muda com tema):**

| Token | Valor | Uso |
|---|---|---|
| `readerBackground` | `#000000` | Fundo do leitor |
| `readerScrimTop` | `#0E0B08` 96% → 0% | Gradiente atrás da barra superior |
| `readerScrimBottom` | `#0E0B08` 0% → 97% | Gradiente atrás do dock inferior |
| `readerCard` | `#2A221B` + borda `#3D332A` | Cartão "Próximo: cap. 48" |
| `readerTrack` / `readerTrackFill` | `#4A3F35` / `#E57A5E` | Slider de página |
| `readerThumb` | `#F2EBDF` | Polegar do slider |
| `readerOnSurface` / `readerMuted` | `#F2EBDF` / `#A89B8A` | Texto dos controles |

### 1.3 Cor dinâmica (Material You)

O AGENTS.md cita cor dinâmica. A identidade desta direção **depende** da paleta de papel, então a recomendação é:
`dynamicColor = false` por padrão, com opção "Usar cores do sistema" nas configurações gerais.
⚠️ Decisão de produto em aberto — ver PR.

### 1.4 Contraste (WCAG, texto normal)

| Par | Claro | Escuro |
|---|---|---|
| onBackground / background | 13,2 : 1 | 14,9 : 1 |
| onSurfaceVariant / background | 6,4 : 1 | 9,2 : 1 |
| inkMuted / background | 3,4 : 1 ¹ | 5,0 : 1 |
| onPrimary / primary | 6,0 : 1 | 6,2 : 1 |
| primary / background (texto "Ver tudo") | 5,4 : 1 | 6,4 : 1 |

¹ Abaixo de 4,5 : 1 no claro: `inkMuted` só em texto ≥ 12sp de apoio (metadados, capítulo lido) — nunca para informação essencial sozinha (o estado "lido" também tem ícone ✓).

---

## 2. Tipografia

Duas famílias, ambas Google Fonts (OFL), **embutidas no APK** (`res/font/`) — nada de downloadable fonts, o app é 100% offline.

- **Fraunces** (variável, eixo `opsz`) — títulos, nomes de série, numerais de capítulo. Serifa "soft" de livro.
- **Source Sans 3** (variável) — texto de interface, metadados, botões.

| Role M3 | Família | Peso | Tamanho / altura | Tracking | Onde |
|---|---|---|---|---|---|
| `displayLarge` | Fraunces | 400 | 56 / 60 | -1.2 | (index / tablet expanded, raro) |
| `displayMedium` | Fraunces | 500 | 48 / 56 | -1.0 | "Estante" no tablet |
| `displaySmall` | Fraunces | 500 | 36 / 44 | -0.5 | "Estante" no celular |
| `headlineLarge` | Fraunces | 400 | 40 / 46 | -0.75 | Onboarding, título do agrupador |
| `headlineMedium` | Fraunces | 500 | 28–34 / 36–40 | -0.5 | Título da série (34 no celular, 44 no tablet) |
| `headlineSmall` | Fraunces | 500 | 24 / 30 | 0 | Cabeçalho de seção ("I. Mangá"), título do sheet |
| `titleLarge` | Fraunces | 500 | 22 / 28 | 0 | "Capítulos", título no cartão continuar |
| `titleMedium` | Source Sans 3 | 600 | 16 / 24 | 0.1 | Item de lista, rótulo de switch (15/20) |
| `titleSmall` | Source Sans 3 | 600 | 14 / 20 | 0.1 | |
| `bodyLarge` | Source Sans 3 | 400 | 16 / 24 | 0 | Texto corrido (onboarding, vazio) |
| `bodyMedium` | Source Sans 3 | 400 | 14 / 20 | 0 | |
| `bodySmall` | Source Sans 3 | 400 | 12 / 16 | 0.2 | Metadados ("47 de 98", "20 págs") |
| `labelLarge` | Source Sans 3 | 600 | 14 / 20 | 0.1 | Botões |
| `labelMedium` | Source Sans 3 | 600 | 12 / 16 | 0.4 | Chips |
| `labelSmall` | Source Sans 3 | 700 | 11 / 16 | **1.6, CAIXA ALTA** | Eyebrow ("CONTINUAR LENDO", "MANGÁ") |

Estilos extras (fora do `Typography`, em `PapelType`):

| Token | Spec | Uso |
|---|---|---|
| `tileTitle` | Fraunces 500, 15/19 | Nome da série sob a capa |
| `chapterNumeral` | Fraunces *itálico* 400, 24/24, `tnum` + `lnum` | Número grande à esquerda da linha do capítulo |
| `sectionNumeral` | Fraunces *itálico* 400, 15, cor `primary` | "I.", "II." antes do nome da seção |
| `italicNote` | Fraunces *itálico* 400, 13–14/18–20, `inkMuted` | Data no masthead, rodapés ("lendo da direita para a esquerda") |
| `tabLabel` | Fraunces 500, 17/20 | Abas Tudo / Mangá / HQ |

Fraunces: usar `opsz` automático (≈ tamanho em pt). No Compose: `FontVariation.Settings(FontVariation.weight(500), FontVariation.Setting("opsz", 36f))`.

---

## 3. Espaçamento

Grade de **4 dp**.

| Token | dp | Uso típico |
|---|---|---|
| `space1` | 4 | Entre ícone e texto em chip pequeno |
| `space2` | 8 | Entre chips, entre botões |
| `space3` | 12 | Gap entre cartões de arco, padding de cartão |
| `space4` | 16 | Gap da imagem para o texto no cartão |
| `space5` | 20 | **Margem lateral no celular** |
| `space6` | 24 | Margem lateral do sheet, onboarding e painel de lista do tablet |
| `space8` | 32 | **Margem lateral no tablet (medium)** |
| `space10` | 40 | |
| `space12` | 48 | Margem do painel de detalhe (expanded) |

Grade de séries:

| Window size class | Colunas | Gap col / linha | Margem |
|---|---|---|---|
| Compact (< 600) | 3 | 14 / 22 | 20 |
| Medium (600–839) | 5 | 18 / 24 | 32 |
| Expanded (≥ 840) | 2 painéis: lista 420 dp fixa \| detalhe flexível | — | 24 \| 48 |

Capas sempre **2 : 3**. Linha de capítulo: altura mínima **60 dp** (58 no tablet), coluna do numeral 44 dp.

---

## 4. Raios (`Shapes`)

| Role M3 | dp | Uso |
|---|---|---|
| `extraSmall` | 4 | Selo "Lendo", tooltip do slider |
| `small` | 8 | Chips |
| `medium` | 12 | Opções do sheet, pastas no onboarding, árvore |
| `large` | 16 | Cartão "continuar lendo", cartões de arco, cartão "Próximo" |
| `extraLarge` | 28 | Topo do bottom sheet |
| `full` | 50% | Botões (pill), botão-ícone, switch |
| **`cover`** (extra) | 3 / 6 / 6 / 3 | Capa: cantos esquerdos menores = lombada |

---

## 5. Elevação e sombras

A direção é "papel sobre papel": pouca elevação tonal, sombras **quentes** e curtas.

| Nível | Tonal (M3) | Sombra (claro) | Uso |
|---|---|---|---|
| 0 | `surface` | — | Fundo, listas |
| 1 | `surfaceContainerLowest` | `0 1 2 shadowTint/10%`, `0 1 3 /8%` | Cartões de arco, pastas |
| 2 | `surfaceContainerLowest` | `0 2 4 /10%`, `0 6 16 -4 /18%` | Cartão "continuar lendo" |
| 3 | `surface` | `0 4 10 /12%`, `0 16 32 -8 /26%` | Bottom sheet |
| **capa** | — | brilho interno 3 dp à esquerda + sombra interna da lombada + `0 8 14 -8 /55%` | Toda capa |

No escuro as sombras usam preto e quase não aparecem; a separação vem do tom (`surfaceContainerLowest` mais claro que `background`).

Em Compose: `Modifier.shadow(elevation, shape, ambientColor = shadowTint, spotColor = shadowTint)` + `tonalElevation = 0.dp` (evita o tingimento roxo padrão).

---

## 6. Componentes-assinatura

| Componente | Spec |
|---|---|
| **Prateleira** | Cada fileira de capas pousa numa faixa de 8 dp com gradiente `shelfTop → shelfBottom`, fio `outlineVariant` no topo e sombra `0 6 10 -6`. Vai de borda a borda (ignora a margem). |
| **Capa empilhada** (agrupador) | Capa do 1º arco + duas "folhas" atrás deslocadas (4,-4) e (8,-8) dp, cor `surfaceContainerLowest`/`Highest` com contorno `outline`. Mais rótulo `folder_copy` + "3 arcos" em `tertiary`. |
| **Lombadas** (agrupador) | Um retângulo de 10 dp por volume, agrupados por arco (cor do arco). Lido = 100%; não lido = 38% opacidade; atual = contorno `primary` 2 dp. |
| **Marca-página** | Fita `primary` 14×26 dp no canto superior do cartão "continuar lendo" (só no 1º item). |
| **Progresso** | Trilho 3 dp (4 dp em destaque), `outlineVariant`; preenchimento `primary`; série concluída = `inkMuted`. |
| **Linha de capítulo** | Lido: tudo em `inkMuted` + ✓. Lendo: fundo `surfaceContainerLowest`, barra `primary` de 3 dp à esquerda, numeral `primary`, mini progresso + selo "LENDO". Não lido: tinta normal + círculo vazado 8 dp. |
| **Slider do leitor** | Em RTL o preenchimento cresce **da direita** e os números ficam "21 … 1"; legenda em itálico "lendo da direita para a esquerda". |
| **Textura de papel** | Ruído fractal 160×160 em `multiply` (35%) no claro e `screen` (18%) no escuro. Opcional: no app pode ser um `ImageBitmap` de ruído em `drawBehind`; se custar performance, remover sem perder a identidade. |

---

## 7. Ícones

**Material Symbols Rounded**, peso 400, preenchimento 0 (1 em estados ativos). Os nomes nos mockups são os mesmos de `Icons.Rounded.*` / Material Symbols:
`search`, `tune`, `sort`, `more_vert`, `arrow_back`, `play_arrow`, `check`, `check_circle`, `format_textdirection_r_to_l`, `format_textdirection_l_to_r`, `height`, `view_day`, `screen_lock_rotation`, `folder`, `folder_copy`, `create_new_folder`, `picture_as_pdf`, `list`, `close`, `restart_alt`, `cloud_off`, `block`, `person_off`.

---

## 8. Movimento (orientação)

| Token | Valor | Uso |
|---|---|---|
| `durationShort` | 150 ms | Mostrar/esconder controles do leitor (fade) |
| `durationMedium` | 300 ms | Bottom sheet, troca de painel |
| `easingStandard` | `FastOutSlowIn` | Geral |
| Virar página | segue o dedo; soltar = spring `dampingRatio 1, stiffness Medium` | Sem efeito de "folha virando" — leitura rápida em primeiro lugar |
| Próximo capítulo | página-cartão "Fim do cap. 47 · Próximo: cap. 48" antes de carregar o próximo | |

---

## 9. Esqueleto Compose (referência)

```kotlin
val PapelLight = lightColorScheme(
    primary = Color(0xFFA63D2A), onPrimary = Color(0xFFFFF8F1),
    primaryContainer = Color(0xFFF2DACD), onPrimaryContainer = Color(0xFF4A160B),
    secondary = Color(0xFF9A6B1F), secondaryContainer = Color(0xFFF0E1C2),
    tertiary = Color(0xFF34506B), tertiaryContainer = Color(0xFFDCE3EA), onTertiaryContainer = Color(0xFF34506B),
    background = Color(0xFFF3ECDF), onBackground = Color(0xFF2A231C),
    surface = Color(0xFFF3ECDF), onSurface = Color(0xFF2A231C),
    surfaceVariant = Color(0xFFE9DFCC), onSurfaceVariant = Color(0xFF5E5246),
    surfaceContainerLowest = Color(0xFFFBF7EF), surfaceContainerLow = Color(0xFFF7F1E5),
    surfaceContainer = Color(0xFFEFE7D8), surfaceContainerHigh = Color(0xFFE9DFCC),
    surfaceContainerHighest = Color(0xFFE1D5BF),
    outline = Color(0xFFA99B86), outlineVariant = Color(0xFFDCD0BC),
)

val PapelDark = darkColorScheme(
    primary = Color(0xFFE57A5E), onPrimary = Color(0xFF2D0E05),
    primaryContainer = Color(0xFF4D261B), onPrimaryContainer = Color(0xFFFFDACD),
    secondary = Color(0xFFDDB067), secondaryContainer = Color(0xFF45351A),
    tertiary = Color(0xFFA9C2DA), tertiaryContainer = Color(0xFF2A3B4C), onTertiaryContainer = Color(0xFFDCE8F3),
    background = Color(0xFF17130F), onBackground = Color(0xFFEFE6D6),
    surface = Color(0xFF17130F), onSurface = Color(0xFFEFE6D6),
    surfaceVariant = Color(0xFF26201A), onSurfaceVariant = Color(0xFFC2B5A3),
    surfaceContainerLowest = Color(0xFF1F1A15), surfaceContainerLow = Color(0xFF1B1612),
    surfaceContainer = Color(0xFF221C17), surfaceContainerHigh = Color(0xFF26201A),
    surfaceContainerHighest = Color(0xFF2F2820),
    outline = Color(0xFF5E5246), outlineVariant = Color(0xFF3A3129),
)

val PapelShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp), small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp), large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(28.dp),
)
val CoverShape = RoundedCornerShape(topStart = 3.dp, bottomStart = 3.dp, topEnd = 6.dp, bottomEnd = 6.dp)
```
