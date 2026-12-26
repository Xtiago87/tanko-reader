# Fixtures de teste

Biblioteca **100% sintética** usada no QA e nos testes manuais. As páginas têm só uma cor de fundo, o número da página e um título. Nenhum arquivo real ou com direito autoral entra aqui, e os nomes das séries são inventados. Não use títulos de obras existentes.

## Onde ficam

`generate.py` é a fonte de tudo, menos dos CBR (veja [Como os CBR foram feitos](#como-os-cbr-foram-feitos)). Os arquivos são versionados em `library/`, no formato de pastas do [AGENTS.md §4](../../AGENTS.md).

```
library/
  Mangá/Lâmina do Vento/      Cap 01.pdf, Cap 02.pdf, Cap 03.pdf   (6 páginas, 600x1200)
  HQ/Capitã Aurora/Arco 1/    Vol 1.pdf, Vol 2.pdf, Vol 3.pdf      (6 páginas, 800x1200)
  HQ/Capitã Aurora/           Especial.pdf                         (4 páginas, PDF avulso)
  Quadrinhos/Maré de Papel/   Cap 01.cbz                           (11 páginas, para a ordem natural)
                              Cap 02.cb7, Cap 03.CBT, Cap 04.pdf   (6 páginas, formatos misturados)
  Quadrinhos/Farol de Sal/    Cap 01.cbr                           (11 páginas, RAR5 sólido)
                              Cap 02.CBR                           (6 páginas, RAR5 não sólido)
                              Cap 03.cbr, Cap 04.cbr               (6 páginas, RAR4 sólido e não sólido)
                              Cap 05.cbz                           (6 páginas, para o próximo capítulo)
  Quadrinhos/Torre de Neblina/ Ep 01.cbz, Ep 02.cbz                (3 tiras de 800x8000, modo vertical)
  Quadrinhos/Brisa Curta/     Cap 01.pdf, Cap 02.pdf               (1 página de 800x400, menor que a tela no modo vertical)
```

`malicious/` fica **fora** da biblioteca do QA e só é usada pelos testes automáticos. São arquivos pequenos e inofensivos para quem os guarda, feitos para conferir as proteções da #72:

```
malicious/
  caminho.cbz           nomes com "../" e absolutos, e um link simbólico
  bomba-bytes.cbz       uma página que descompacta para 65 MB
  bomba-dimensoes.cbz   uma imagem com dimensões absurdas

  senha.cbr, senha-rar4.cbr               conteúdo cifrado (a senha é "senha")
  senha-nomes.cbr, senha-nomes-rar4.cbr   cabeçalho cifrado: nem os nomes aparecem
  corrompido.cbr, corrompido-solido.cbr   um byte trocado nos dados
  truncado.cbr, truncado-rar4.cbr         o arquivo termina antes da hora
  parte1.cbr, parte2.cbr, parte1-rar4.cbr volumes de um RAR de várias partes
  links.cbr, links-rar4.cbr               um link simbólico para /etc/hosts e uma pasta "pasta.png"
  caminho.cbr, caminho-rar4.cbr           nomes com "../"
  bomba-bytes.cbr                         uma página que descompacta para mais de 64 MB (sólido)
  bomba-bytes-separada.cbr                o mesmo, não sólido
  dicionario.cbr                          pede um dicionário de 1 GB
  demorado.cbr                            1,1 GB de zeros entre duas páginas, para o cancelamento
  texto-rar4.cbr, texto-128mb-rar4.cbr    compressão de texto do RAR4 (PPMd), com 1 MB e 128 MB de memória
```

O texto "TOPO acima / FIM aqui" e as marcas amarelas a meia altura ajudam a conferir encaixe, corte e rolagem.

## Como gerar

Só precisa de Python 3.9 ou mais recente, sem instalar pacotes. Rode na raiz do repositório.

```sh
python3 tools/fixtures/generate.py          # regrava library/ e malicious/
python3 tools/fixtures/generate.py --check  # só confere
```

A saída é sempre igual, byte a byte. Os CBR não são regravados: o `--check` confere o SHA-256 de cada um com `rar.sha256`. O `--check` falha se faltar um arquivo, se algum for diferente do gerador ou se houver em `library/` ou `malicious/` algo que o gerador não criou.

## Como os CBR foram feitos

Só o RAR, que não é livre, grava esse formato. Os `.cbr` foram feitos com a versão de avaliação oficial, da rarlab.com, e são versionados prontos. **O programa não entra no repositório**: ele foi baixado para uma pasta temporária, usado sem instalar e apagado.

| Versão | Para quê | Pacote | SHA-256 do pacote |
|---|---|---|---|
| RAR 7.30 (macOS arm64) | RAR5 | `rarmacos-arm64-730.tar.gz` | `c13cb0b0c28c20c2665183641cb98e603208f4ed0bce25eadaffa757ef4c2a49` |
| RAR 6.24 (macOS arm64) | RAR4 (`-ma4`), que o RAR 7 não grava mais | `rarmacos-arm-624.tar.gz` | `dabe335834fb5f0fc236f03ba0d12c19fad7243cc56b980db61201ff94d84795` |

```sh
python3 tools/fixtures/make_rar.py --rar7 /tmp/rar730/rar/rar --rar6 /tmp/rar624/rar/rar
```

O script cria as páginas com as funções de `generate.py`, mostra cada comando do RAR que executa e regrava `rar.sha256`. Os principais:

```sh
rar a -cfg- -idq -ds -m5 -tsm1 -tsc- -tsa- -s        # RAR5 sólido
rar a ... -s-                                        # RAR5 não sólido
rar a ... -ma4 -s                                    # RAR4 sólido (6.24)
rar a ... -psenha                                    # conteúdo cifrado
rar a ... -hpsenha                                   # conteúdo e cabeçalho cifrados
```

Os corrompidos e os truncados são estragados pelo script depois que o RAR termina. Os nomes com "../" vêm do próprio RAR (`-ap../../fora`). Os cifrados mudam a cada execução, porque o RAR sorteia o sal; por isso, só rode de novo se precisar mudar um CBR.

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
| `NextChapterTest` (instrumentado, #91, #97 e #104) | sim | sim | sim |
| `RarComicTest` (unitário, #72) | não | sim | sim |

Os testes unitários leem as pastas como recursos, e os instrumentados como assets do APK de teste. Os demais criam os próprios arquivos: PDFs com `SyntheticPdf.kt`, quadrinhos com `TestArchives.kt`.

## Testes instrumentados

```sh
./gradlew connectedInstrumentedAndroidTest
```

Rodam em um app separado, `dev.tiago.tankoreader.instrumented`. Ele é instalado e removido pelos testes, e o app de debug continua com a biblioteca e o progresso. A tarefa antiga, `connectedDebugAndroidTest`, deixou de existir.

## Como acrescentar um arquivo ou formato

- **Outro PDF, CBZ, CB7 ou CBT:** acrescente um `Book` em `BOOKS` e gere de novo. A extensão escolhe o formato.
- **Outro arquivo malicioso:** acrescente em `malicious()`, nunca em `BOOKS`.
- **Outro CBR:** acrescente em `library()` ou `hostile()` de `make_rar.py`, rode o script e versione o `.cbr` junto com o `rar.sha256`.
- **Outro formato:** escreva uma função que recebe um `Book` e devolve os bytes, registre-a em `WRITERS` pela extensão e acrescente os `Book`s. A saída precisa ser determinística (em ZIP e TAR, fixe data e ordem das entradas).
