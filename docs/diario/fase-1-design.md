# Fase 1 — Design

**Período:** de 13/12/2026, 19:30, a 14/12/2026, 10:42 (horário de Brasília)
**Issues:** [#4](https://github.com/Xtiago87/tanko-reader/issues/4), [#5](https://github.com/Xtiago87/tanko-reader/issues/5) e [#6](https://github.com/Xtiago87/tanko-reader/issues/6) (duelo); [#7](https://github.com/Xtiago87/tanko-reader/issues/7) (escolha e consolidação)
**PRs:** [#25](https://github.com/Xtiago87/tanko-reader/pull/25) (A, mergeado), [#27](https://github.com/Xtiago87/tanko-reader/pull/27) (B, fechado sem merge), [#26](https://github.com/Xtiago87/tanko-reader/pull/26) (C, fechado sem merge), [#28](https://github.com/Xtiago87/tanko-reader/pull/28) (consolidação, mergeado)
**Diário:** issue [#18](https://github.com/Xtiago87/tanko-reader/issues/18)

## Objetivo

Definir o visual do app antes de escrever qualquer código Android. Três agentes rodaram em paralelo, cada um numa direção de design, todos com o mesmo prompt (`docs/PROMPTS-ORCA.md`, "Fase 1 — Design"). Cada um entregou mockups HTML/CSS das 9 telas obrigatórias, um `index.html` com as telas lado a lado, um `design-tokens.md` no formato de tema Material 3 e prints em `docs/diario/artefatos/fase-1/<slug>/`. O humano escolhe a direção vencedora, e um quarto agente consolida tudo em `docs/design/` (issue #7).

## Agentes que rodaram

| Papel | CLI / modelo | PR | Resultado |
| --- | --- | --- | --- |
| Designer A, "Minimalista AMOLED" | Claude Code (CLI, worktree do Orca) / Claude Opus 5.5 | #25 | **Vencedor**, mergeado |
| Designer B, "Editorial papel" | Claude Code (worktree do Orca) / Claude Opus 5.5 | #27 | 2º lugar, fechado sem merge |
| Designer C, "Material You" | Claude Code (CLI, worktree do Orca) / Claude Opus 5.5 | #26 | Fechado sem merge |
| Consolidador (issue #7) | Claude Code (CLI, dentro do Orca) / Claude Opus 5.5 | #28 | Mergeado |
| Revisor | Claude Code (CLI, dentro do Orca) / Claude Opus 5.5 | #28 | 2 rodadas: mudanças pedidas, depois aprovado |
| QA visual | — | — | Não rodou. Ele só entra a partir da Fase 2 (AGENTS.md §8) |

No total foram 4 agentes de implementação e o Revisor, todos com Claude Code / Opus 5.5. Os três PRs do duelo foram abertos com 3 minutos de diferença (19:30, 19:32 e 19:33 de 13/12). Quanto tempo cada agente rodou antes de abrir o PR: não registrado (não foi medido).

## O duelo: o que cada direção gerou

### A — Minimalista AMOLED ([PR #25](https://github.com/Xtiago87/tanko-reader/pull/25))

- Preto puro e UI em escala de cinza. A cor vem só das capas e páginas. Há um único acento, "brasa" `#FF6B3D`, para progresso e estado ativo, e o botão principal é branco sobre preto, sem sombras.
- 12 telas HTML (incluindo um extra, a biblioteca no tema claro, para validar os tokens claros), `index.html`, `design-tokens.md` com o `ColorScheme` M3 completo, `assets/amoled.css` e um SVG de página de mangá.
- 12 prints PNG 2x, cerca de 2,1 MB: [`artefatos/fase-1/a-amoled/`](artefatos/fase-1/a-amoled/).
- Contraste medido: texto 18,8:1, secundário 7,5:1, terciário 4,6:1, acento 7,4:1 (escuro) e 5,2:1 (claro). O agente subiu dois cinzas que estavam abaixo de AA (`#5C5C5C` → `#767676`, `#D9480F` → `#C2410C`).
- Alternativas que descartou: acento como cor primária (competia com as capas), bottom navigation, cartões com fundo, grade de 5 colunas no tablet, downloadable fonts (dependem do Play Services) e cor dinâmica em todos os papéis.
- Ponto em aberto que levantou: "Ajustar à altura" é ambíguo no celular, porque uma página de mangá (~0,7) é mais larga, em proporção, que a tela (~0,45).
- +1498 linhas, 28 arquivos, 1 commit.

### B — Editorial papel ([PR #27](https://github.com/Xtiago87/tanko-reader/pull/27))

- Tons quentes de papel, títulos em serifa (Fraunces) e texto em Source Sans 3. A biblioteca é uma estante: prateleiras, seções "I. Mangá / II. HQ", fita de marca-página e lombadas no agrupador. O leitor é preto.
- 11 telas, cada uma com tema claro ("papel") e escuro ("luz de leitura"), `index.html`, `design-tokens.md` com esqueleto Kotlin `lightColorScheme`/`darkColorScheme`, e um `README.md` da direção.
- 20 prints JPEG 2x, 5,5 MB. Em PNG passavam de 15 MB por causa da textura de papel. Ficaram só na branch: [`design/5-b-papel`](https://github.com/Xtiago87/tanko-reader/tree/design/5-b-papel/docs/diario/artefatos/fase-1/b-papel).
- Também apontou a ambiguidade de "Ajustar à altura" no celular, e que a cor dinâmica citada no AGENTS.md não combinava com uma paleta fixa.
- +1808 linhas, 36 arquivos, 1 commit.

### C — Material You ([PR #26](https://github.com/Xtiago87/tanko-reader/pull/26))

- Cor dinâmica (`dynamicColorScheme` no Android 12+, com Índigo como fallback), superfícies tonais e formas arredondadas. O leitor é sempre escuro e o slider cresce no sentido da leitura.
- 11 telas, `index.html` com alternância claro/escuro e simulação de papel de parede (Índigo, Verde, Laranja), `design-tokens.md`, `theme.css` e `theme.js`.
- 22 prints PNG 2x, cerca de 3,8 MB. Ficaram só na branch: [`design/6-c-material-you`](https://github.com/Xtiago87/tanko-reader/tree/design/6-c-material-you/docs/diario/artefatos/fase-1/c-material-you).
- +1545 linhas, 37 arquivos, 1 commit.

### O mesmo problema, três soluções

Os três agentes bateram no mesmo obstáculo, o Chrome headless para tirar prints no tamanho exato do celular, e cada um resolveu de um jeito:

- A: `--virtual-time-budget` para esperar as Google Fonts;
- C: cada tela fixa o próprio tamanho no CSS, sem depender do viewport, e passa `?theme=` explícito para não herdar o tema escuro do macOS;
- B: um script Node que controla o Chrome via DevTools Protocol (`Emulation.setDeviceMetricsOverride`).

## A escolha

O mantenedor abriu os `index.html` e escolheu a **direção A — AMOLED**. O PR #25 foi mergeado às 10:08 de 14/12, ainda com os arquivos em `docs/design/a-amoled/`. Os outros dois foram fechados sem merge, com comentário do motivo:

- **B (10:11):** "Não escolhida, mas ficou muito boa: foi a segunda colocada e gostei bastante da sensação de estante. Perdeu pro AMOLED porque o AMOLED combina mais comigo e com o estilo de leitura de quadrinhos e HQs. Fica como referência caso um dia o app ganhe um tema alternativo."
- **C (10:11):** "Não escolhida. Ficou genérica demais, com cara de app da própria Google. Bati o olho e já sabia que não queria esse estilo pro app."

Entre o último PR do duelo e a escolha passaram cerca de 14h35.

## Consolidação ([PR #28](https://github.com/Xtiago87/tanko-reader/pull/28))

O PR foi aberto às 10:22 e mergeado às 10:42, com 9 commits, +626/−62 e 45 arquivos.

O que entrou:

- `docs/design/a-amoled/*` foi movido para a raiz de `docs/design/` com `git mv`, preservando o histórico. Títulos e cabeçalhos deixaram de falar em "proposta".
- `docs/design/design-tokens.md` virou a **fonte única do tema**, com 9 componentes novos e uma seção "8. Telas e navegação".
- O encaixe passou a ter **3 modos**: "Página inteira" (padrão), "Largura" e "Altura". A tela nova **07b · Modos de encaixe** desenha os três num diagrama.
- Telas novas: `11` Configurações, `12a`–`12c` Pastas da biblioteca (lista, reordenar, confirmar remoção) e `13a`/`13b` Pastas no tablet em pé e deitado.
- AGENTS.md: seções 2, 3, 4 (regras 1b e 8), 5 e 6 atualizadas com as decisões da fase.
- `docs/PROMPTS-ORCA.md`: o Revisor passa a dizer a CLI e o modelo, e roda de novo se entrar commit depois da revisão.
- 19 prints PNG 2x em [`artefatos/fase-1/consolidado/`](artefatos/fase-1/consolidado/). Os prints originais de `a-amoled/` ficaram como registro da proposta.

Telas de referência: [biblioteca no celular](artefatos/fase-1/consolidado/01-biblioteca-celular.png), [modos de encaixe](artefatos/fase-1/consolidado/07b-modos-encaixe.png), [configurações](artefatos/fase-1/consolidado/11-configuracoes.png), [pastas da biblioteca](artefatos/fase-1/consolidado/12a-pastas-celular.png) e [pastas no tablet deitado](artefatos/fase-1/consolidado/13b-pastas-tablet-deitado.png).

O prompt da #7 previa o "modo design do Orca", mas ele **não foi usado** nesta fase. Os ajustes e as decisões de produto foram pedidos por texto no chat do consolidador (informação do mantenedor, PR #29).

## Rodadas de ajuste no PR #28

| # | Hora | Commits | O que mudou |
| --- | --- | --- | --- |
| 1 | 10:21 | `4e04201`, `7730913`, `e11decc` | Primeira entrega, em 3 commits separados (design, AGENTS.md, PROMPTS-ORCA.md), como o prompt pedia |
| 2 | 10:25 | `70a362b`, `12579a2` | Decisões de produto do mantenedor: gestos em Largura/Altura, progresso guardado ao remover pasta, itens de Configurações |
| 3 | 10:27 | `1aa209e` | AGENTS §4: "progresso de arquivo removido (apagado do disco) é descartado", para não confundir com remover a pasta |
| — | 10:30 | — | **1ª revisão** (head `1aa209e`): mudanças pedidas |
| 4 | 10:34 | `72f05a1`, `4953f86` | Correções pedidas pelo Revisor, com 8 prints refeitos |
| 5 | 10:36 | `e6c59a3` | AGENTS §2: "Direção RTL e LTR, escolhida pelo usuário" |
| — | 10:38 | — | **2ª revisão** (head `e6c59a3`): aprovado |

São 5 rodadas de commits do consolidador e 2 rodadas do Revisor. O commit `e6c59a3` entrou depois da 1ª revisão e foi coberto pela 2ª. Pela regra nova do Revisor, nenhum commit chegou ao merge sem revisão (na Fase 0, um chegou).

## O que o Revisor apontou

Os PRs do duelo (#25, #26 e #27) **não passaram pelo Revisor**. Não há revisão nem comentário de agente neles, só os comentários de fechamento do mantenedor. O #25 foi mergeado sem revisão própria. O conteúdo dele foi revisado indiretamente no #28, que o moveu e alterou.

### 1ª rodada (10:30): mudanças pedidas

1. **O onboarding contradizia a regra 1b.** A pasta Mangá aparecia já em "Direita → esquerda", sem chip para trocar. A regra 8 da §4 dizia "(Mangá = RTL, HQ = LTR)", como se a direção viesse do nome da pasta.
2. **AGENTS §5:** o parêntese "corta as laterais e permite arrastar" valia para Largura e Altura, mas a Largura rola na vertical e não corta nada.
3. **07b:** o card "Largura" estava quase quadrado, sem a proporção de celular em pé dos outros dois.
4. **Tipografia fora da escala:** a linha de ajuste e o card de pasta usavam tamanhos que não existem na tabela `Typography`.
5. **Snackbar:** a ação estava presa a um hex (`#C2410C`), não a um token, e não havia regra para quando "Cor do sistema no destaque" estiver ligada.
6. *(nit)* AGENTS §6 ainda dizia "Enquanto não houver design aprovado…".

Veredito: "mudanças pedidas — o design está fiel e o Registro está correto, mas o onboarding contradiz a regra 1b […] e o texto da §5 sobre o modo Largura diverge dos tokens; os dois são ajustes pequenos."

### 2ª rodada (10:38): aprovado

Os 6 itens foram resolvidos. O onboarding reusa o card com chip de direção e as pastas começam em E → D; Largura e Altura ganharam descrições separadas; o 07b usa a mesma tela nos três modos; a tipografia foi mapeada para estilos M3; o token `inverseAccent` foi criado; e a §6 foi reescrita.

**Dois detalhes não bloqueantes, que ficaram em aberto no merge:**

1. **Contraste real do `inverseAccent`.** `docs/design/design-tokens.md` (linha 74) declara 5,1:1 para `#C2410C` sobre `#F2F2F2` e 6,0:1 para `#FF6B3D` sobre `#1E1E1E`. Pela fórmula WCAG, os valores são **4,6:1** e **5,9:1**. O Cronista recalculou e confirmou os números do Revisor. Os dois pares passam no AA, mas o texto está errado. O Revisor também sugeriu levar os dois pares para a tabela "Contraste (WCAG)". Na `main` (`8418a38`), a linha continua com os números antigos.
2. **Tamanho do print 07b.** O Registro do PR #28 diz 2160×1360, mas depois da mudança de altura (680 → 700) o arquivo `consolidado/07b-modos-encaixe.png` tem **2160×1400** (conferido com `sips`). A descrição do PR não foi atualizada.

Os dois ficam como pendência para a Fase 2, ou para um PR pequeno de design.

QA: não se aplica. Comentários humanos: 2, os de fechamento do #26 e do #27.

## CI

Todos os PRs da fase passaram nos 2 jobs. "PR tem seção Registro" levou de 2 a 3s e "Build, testes e lint" de 5 a 9s, ainda sem Gradle.

## Problemas e como foram resolvidos

- **"Ajustar à altura" ambíguo.** O prompt do duelo dizia "encaixe altura/largura". Os designers A e B perceberam, cada um por conta própria, que no celular isso corta a página de mangá dos lados. O resultado foram os 3 modos de encaixe (D-008).
- **Prints no Chrome headless.** Cada designer resolveu de um jeito (ver "O mesmo problema, três soluções").
- **Acentos NFD no AGENTS.md.** Algumas linhas usam acentos em forma decomposta, e a substituição por texto falhou. O consolidador editou por número de linha.
- **Chip quebrando linha no onboarding.** Com o card novo, "Lendo pastas… 3 séries" empurrava o chip de direção para baixo. O texto foi encurtado para "3 séries…".
- **Vaga tracejada no 12b.** Ela vazava por baixo do card levantado e parecia erro de renderização, então foi removida.

## Resultado

A `main` (`8418a38`) tem agora o design aprovado em `docs/design/`: 19 telas, `index.html`, `design-tokens.md` como fonte única do tema e `assets/`. O AGENTS.md também registra as decisões de produto da fase. As issues #4 e #7 foram fechadas.

Pendências:

- Os dois detalhes não bloqueantes do PR #28 (acima).
- As **issues #5 e #6 continuam abertas.** Fechar os PRs sem merge não fecha as issues ligadas por `Closes`. Elas precisam ser fechadas à mão, com referência ao comentário de cada PR.
- Os prints das direções B e C existem só nas branches `design/5-b-papel` e `design/6-c-material-you`. Se as branches forem apagadas, os links deste diário quebram.

A Fase 2 (projeto Android base, issue #8) pode começar a partir de `docs/design/design-tokens.md`.

## Decisões da fase

Ver [decisoes.md](decisoes.md), entradas D-006 a D-014.
