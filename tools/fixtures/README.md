# Fixtures de teste

Biblioteca **100% sintética** usada no QA e nos testes manuais. As páginas têm só uma cor de fundo, o número da página e um título. Nenhum arquivo real ou com direito autoral entra aqui, e os nomes das séries são inventados. Não use títulos de obras existentes.

## Onde ficam

`generate.py` é a fonte. Os arquivos gerados são versionados em `library/`, no formato de pastas do [AGENTS.md §4](../../AGENTS.md).

```
library/
  Mangá/Lâmina do Vento/      Cap 01.pdf, Cap 02.pdf, Cap 03.pdf   (6 páginas, 600x1200)
  HQ/Capitã Aurora/Arco 1/    Vol 1.pdf, Vol 2.pdf, Vol 3.pdf      (6 páginas, 800x1200)
  HQ/Capitã Aurora/           Especial.pdf                         (4 páginas, PDF avulso)
  Quadrinhos/Maré de Papel/   Cap 01.cbz                           (11 páginas, para a ordem natural)
                              Cap 02.cb7, Cap 03.CBT, Cap 04.pdf   (6 páginas, formatos misturados)
  Quadrinhos/Torre de Neblina/ Ep 01.cbz, Ep 02.cbz                (3 tiras de 800x8000, modo vertical)
```

`malicious/` fica **fora** da biblioteca do QA e só é usada pelos testes automáticos. São arquivos pequenos e inofensivos para quem os guarda, feitos para conferir as proteções da #72:

```
malicious/
  caminho.cbz           nomes com "../" e absolutos, e um link simbólico
  bomba-bytes.cbz       uma página que descompacta para 65 MB
  bomba-dimensoes.cbz   uma imagem com dimensões absurdas
```

O texto "TOPO acima / FIM aqui" e as marcas amarelas a meia altura ajudam a conferir encaixe, corte e rolagem.

## Como gerar

Só precisa de Python 3.9 ou mais recente, sem instalar pacotes. Rode na raiz do repositório.

```sh
python3 tools/fixtures/generate.py          # regrava library/ e malicious/
python3 tools/fixtures/generate.py --check  # só confere
```

A saída é sempre igual, byte a byte. O `--check` falha se faltar um arquivo, se algum for diferente do gerador ou se houver em `library/` ou `malicious/` algo que o gerador não criou.

## Como enviar para o emulador

```sh
adb shell rm -rf /sdcard/Documents/tanko-fixtures   # tira versões antigas
adb shell mkdir -p /sdcard/Documents/tanko-fixtures
adb push tools/fixtures/library/. /sdcard/Documents/tanko-fixtures/
```

No app, adicione `Documents/tanko-fixtures/Mangá`, `Documents/tanko-fixtures/HQ` e `Documents/tanko-fixtures/Quadrinhos` como pastas da biblioteca. O caminho no aparelho é o mesmo do antigo `~/tanko-fixtures`, que não é mais necessário.

## Quem usa

| Quem | `library/Mangá` e `HQ` | `library/Quadrinhos` | `malicious/` |
|---|---|---|---|
| QA visual e Trabalhadores, nos emuladores e nos prints | sim | sim | não |
| CI, com o `--check` em todo PR | sim | sim | sim |
| `FixturesTest` (unitário, #72) | não | sim | sim |
| `RenameScanTest` (instrumentado, #66) | sim | não | não |
| `ComicPageRendererTest` (instrumentado, #72) | não | sim | sim |
| `ComicsTest` (instrumentado, #72) | não | sim | não |

Os testes unitários leem as pastas como recursos, e os instrumentados como assets do APK de teste. Os demais criam os próprios arquivos: PDFs com `SyntheticPdf.kt`, quadrinhos com `TestArchives.kt`.

## Testes instrumentados

```sh
./gradlew connectedInstrumentedAndroidTest
```

Rodam em um app separado, `dev.tiago.tankoreader.instrumented`. Ele é instalado e removido pelos testes, e o app de debug continua com a biblioteca e o progresso. A tarefa antiga, `connectedDebugAndroidTest`, deixou de existir.

## Como acrescentar um arquivo ou formato

- **Outro PDF, CBZ, CB7 ou CBT:** acrescente um `Book` em `BOOKS` e gere de novo. A extensão escolhe o formato.
- **Outro arquivo malicioso:** acrescente em `malicious()`, nunca em `BOOKS`.
- **Outro formato (CBR, na parte 2 da #72):** escreva uma função que recebe um `Book` e devolve os bytes, registre-a em `WRITERS` pela extensão e acrescente os `Book`s. A saída precisa ser determinística (em ZIP e TAR, fixe data e ordem das entradas).
