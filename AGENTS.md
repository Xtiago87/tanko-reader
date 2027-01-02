# AGENTS.md — TankoReader

Leia este arquivo inteiro antes de qualquer tarefa. Ele é a fonte da verdade do projeto.
Se algo aqui conflitar com o prompt da tarefa, pergunte antes de seguir.

## 1. O que é

**TankoReader** é um app Android de leitura de mangás e HQs em PDF e em quadrinhos compactados (CBZ, CBR, CB7 e CBT): bonito, fluido e **sem anúncios, sem paywall, sem conta e 100% offline**.
O usuário principal é o próprio dev, que lê num celular e num tablet Samsung (Android).

Para retomar o trabalho, consulte [ESTADO.md](ESTADO.md).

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
- EPUB (#73) — arquitetar para permitir, não implementar antes do descongelamento. Fica congelado até haver um arquivo real para uso e teste ([D-066](docs/diario/decisoes.md#d-066--epub-congelado)).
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
- Motor de renderização: PdfRenderer do sistema. Manter atrás de uma interface `PageRenderer` para poder trocar.
- Quadrinhos compactados: **Apache Commons Compress + XZ for Java** (CBZ, CB7 e CBT) e **junrar** (CBR), atrás da mesma `PageRenderer`.
- Licença do repositório: **Apache-2.0** (`LICENSE`). **Nenhuma dependência com licença GPL ou incompatível com Apache-2.0.**
  A licença UnRAR, do junrar, foi aceita pelo dono: o app só lê RAR, e o código do junrar **nunca** pode ser usado para compactar RAR.
- Nome do app: **TankoReader**. Repo: `tanko-reader`. Pacote/applicationId: `dev.tiago.tankoreader`.
- minSdk 26, targetSdk/compileSdk = último estável.
- Use inglês só nos identificadores do código. Use português (pt-BR) em comentários, commits, documentação, respostas e textos da UI (`strings.xml`). Atualize comentários antigos em inglês apenas ao editar o trecho correspondente.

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
- No Room, preserve toda versão de schema já integrada à `main`. Para mudanças, crie uma nova versão com migração automática.
- O índice fica no **Room**; a biblioteca abre instantaneamente a partir do cache.
- **Rescan incremental em background** ao abrir o app (compara `lastModified`/tamanho), sem travar a UI.
- Arquivo removido some da biblioteca sem crash; progresso de arquivo removido (apagado do disco) é descartado.

## 5. Leitor (regras de UX)

- **Uma página por tela** como padrão em todos os aparelhos. Tablet é usado **em pé**.
- Modos de encaixe: **"Página inteira"** (padrão, a página cabe toda na tela); **"Largura"** (preenche a largura e rola na vertical, sem cortar as laterais); **"Altura"** (preenche a altura, corta as laterais e permite arrastar na horizontal). Lembrado por série.
- Gestos em "Largura" e "Altura": o arraste move a página primeiro; ao chegar na borda da página, o próximo swipe vira a página. Tocar nas bordas da tela sempre vira a página. Um arraste que move a imagem nunca vira a página. Toques rápidos nas bordas acumulam viradas.
- Em "Largura", o arraste vertical só rola a página (também na borda de baixo); virar a página é swipe horizontal ou toque nas bordas. Só no modo vertical (webtoon) o arraste vertical passa de página.
- Zoom por pinça. O duplo toque só ativa o zoom no centro; pan quando estiver com zoom; swipe de página só quando sem zoom.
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
- Para mudanças no app, confira compilação, testes e lint sem erro novo. Em documentação e scripts, valide os links e a sintaxe afetados.

## 8. Como trabalhar neste repo

- Siga o [fluxo de PR](docs/FLUXO-DE-PR.md). Antes do commit, outra IA revisa as mudanças locais. Só prints dispensam nova revisão. Se a segunda revisão ainda encontrar bloqueios, pare e chame o mantenedor.
- Após a aprovação da revisão e do QA visual quando aplicável, pare e apresente a entrega. Pergunte “Posso commitar, subir e abrir o PR?”. Um ok explícito cobre as três ações só para aquela entrega. Correções exigem novo ok. Merge e tag cabem ao mantenedor.
- Uma tarefa por branch e worktree. A `main` protegida só recebe PR com CI verde. Nunca faça push direto nela.
- Limite a mudança ao pedido. Se faltar uma decisão de produto, explique as opções, recomende uma com o motivo e aguarde o mantenedor. Justifique dependências novas no PR.
- Repositório público. Mantenha dados pessoais, caminhos locais e segredos fora dos arquivos e das publicações. Use apenas PDFs e quadrinhos sintéticos em testes e prints.
- Consulte as [decisões de produto 1–13](docs/fase-4-contratos.md) e o [diário de decisões](docs/diario/decisoes.md).

## 9. Registro e diário

Todo PR termina com `## Registro` completo, incluindo ferramenta e modelo, conforme o [template](.github/pull_request_template.md). Siga o [fluxo](docs/FLUXO-DE-PR.md#registro-e-memória) para registrar a revisão e as evidências.
