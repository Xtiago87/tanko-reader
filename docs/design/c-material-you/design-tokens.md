# Design tokens — Direção C · Material You

Proposta da Fase 1 (issue #6). Os nomes seguem os papéis do Material 3 para virar
`ColorScheme`, `Typography` e `Shapes` do Compose quase 1:1. Os mesmos valores estão em
[`theme.css`](theme.css) (variáveis CSS `--primary`, `--surface-container-low`, ...).

## 1. Princípio da cor

- **Android 12+ (API 31+):** `dynamicLightColorScheme(context)` / `dynamicDarkColorScheme(context)`.
  A cor vem do papel de parede, que é o coração da direção Material You.
- **Android 8–11 (minSdk 26–30):** esquema estático abaixo, seed **Índigo `#5B63B7`**.
- Tema claro/escuro segue o sistema. Sem toggle próprio no MVP.
- **Leitor e erro de PDF são sempre escuros**: fundo `#000000` e controles com o esquema *dark*
  (dinâmico ou fallback), mesmo com o app no tema claro.
- **Capas e páginas são conteúdo**: nunca recebem tint nem filtro de cor do tema.

## 2. Cores — fallback Índigo

| Papel (Compose `ColorScheme`) | Claro | Escuro |
|---|---|---|
| `primary` | `#4F5BA9` | `#BAC3FF` |
| `onPrimary` | `#FFFFFF` | `#1F2B78` |
| `primaryContainer` | `#DEE0FF` | `#36428F` |
| `onPrimaryContainer` | `#071460` | `#DEE0FF` |
| `secondary` | `#5B5D72` | `#C4C5DD` |
| `onSecondary` | `#FFFFFF` | `#2D2F42` |
| `secondaryContainer` | `#E0E1F9` | `#434659` |
| `onSecondaryContainer` | `#181A2C` | `#E0E1F9` |
| `tertiary` | `#77536D` | `#E6BAD7` |
| `onTertiary` | `#FFFFFF` | `#44263D` |
| `tertiaryContainer` | `#FFD7F1` | `#5D3C55` |
| `onTertiaryContainer` | `#2D1228` | `#FFD7F1` |
| `error` | `#BA1A1A` | `#FFB4AB` |
| `onError` | `#FFFFFF` | `#690005` |
| `errorContainer` | `#FFDAD6` | `#93000A` |
| `onErrorContainer` | `#410002` | `#FFDAD6` |
| `surface` / `background` | `#FBF8FF` | `#131318` |
| `onSurface` / `onBackground` | `#1B1B21` | `#E4E1E9` |
| `surfaceVariant` | `#E3E1EC` | `#46464F` |
| `onSurfaceVariant` | `#46464F` | `#C7C5D0` |
| `outline` | `#767680` | `#90909A` |
| `outlineVariant` | `#C7C5D0` | `#46464F` |
| `surfaceContainerLowest` | `#FFFFFF` | `#0E0E13` |
| `surfaceContainerLow` | `#F5F2FA` | `#1B1B21` |
| `surfaceContainer` | `#EFEDF4` | `#1F1F25` |
| `surfaceContainerHigh` | `#E9E7EF` | `#2A292F` |
| `surfaceContainerHighest` | `#E4E1E9` | `#35343A` |
| `inverseSurface` | `#303036` | `#E4E1E9` |
| `inverseOnSurface` | `#F2EFF7` | `#303036` |
| `inversePrimary` | `#BAC3FF` | `#4F5BA9` |
| `scrim` | `#000000` | `#000000` |

Cores extras (fora do `ColorScheme`, num `TankoColors` via `CompositionLocal`):

| Token | Valor | Uso |
|---|---|---|
| `readerBackground` | `#000000` | fundo do leitor, sempre |
| `readerChrome` | `surfaceContainer` (dark) a 92% | painéis flutuantes do leitor |
| `readerScrimTop` / `readerScrimBottom` | gradiente `#000` 85% → 0% | atrás da barra de título e do slider |

### Onde cada papel aparece

| Elemento | Papel |
|---|---|
| Fundo das telas | `surface` |
| Barra de busca | `surfaceContainerHigh` |
| Card "Continuar lendo" (destaque) | `primaryContainer` / `onPrimaryContainer` + botão `primary` |
| Card "Continuar lendo" (secundário) | `surfaceContainerHigh` |
| Selo de direção (RTL/LTR) | `tertiaryContainer` |
| Capítulo/arco em andamento, item selecionado na lista | `secondaryContainer` |
| Capítulo lido (ícone) | `surfaceContainerHigh` + `onSurfaceVariant` |
| Capítulo não lido (número) | borda `outlineVariant` |
| Painel de detalhe (tablet) | `surfaceContainerLow` |
| Bottom sheet | `surfaceContainerLow` |
| Barra de progresso | indicador `primary`, trilha `secondaryContainer` |
| Erro | `errorContainer` / `onErrorContainer` |

## 3. Tipografia

Fonte: **Roboto Flex** (variável). No app pode ser `FontFamily.Default` (Roboto do sistema; em Samsung,
a fonte do One UI). Roboto Flex só entra como fonte baixável se a comparação visual pedir.
Escala M3 padrão:

| Estilo (`Typography`) | Tamanho / altura | Peso | Tracking | Uso |
|---|---|---|---|---|
| `displaySmall` | 36 / 44 | 400 | 0 | nome da série no painel de detalhe (tablet) |
| `headlineMedium` | 28 / 36 | 400 | 0 | nome da série/agrupador, título do onboarding |
| `headlineSmall` | 24 / 32 | 400 | 0 | títulos de estados (vazio, erro), "Biblioteca" no tablet |
| `titleLarge` | 22 / 28 | 400 | 0 | título do card "Continuar", bottom sheet, números de progresso |
| `titleMedium` | 16 / 24 | 500 | 0.15 | cabeçalhos de seção, título no leitor |
| `titleSmall` | 14 / 20 | 500 | 0.1 | nome da série na grade, capítulo na lista |
| `bodyLarge` | 16 / 24 | 400 | 0.5 | itens de ajuste, texto do onboarding |
| `bodyMedium` | 14 / 20 | 400 | 0.25 | metadados ("Cap. 47 · pág. 12 de 38") |
| `bodySmall` | 12 / 16 | 400 | 0.4 | progresso na grade ("46 de 52"), dicas |
| `labelLarge` | 14 / 20 | 500 | 0.1 | botões, chips |
| `labelMedium` | 12 / 16 | 500 | 0.5 | "Lido", "12/38", eyebrows (MANGÁ) |
| `labelSmall` | 11 / 16 | 500 | 0.5 | selo de pasta na capa |

Números de página e capítulo usam algarismos tabulares (`fontFeatureSettings = "tnum"`).

## 4. Espaçamento

Grade de 4 dp.

| Token | dp | Uso típico |
|---|---|---|
| `space1` | 4 | gap entre barra e trilha do progresso |
| `space2` | 8 | gap entre chips, entre cards de arco |
| `space3` | 12 | gap horizontal da grade (celular) |
| `space4` | 16 | margem lateral (celular), gap vertical da grade |
| `space5` | 20 | padding de cabeçalho da série |
| `space6` | 24 | margem lateral (tablet), padding entre painéis |
| `space8` | 32 | margem da grade no tablet em pé |

Grade de séries por largura de janela (window size class):

| Classe | Largura | Colunas | Layout |
|---|---|---|---|
| Compact | < 600 dp | 3 | 1 painel; cada seção mostra 1 linha + seta "ver tudo" |
| Medium | 600–839 dp | 6 | 1 painel; grade completa por seção |
| Expanded | ≥ 840 dp | lista | 2 painéis: lista de séries (400 dp) \| detalhe com capítulos |

Capas sempre em proporção **2:3**.

## 5. Formas (`Shapes`)

| Token | Raio | Uso |
|---|---|---|
| `extraSmall` | 4 dp | — |
| `small` | 8 dp | chips, miniatura de capa na lista (48 dp) |
| `medium` | 12 dp | capas na grade, ícone de capítulo |
| `large` | 16 dp | linhas de capítulo/série selecionadas, FAB estendido, cards de arco, botão grande |
| `extraLarge` | 28 dp | card "Continuar lendo", painel de detalhe, bottom sheet (topo), painéis do leitor, card de erro |
| `full` | pílula | busca, botões, selos, segmented buttons, toolbar do leitor |

Capítulo em andamento: ícone vira círculo (`full`) para se destacar dos lidos/não lidos (quadrados `medium`).

## 6. Elevação

Material You usa **cor tonal** para hierarquia; sombra só em elementos flutuantes.

| Nível | dp | Sombra (CSS de referência) | Uso |
|---|---|---|---|
| 0 | 0 | — | telas, cards tonais, listas |
| 1 | 1 | `0 1 2 .3, 0 1 3 1 .15` | bottom sheet, capas pequenas empilhadas |
| 2 | 3 | `0 1 2 .3, 0 2 6 2 .15` | capa grande no detalhe da série |
| 3 | 6 | `0 1 3 .3, 0 4 8 3 .15` | FAB, toolbar e painéis do leitor |

## 7. Componentes-chave

- **Progresso:** `LinearProgressIndicator` M3 (com gap e ponto final), altura 4 dp, cantos de 2 dp.
  Série concluída = barra cheia + selo ✓ `primary` na capa.
- **Continuar lendo:** carrossel M3 (`HorizontalMultiBrowseCarousel`) com um item hero + itens parciais.
- **Série:** `ExtendedFloatingActionButton` "Continuar · cap. 47" em `primary`.
- **Leitor (controles):** gradiente preto em cima e embaixo; toolbar flutuante com direção / encaixe / vertical;
  botão "Próximo: cap. 48"; slider de página que **cresce no sentido da leitura**
  (em RTL o preenchimento vai da direita para a esquerda, e a seta do próximo aponta para a esquerda).
- **Ajustes de leitura:** `ModalBottomSheet` com dois `SingleChoiceSegmentedButtonRow` (direção, encaixe) e dois `Switch`
  (vertical contínuo, travar orientação). Mostra se o ajuste é da série ou o padrão da seção.
- **Ícones:** Material Symbols Rounded (outlined; preenchido só em estado ativo e play).

## 8. Movimento (referência para a Fase 4)

- Mostrar/esconder controles do leitor: fade + slide 8 dp, 200 ms, `EmphasizedDecelerate`.
- Biblioteca → série: transição de elemento compartilhado na capa.
- Fim do capítulo → próximo: crossfade de 300 ms com o rótulo "Próximo: cap. 48" visível durante a troca.
