# Prompts das fases — Orca

Todos os agentes devem ler o `AGENTS.md` primeiro. Os prompts abaixo assumem isso.

---

## Agentes fixos (rodam em todas as fases)

### Revisor — roda a cada PR aberto

```
Leia o AGENTS.md. Revise o PR #<N> com `gh pr view` e `gh pr diff`.
Verifique: aderência ao AGENTS.md (escopo, stack, regras de pastas e do leitor),
fidelidade ao design em docs/design/, bugs, performance (main thread, bitmaps, varredura de pastas),
testes, e se a seção "## Registro" está completa.
Publique a revisão com `gh pr review`: --approve se estiver ok, --request-changes com itens
numerados e acionáveis se não estiver. Não altere código.
Termine o comentário com uma linha "Veredito: aprovado | mudanças pedidas — <motivo em 1 frase>".
```

### Cronista — roda ao fim de cada fase (e quando quiser um "checkpoint")

```
Leia o AGENTS.md (seção 9). Você é o Cronista do projeto e o único que edita docs/diario/.
Reúna o que aconteceu desde a última entrada do diário usando:
- `gh issue list --state all` e `gh pr list --state all` (inclua PRs fechados sem merge — são os "perdedores" dos duelos)
- `gh pr view <N> --comments` de cada PR (seção Registro, revisões do Revisor e comentários humanos)
- `git log` da main
- prints em docs/diario/artefatos/

Atualize:
1. fase-N-<nome>.md: narrativa da fase — objetivo, quantos agentes rodaram e com qual CLI/modelo,
   o que cada um gerou (com links para PRs e prints), o que foi escolhido e por quê,
   o que o Revisor apontou, quantas rodadas de ajuste, resultado final.
2. decisoes.md: uma entrada por decisão nova (contexto, opções, escolha, motivo, link).
3. estudo-orca.md: o que funcionou bem no Orca, atritos, dicas, e números
   (agentes usados, PRs abertos/mergeados/descartados, rodadas de revisão por PR).
4. README.md: adicione a fase na linha do tempo.

Escreva em português, tom de diário técnico, direto. Não invente nada: se faltar informação,
escreva "não registrado". Abra um PR com o label `diario`.
```

### QA visual — roda em PRs que mexem em tela (a partir da Fase 2)

```
Leia o AGENTS.md (seções 5 e 6). Baixe o APK de debug do PR #<N> (artefato do GitHub Actions),
instale num emulador em dois tamanhos: celular (412x915) e tablet em pé (800x1280).
Use um PDF de teste e uma estrutura de pastas parecida com a do AGENTS.md seção 4.
Navegue pelas telas alteradas no PR, tire prints e compare com os mockups em docs/design/.
Teste também: RTL, toque nas bordas, zoom, fim de capítulo, pasta vazia, PDF corrompido.
Salve os prints em docs/diario/artefatos/qa/pr-<N>/ e comente no PR com `gh pr comment`:
lista de divergências do design (com print), bugs encontrados e um veredito em 1 linha.
Não altere código do app.
```

Dica: no Orca dá pra agendar o Cronista como automação (ex.: toda noite), além de rodar manualmente no fim de cada fase.

---

## Fase 0 — Base do repo (1 agente)

```
Leia o AGENTS.md. Crie a estrutura inicial do repositório:
- pasta docs/design/ (vazia, com um README explicando que ali ficam os mockups HTML aprovados e o design-tokens.md)
- .gitignore para Android/Kotlin
- README.md curto descrevendo o projeto (baseado no AGENTS.md)
Não crie o projeto Android ainda. Abra um PR.
```

---

## Fase 1 — Design (3 agentes em paralelo, mesmo prompt + direção diferente)

Prompt base (troque só a linha DIREÇÃO em cada worktree):

