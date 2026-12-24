# AGENTS.md — TankoReader

Leia este arquivo inteiro antes de qualquer tarefa. Ele é a fonte da verdade do projeto.
Se algo aqui conflitar com o prompt da tarefa, pergunte antes de seguir.

## 1. O que é

**TankoReader** é um app Android de leitura de mangás e HQs em PDF e em quadrinhos compactados (CBZ, CBR, CB7 e CBT): bonito, fluido e **sem anúncios, sem paywall, sem conta e 100% offline**.
O usuário principal é o próprio dev, que lê num celular e num tablet Samsung (Android).

Motivação: os leitores atuais ou são feios, ou têm anúncio/barreira paga. O diferencial é **bonito + confortável + sem barreira**:
poucas opções, todas boas, em vez de 200 toggles.

## 2. Escopo do MVP

### Dentro
- Formato: **PDF** (cada arquivo = um capítulo ou volume).
- Quadrinhos em arquivo compactado (**v0.2.0**, #72): **CBZ, CBR, CB7 e CBT**. São imagens dentro de um arquivo compactado:
  reaproveitam o leitor de páginas, com as mesmas regras de biblioteca e leitura do PDF.
- Biblioteca baseada nas **pastas do usuário** (ver seção 4).
- Leitor de **uma página por tela** (celular e tablet, sempre em pé por padrão).
- Direção **RTL e LTR**, escolhida pelo usuário.
- Modo alternativo de **rolagem vertical contínua** (webtoon).
- Progresso salvo por arquivo e por série, "continuar lendo".
- Avanço automático para o próximo capítulo no fim do arquivo.

### Fora (não implementar sem pedir)
- Página dupla / spread.
- EPUB (planejado para a **v0.3.0**, #73; arquitetar para permitir, não implementar antes).
- DjVu, DOC/DOCX e CHM.
- Sync em nuvem, contas, backend, analytics, anúncios, compras.
- **Play Store:** o app não vai para loja nenhuma. Distribuição só por APK nas Releases do GitHub.
  Não adicionar Play Services, Firebase, AAB, Play Console, in-app updates nem nada do tipo.
- Anotações, destaques, busca de texto em PDF.

## 3. Stack (decidida — não trocar)

- **Kotlin + Jetpack Compose + Material 3 com tema próprio** (design AMOLED); cor dinâmica só como opção para a cor de destaque.
- **Compose Material 3 Adaptive** + window size classes (apenas para a biblioteca).
- **Room** para biblioteca, progresso e preferências por série.
- **DataStore** para preferências globais.
- **Coroutines/Flow**; arquitetura **MVVM + UDF** (ViewModel expõe `StateFlow<UiState>`).
- Injeção de dependência: **Hilt**.
- Motor de renderização: definido na Fase 3 (PdfRenderer do sistema vs PDFium). Manter atrás de uma interface `PageRenderer` para poder trocar.
- Quadrinhos compactados: **Apache Commons Compress + XZ for Java** (CBZ, CB7 e CBT) e **junrar** (CBR), atrás da mesma `PageRenderer`.
- Licença do repositório: **Apache-2.0** (`LICENSE`). **Nenhuma dependência com licença GPL ou incompatível com Apache-2.0.**
  A licença UnRAR, do junrar, foi aceita pelo dono: o app só lê RAR, e o código do junrar **nunca** pode ser usado para compactar RAR.
- Nome do app: **TankoReader**. Repo: `tanko-reader`. Pacote/applicationId: `dev.tiago.tankoreader`.
- minSdk 26, targetSdk/compileSdk = último estável.
- Código, nomes e commits em **inglês**; textos da UI em **português (pt-BR)** via `strings.xml`.

## 4. Biblioteca a partir das pastas (regra central)

O usuário já organiza tudo em pastas. O app **espelha essa estrutura**, sem importar nem copiar arquivos.

Exemplo:
```
Mangá/
  Lâmina do Vento/  -> cap 01.pdf, cap 02.pdf, ...
  Nuvem de Papel/   -> ...
HQ/
  Capitã Aurora/
    Arco 1/         -> vol 1.pdf, vol 2.pdf, ...
```

Regras:
1. O usuário escolhe uma ou mais **pastas raiz** (ex.: Mangá, HQ) via `ACTION_OPEN_DOCUMENT_TREE`, com `takePersistableUriPermission`. Cada raiz vira uma **seção** da biblioteca.
1b. **Gerenciar pastas:** em Configurações há a tela "Pastas da biblioteca", que lista as pastas raiz e permite adicionar, remover (sem apagar arquivos, só tira da biblioteca) e reordenar as seções. Ao adicionar, a direção padrão é esquerda → direita; a seção pode ser marcada como direita → esquerda. Remover guarda o progresso das séries: se a pasta for adicionada de novo, o progresso volta.
2. Pasta que contém **subpastas** = **agrupador** (ex.: Capitã Aurora).
3. Pasta que contém **arquivos PDF ou de quadrinhos** (CBZ, CBR, CB7, CBT), misturados ou não = **série/arco** lido em sequência (ex.: Lâmina do Vento, Arco 1).
4. Arquivo PDF ou de quadrinhos = **capítulo/volume**. A extensão vale em maiúsculas ou minúsculas. Num quadrinho, as páginas são as imagens do arquivo em ordem natural; o que não é imagem é ignorado.
5. Funciona com qualquer profundidade (mangá costuma ter 2 níveis, HQ 3).
6. **Ordenação natural** ("Cap 2" antes de "Cap 10"), ignorando maiúsculas e acentos.
7. **Capa** = primeira página do primeiro arquivo da série (gerada uma vez e cacheada em disco).
8. Cada seção tem **direção padrão** configurável: direção definida pelo usuário em cada seção (padrão esquerda → direita), sobrescrevível por série. A direção nunca é deduzida do nome da pasta.

Performance (obrigatório):
- **Não usar `DocumentFile.listFiles()`/`getName()` para varrer a árvore.** Usar `DocumentsContract.buildChildDocumentsUriUsingTree` + `ContentResolver.query` pedindo só as colunas necessárias.
- O índice fica no **Room**; a biblioteca abre instantaneamente a partir do cache.
- **Rescan incremental em background** ao abrir o app (compara `lastModified`/tamanho), sem travar a UI.
- Arquivo removido some da biblioteca sem crash; progresso de arquivo removido (apagado do disco) é descartado.

## 5. Leitor (regras de UX)

- **Uma página por tela** como padrão em todos os aparelhos. Tablet é usado **em pé**.
- Modos de encaixe: **"Página inteira"** (padrão, a página cabe toda na tela); **"Largura"** (preenche a largura e rola na vertical, sem cortar as laterais); **"Altura"** (preenche a altura, corta as laterais e permite arrastar na horizontal). Lembrado por série.
- Gestos em "Largura" e "Altura": o arraste move a página primeiro; ao chegar na borda da página, o próximo swipe vira a página. Tocar nas bordas da tela sempre vira a página.
- Em "Largura", o arraste vertical só rola a página (também na borda de baixo); virar a página é swipe horizontal ou toque nas bordas. Só no modo vertical (webtoon) o arraste vertical passa de página.
- **Pinch-zoom** e **double-tap zoom**; pan quando estiver com zoom; swipe de página só quando sem zoom.
- No modo vertical com zoom (> 1×), a área visível fica limitada ao conteúdo das páginas: nunca mostra além do fim da última página. O cartão "Próximo" só aparece e só avança a 1×; para seguir ao próximo capítulo, o usuário tira o zoom e rola. Limite aceito: uma página mais baixa que a área ampliada ainda pode mostrar parte preta, porque não cobre a tela.
- Navegação por **toque nas bordas** (laterais viram página, centro mostra/esconde controles) + swipe.
- Em RTL, a lógica de bordas e swipe inverte junto.
- **UI imersiva**: fundo preto, barras do sistema escondidas; um toque no centro mostra controles (título, slider de página, configurações rápidas).
- **Travar orientação** dentro do leitor (opção). É uma **preferência global** (DataStore), não por série. Ligada, trava sempre **em pé (retrato)**, como no mockup 07 ("Mantém em pé enquanto lê"), e vale em toda a tela do leitor, inclusive na troca de capítulo, no carregamento e na tela de erro.
- Em telas grandes (menor largura da tela >= 600 dp, ex.: tablet), a opção "Travar orientação" **não aparece** e o leitor não pede trava nenhuma: no Android 16+ o sistema ignora o pedido nesses aparelhos (targetSdk 37, sem opt-out) e a rotação é travada pelo próprio sistema. No celular continua igual.
- **Pré-carregar** pelo menos 2 páginas à frente e 1 atrás; liberar bitmaps fora da janela.
- Renderizar na **resolução real da tela** (considerar densidade) para não borrar; re-renderizar em resolução maior quando der zoom.
- No fim do arquivo: transição suave para o **próximo capítulo** da série (com indicação "Próximo: cap. 48").
- Salvar progresso (arquivo + página) a cada troca de página, de forma barata.
- Reabrir um capítulo: em andamento volta na página salva; concluído reabre na página 1 e continua marcado como lido (reler não desfaz o "lido").

## 6. Design

- Seguir os arquivos em `docs/design/` (mockups HTML aprovados) e `docs/design/design-tokens.md`.
- O design aprovado está em `docs/design/`; **não inventar visual** fora dele.
- Princípios: limpo, tipografia boa, muito respiro, conteúdo (capas e páginas) em primeiro plano, dark mode impecável.
- Fundo sempre preto puro (#000) no tema escuro. Cor de destaque fixa por padrão; opção nas configurações para usar a cor dinâmica do sistema só no destaque.
- Configurações tem: "Pastas da biblioteca", "Procurar arquivos novos", "Tema" (claro/escuro/sistema), "Cor do sistema no destaque" e "Sobre" (versão do app).
- Biblioteca adaptativa: celular = 1 painel; tablet (expanded) = 2 painéis (lista de séries | detalhe com capítulos). O **leitor é igual** em todos os tamanhos.
- Decidir layout pelo **tamanho da janela** (window size class), nunca por "é tablet?". Deve funcionar em split-screen.

## 7. Qualidade

- Sem crash com PDF corrompido, protegido por senha ou enorme: mostrar estado de erro amigável.
- Nada de trabalho pesado na main thread (renderização e I/O em `Dispatchers.IO`/`Default`).
- Testes unitários para: ordenação natural, classificação de pastas (agrupador/série/arquivo), lógica de próximo capítulo, cálculo de progresso.
- `@Preview` para os principais composables (celular e tablet).
- **Nenhum dado sai do aparelho:** backup automático desligado (`android:allowBackup="false"`) e `res/xml/data_extraction_rules.xml` excluindo todos os domínios do backup na nuvem e da transferência entre aparelhos (no Android 12+, `allowBackup="false"` sozinho não bloqueia a transferência). O app é 100% offline e as permissões de pasta (SAF) não sobrevivem a um restore.
- Antes de concluir uma tarefa: o projeto compila, testes passam, lint sem erro novo.

## 8. Como trabalhar neste repo

- Uma tarefa = um worktree/branch. Commits pequenos e descritivos.
- Não adicionar dependência nova sem justificar no PR.
- Se precisar tomar uma decisão de produto que não está aqui, **pare e pergunte**.
- Ao terminar, descreva no PR: o que foi feito, como testar, e o que ficou pendente.
- Todo PR passa primeiro pelo **agente Revisor** (ver docs/PROMPTS-ORCA.md) e só depois pela revisão humana.
- PRs que mexem em tela (a partir da Fase 2) também passam pelo **agente QA visual**.
- Use o template de PR (`.github/pull_request_template.md`). O CI falha se faltar a seção `## Registro`.
- A main é protegida: só entra via PR com CI verde. Nunca dê push direto na main.

## 9. Documentação do processo (o projeto também é um estudo do Orca)

Tudo o que acontece no projeto é registrado em `docs/diario/` pelo **agente Cronista**: quais agentes rodaram,
o que geraram, o que foi escolhido e por quê, revisões, problemas e aprendizados sobre o Orca.

Regras para **todos** os agentes (dão ao Cronista a matéria-prima):
- Todo PR termina com uma seção `## Registro` contendo:
  - Fase e issue
  - Agente/CLI e modelo usados (ex.: Claude Code / Opus, Codex)
  - Resumo do prompt recebido (1–3 linhas)
  - Artefatos gerados (arquivos, prints, números de benchmark)
  - Alternativas consideradas e por que foram descartadas
  - Problemas encontrados e como resolveu
- Ao gerar algo visual (mockup, tela, tela de debug), salvar um print em `docs/diario/artefatos/<fase>/`.
- **Só o Cronista edita `docs/diario/`.** Os outros agentes apenas adicionam prints em `artefatos/`.

Estrutura do diário:
```
docs/diario/
  README.md          -> linha do tempo do projeto + índice
  fase-N-<nome>.md   -> narrativa de cada fase (agentes, artefatos, escolha, revisões, resultado)
  decisoes.md        -> decisões no formato curto: contexto, opções, escolha, motivo
  estudo-orca.md     -> o que funcionou, atritos, dicas e números sobre o uso do Orca
  artefatos/         -> prints e anexos por fase
```
