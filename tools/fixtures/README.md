# Fixtures de teste

Biblioteca **100% sintética** usada no QA e nos testes manuais. As páginas têm só uma cor de fundo, o número da página e um título. Nenhum arquivo real ou com direito autoral entra aqui, e os nomes das séries são inventados. Não use títulos de obras existentes.

## Onde ficam

`generate.py` é a fonte. Os arquivos gerados são versionados em `library/`, no formato de pastas do [AGENTS.md §4](../../AGENTS.md).

```
library/
  Mangá/Lâmina do Vento/      Cap 01.pdf, Cap 02.pdf, Cap 03.pdf   (6 páginas, 600x1200)
  HQ/Capitã Aurora/Arco 1/    Vol 1.pdf, Vol 2.pdf, Vol 3.pdf      (6 páginas, 800x1200)
  HQ/Capitã Aurora/           Especial.pdf                         (4 páginas, PDF avulso)
```

O texto "TOPO acima / FIM aqui" e as marcas amarelas a meia altura ajudam a conferir encaixe, corte e rolagem.

## Como gerar

Só precisa de Python 3.9 ou mais recente, sem instalar pacotes. Rode na raiz do repositório.

```sh
python3 tools/fixtures/generate.py          # regrava library/
python3 tools/fixtures/generate.py --check  # só confere
```

A saída é sempre igual, byte a byte. O `--check` falha se faltar um arquivo, se algum for diferente do gerador ou se houver em `library/` algo que o gerador não criou.

## Como enviar para o emulador

```sh
adb shell rm -rf /sdcard/Documents/tanko-fixtures   # tira versões antigas
adb shell mkdir -p /sdcard/Documents/tanko-fixtures
adb push tools/fixtures/library/. /sdcard/Documents/tanko-fixtures/
```

No app, adicione `Documents/tanko-fixtures/Mangá` e `Documents/tanko-fixtures/HQ` como pastas da biblioteca. O caminho no aparelho é o mesmo do antigo `~/tanko-fixtures`, que não é mais necessário.

## Quem usa

- **QA visual e Trabalhadores**, nos emuladores e nos prints.
- **CI**, que roda o `--check` em todo PR.

Dos testes instrumentados, só o `RenameScanTest` (#66) lê esta pasta, empacotada como assets do APK de teste. Os outros criam os próprios PDFs com `SyntheticPdf.kt`.

## Testes instrumentados

```sh
./gradlew connectedInstrumentedAndroidTest
```

Rodam em um app separado, `dev.tiago.tankoreader.instrumented`. Ele é instalado e removido pelos testes, e o app de debug continua com a biblioteca e o progresso. A tarefa antiga, `connectedDebugAndroidTest`, deixou de existir.

## Como acrescentar um arquivo ou formato

- **Outro PDF:** acrescente um `Book` em `BOOKS` e gere de novo.
- **Outro formato (#72, CBZ e afins):** escreva uma função que recebe um `Book` e devolve os bytes, registre-a em `WRITERS` pela extensão e acrescente os `Book`s. A saída precisa ser determinística (em ZIP e TAR, fixe data e ordem das entradas).