```
Leia o AGENTS.md, principalmente as seções 2, 4, 5 e 6.
Você é o designer do app. Gere mockups em HTML/CSS (um arquivo por tela, sem frameworks,
fontes do Google Fonts permitidas) em docs/design/<direcao>/.

DIREÇÃO: <ver abaixo>

Telas obrigatórias:
1. Biblioteca — celular (412x915): seções Mangá/HQ, "continuar lendo" no topo, grid de séries com capa e barra de progresso
2. Biblioteca — tablet em pé (800x1280) e deitado (1280x800, 2 painéis: séries | capítulos)
3. Série — lista de capítulos (lido / em andamento / não lido), botão continuar
4. Agrupador — ex.: Demolidor com seus arcos
5. Leitor — página limpa, sem UI (use uma imagem placeholder de página de mangá em tons de cinza)
6. Leitor — controles abertos (título, slider de página, "Próximo: cap. 48", atalho de configurações)
7. Configurações de leitura (bottom sheet): direção RTL/LTR, encaixe altura/largura, modo vertical, travar orientação
8. Onboarding — escolher pastas raiz
9. Estados: biblioteca vazia, erro ao abrir PDF

Inclua index.html com links para todas as telas lado a lado.
Ao final, escreva docs/design/<direcao>/design-tokens.md com cores (claro e escuro),
tipografia, espaçamentos, raios e elevações — no formato que facilite virar um tema Material 3 em Compose.
Não escreva código Android.
```

Direções (uma por agente):
- **A — Minimalista AMOLED:** preto puro, conteúdo em destaque, UI quase invisível, acentos discretos.
- **B — Editorial "papel":** tons quentes, tipografia serifada nos títulos, sensação de estante/livraria.
- **C — Material You:** cor dinâmica, superfícies tonais, formas arredondadas, cara de app nativo Samsung/Pixel.

Depois: escolha a vencedora, refine com o modo design do Orca, mova para docs/design/ (raiz) e apague as outras.

---

## Fase 2 — Fundação (1 agente)

```
Leia o AGENTS.md e docs/design/design-tokens.md.
Crie o projeto Android conforme a seção 3:
- módulo app com Compose, Material 3, Hilt, Room, DataStore
- tema Compose a partir dos design tokens (claro, escuro e suporte a cor dinâmica)
- navegação: Onboarding -> Biblioteca -> Agrupador -> Série -> Leitor (telas vazias com placeholders)
- entidades Room iniciais: LibraryRoot, Folder (agrupador/série), Document (arquivo), ReadingProgress, SeriesSettings
- interface PageRenderer (abrir documento, contar páginas, renderizar página N em tamanho W x H para Bitmap, fechar) — sem implementação ainda
Compila, roda e abre no emulador. Abra um PR.
```

---

## Fase 3 — Duelo do motor de renderização (2 agentes em paralelo)

Prompt base:

```
Leia o AGENTS.md (seções 3 e 5).
Implemente a interface PageRenderer usando: <MOTOR>
E um leitor mínimo de teste (tela única) que:
- abre um PDF escolhido pelo usuário
- mostra uma página por tela com HorizontalPager, com opção RTL
- pré-carrega 2 páginas à frente e 1 atrás, liberando bitmaps fora da janela
- renderiza na resolução real da tela; re-renderiza em alta ao dar zoom
- pinch-zoom e double-tap
Adicione uma tela de debug com: tempo médio de renderização por página, memória usada,
e um teste automático que vira 50 páginas seguidas medindo frames perdidos.
Documente no PR os números obtidos e os prós/contras do motor.
```

- **Agente 1 — MOTOR:** `android.graphics.pdf.PdfRenderer` (do sistema, sem dependências).
- **Agente 2 — MOTOR:** PDFium via uma binding Android mantida (escolha e justifique a lib no PR).

Depois: teste os dois com o mesmo volume de mangá no tablet, compare e faça merge do vencedor.

---

## Fase 4 — Features (coordenador + trabalhadores)

Prompt para o agente coordenador:

```
Leia o AGENTS.md e o design em docs/design/.
O motor de renderização já está definido e na main. Divida o restante do MVP em tarefas
independentes e inicie um agente trabalhador por tarefa, cada um no seu worktree:

1. Scanner da biblioteca (seção 4): seleção de pastas raiz, varredura com DocumentsContract,
   classificação agrupador/série/arquivo, ordenação natural, cache em Room, rescan incremental,
   geração e cache de capas. Testes unitários obrigatórios.
2. Telas da biblioteca: seções, continuar lendo, grid de séries, agrupador, lista de capítulos,
   layout adaptativo (1 ou 2 painéis), estados vazio/erro — fiel ao design.
3. Leitor completo (seção 5): UI imersiva, toque nas bordas, controles, encaixe altura/largura,
   modo vertical, travar orientação, progresso, próximo capítulo automático.
4. Configurações: direção padrão por seção, sobrescrita por série, preferências globais.

Defina os contratos entre as tarefas (repositórios/ViewModels) antes de iniciar os trabalhadores,
para evitar conflito. Ao final, consolide um resumo do que cada um entregou.
```
