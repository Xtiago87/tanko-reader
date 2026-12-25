# TankoReader

Leitor de mangás e HQs em PDF, CBZ, CBR, CB7 e CBT para Android: bonito, fluido e **sem anúncios, sem paywall, sem conta e 100% offline**.

A biblioteca espelha as pastas que você já tem (ex.: `Mangá/Lâmina do Vento/cap 01.pdf`, `HQ/Capitã Aurora/Arco 1/vol 1.cbz`), sem importar nem copiar arquivos. O leitor mostra uma página por tela, com direção RTL (mangá) ou LTR (HQ), modo de rolagem vertical (webtoon), progresso salvo e avanço automático para o próximo capítulo.

## Instalar

O TankoReader funciona no Android 8 ou mais recente. As versões são distribuídas pelas [Releases do GitHub](https://github.com/Xtiago87/tanko-reader/releases).

**Instalação direta** — Abra a versão mais recente no aparelho, baixe o arquivo `TankoReader-v0.2.0.apk` (ou o APK de uma versão mais nova) e abra o arquivo para instalar.

**Para acompanhar atualizações pelo Obtainium**

1. Instale o [Obtainium](https://github.com/ImranR98/Obtainium/releases/latest) e abra o app.
2. Na opção de adicionar um aplicativo, cole o endereço do repositório no campo de origem:
   ```text
   https://github.com/Xtiago87/tanko-reader
   ```
3. Confirme que a origem é o GitHub e adicione o TankoReader.
4. Abra o TankoReader na lista do Obtainium, toque em **Instalar** e confirme a instalação no Android.

Se o Android pedir autorização para instalar apps dessa fonte, conceda a permissão ao aplicativo usado para abrir o APK. Depois de instalar, abra o TankoReader e escolha as pastas dos seus arquivos.

> Se você usa uma versão de teste do CI, a assinatura é diferente. Para instalar a versão oficial, será preciso desinstalar a de teste. Isso apaga o progresso e as preferências do app. Os arquivos continuam nas suas pastas.

## Stack

- Kotlin, Jetpack Compose, Material 3 e Material 3 Adaptive
- Tema próprio (escuro AMOLED, claro ou sistema), com cor dinâmica opcional só no destaque
- Room e DataStore
- Coroutines/Flow, MVVM + UDF, Hilt
- Apache Commons Compress e XZ for Java (CBZ, CB7 e CBT) e junrar (CBR), para os quadrinhos compactados
- minSdk 26

## Para contribuir (humanos e agentes)

- [`AGENTS.md`](AGENTS.md) — fonte da verdade do projeto: escopo, stack, regras e fluxo de trabalho.
- [`docs/design/`](docs/design/) — design aprovado.
- [`docs/diario/`](docs/diario/) — diário do projeto.
- [Publicar uma versão no macOS](docs/RELEASE.md) — chave, configuração do GitHub Actions e tag.

## Licença

Copyright 2026 Xtiago87 e colaboradores do TankoReader.

Distribuído sob a licença Apache 2.0. Veja o arquivo [`LICENSE`](LICENSE).

As bibliotecas de terceiros têm licenças próprias, que o app mostra em Configurações > Sobre. A leitura de CBR usa o junrar, sob a [licença UnRAR](app/src/main/assets/licenses/UnRAR.txt): o código dele **não pode ser usado para criar um compactador compatível com RAR (WinRAR)**. O TankoReader só lê RAR.
