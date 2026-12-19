# Fase 5 — Release v0.1.0

**Período:** 19/12/2026, de 10:20 a 15:27 (horário de Brasília)
**Issue:** [#22](https://github.com/Xtiago87/tanko-reader/issues/22) (Release v0.1.0 — primeira versão usável)
**PRs:** [#67](https://github.com/Xtiago87/tanko-reader/pull/67), [#68](https://github.com/Xtiago87/tanko-reader/pull/68) e [#69](https://github.com/Xtiago87/tanko-reader/pull/69), todos mergeados por squash. Nenhum descartado.
**Release:** [v0.1.0](https://github.com/Xtiago87/tanko-reader/releases/tag/v0.1.0), publicada às 15:21, com o `TankoReader-v0.1.0.apk` assinado.

## Objetivo

A issue #22 pedia três coisas: cadastrar os secrets de assinatura, criar a tag `v0.1.0` e instalar pela página de Releases (ou pelo Obtainium) no celular e no tablet. O AGENTS.md §2 diz que a distribuição é só por APK nas Releases do GitHub, sem Play Store.

O workflow de release já existia desde o kit da Fase 0. Nesta fase ele foi endurecido, e a chave oficial foi criada. A tag foi enviada três vezes até a Release sair.

## Agentes que rodaram

| Papel | CLI / modelo | Onde rodou | Tempo |
| --- | --- | --- | --- |
| Implementador (PR #67, #68, #69) | Codex CLI / GPT-6 | `release/v0.1.0`, `fix/release-cert`, `fix/release-cert-2` | não registrado. Os PRs não têm hora de início e fim no Registro |
| Revisor (Codex) | Codex CLI / GPT-6 | não registrado | 1 revisão: #67 (10:20, 34 s depois de o PR abrir) |
| Revisor (Claude) | Claude Code / Opus 5.5 | chat separado, com o emulador `Pixel` (API 37) | 1 revisão: #67 (10:33). Tempo não registrado |
| Mantenedor | Tiago | — | keystore, backup, secrets e variáveis, as três tags, o reexecutar do 1º run, merges e o fechamento da #22 |

Foi a primeira vez que o Codex implementou no projeto. Nas Fases 0 a 4, todos os PRs foram implementados pelo Claude. O motivo da troca não está nos PRs: não registrado. O #68 e o #69 não passaram por Revisor nenhum.

## PR #67 — Preparar a release

O Codex abriu o [#67](https://github.com/Xtiago87/tanko-reader/pull/67) às 10:20 com 2 commits: o `CHANGELOG.md` com a seção `## v0.1.0`, o README com a instalação direta e pelo Obtainium, e o `release.yml` reescrito. O workflow novo:

- tira as notas da versão do CHANGELOG, e uma tag sem notas falha;
- confere se a versão do APK bate com a tag;
- assina com os secrets num arquivo temporário, apagado ao sair da etapa;
- confere a assinatura com o `apksigner` e publica só o `TankoReader-v0.1.0.apk`.

**O próprio Codex revisou o PR**, 34 segundos depois de abrir: "Veredito: aprovado". A revisão conferiu escopo, Registro, secrets e versão, mas não rodou o workflow. Ela cita "os relatórios locais", que são os do próprio implementador.

**O Tiago pediu uma revisão do Claude.** Ela chegou às 10:33 e foi além do diff:

- simulou o workflow com uma keystore temporária (PKCS12, RSA 4096) e os próprios scripts do `release.yml`;
- instalou o APK de release limpo no emulador e fez o fluxo inteiro: adicionar pasta, capa, ordem natural, leitor, "Continuar lendo" depois de uma partida a frio;
- confirmou o aviso do README: o APK de debug e o de release não instalam um por cima do outro (`INSTALL_FAILED_UPDATE_INCOMPATIBLE`).

Veredito: **aprovado com sugestões**, sem bloqueantes. As cinco sugestões:

1. **Devolver o passo a passo do dono ao repositório.** O PR tinha apagado os únicos comandos que existiam (comentários no `release.yml`), e um deles, `base64 -w0`, não existe no macOS. A revisão trouxe uma versão validada no macOS.
2. **Fixar o certificado.** O `apksigner verify` só prova que o APK está assinado, não com qual chave. Uma keystore errada quebraria as atualizações pelo Obtainium.
3. **Tag só da `main`.** Uma tag em qualquer branch publicaria a Release.
4. **`Refs #22` em vez de `Closes #22`.** O merge fecharia a issue antes da tag, dos secrets e da instalação nos aparelhos.
5. **README.** "Material 3 (cor dinâmica)" contradiz o AGENTS.md §3 e §6: o tema é próprio, e a cor dinâmica é só uma opção para o destaque.

**Tudo foi aplicado** em 2 commits, às 10:41:

- `43baea8`: tag precisa fazer parte da `main` (com `fetch-depth: 0`), variável `RELEASE_CERT_SHA256` obrigatória e comparação com o certificado do APK;
- `dacba4d`: o [`docs/RELEASE.md`](../RELEASE.md), um guia para macOS (chave, backup, secrets, variável, tag e validação), e o texto do tema no README.

O PR usou `Refs #22`. Não houve nova revisão depois dos dois commits: o Registro cita só o `75dc8c2` como revisado. Merge às 11:01 (`d938e08`).

## A chave oficial e os secrets

Segundo o `docs/RELEASE.md` e os nomes no GitHub:

- **Keystore PKCS12, com uma senha só.** O `keytool` do JDK 21 cria PKCS12 por padrão, mesmo com a extensão `.jks`, e aí a senha da chave é a mesma do arquivo. Por isso `KEY_PASSWORD` é igual a `KEYSTORE_PASSWORD`. A revisão do Claude já tinha apontado isso.
- **Backup** do arquivo e da senha, em lugares separados e fora do repositório. Sem eles não dá mais para assinar uma atualização que instale por cima. Onde ficou o backup: não registrado (e não deve ser).
- **Os 4 secrets**, como o #67 previa: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_PASSWORD` e `KEY_ALIAS`. Os três primeiros foram salvos entre 10:57 e 10:59. A hora do `KEY_ALIAS` não dá para ver, porque o secret foi apagado depois.
- **A variável `RELEASE_CERT_SHA256`**, com o SHA-256 do certificado tirado do `keytool -list -v`. A impressão digital é pública: vai dentro de todo APK.

**O deslize:** a `RELEASE_CERT_SHA256` foi cadastrada primeiro como **secret**, e não como **variable**. O workflow lê `vars.RELEASE_CERT_SHA256`, que fica vazia nesse caso, e o passo "Conferir origem da tag e configuração do certificado" para antes de assinar, mostrando o comando do `keytool`. A correção veio antes da tag: a 1ª tentativa do 1º run (11:02) passou desse passo. Como o deslize foi notado: não registrado. Hoje a lista de secrets não tem mais esse nome.

## 1ª falha: "não corresponde"

Às 11:01, logo depois do merge do #67, a tag `v0.1.0` foi enviada. O run [50496307638](https://github.com/Xtiago87/tanko-reader/actions/runs/50496307638) assinou o APK e falhou na conferência:

> O certificado de assinatura do APK não corresponde a RELEASE_CERT_SHA256.

A mensagem não mostrava nenhum dos dois valores.

O valor da variável estava certo. Ele foi conferido localmente contra o `keytool`. A variável foi salva de novo às 11:16, e o run foi reexecutado às 11:17 (2ª tentativa). Falhou igual às 11:20.

O [#68](https://github.com/Xtiago87/tanko-reader/pull/68), aberto pelo Codex às 11:24, fez duas coisas:

- **Normalizou o SHA** dos dois lados: sem espaços, sem dois-pontos, em minúsculas. O código antigo só tirava os dois-pontos e trocava `A-F` por `a-f`. Na divergência, o log passou a mostrar as duas impressões digitais, e `<ausente>` quando a extração falha.
- **Tirou o `KEY_ALIAS` dos secrets.** O alias era `tanko`, e o GitHub mascara nos logs **qualquer ocorrência** do valor de um secret. O nome do repositório aparecia como `***-reader` (`/home/runner/work/***-reader/***-reader`), e a dica do próprio workflow virava `keytool -list -v -keystore ~/***-release.jks -alias ***`. O alias é público (fica no APK) e virou a variável `vars.KEY_ALIAS`, criada às 15:00.

O próprio PR admite: "A execução anterior não permite confirmar a causa da divergência." Ele melhorou o diagnóstico, mas não achou o defeito. Merge às 14:59 (`47af1ee`), sem revisão.

## 2ª falha: "encontrado: <ausente>"

A tag foi apagada e recriada no `47af1ee`. O run [50520908262](https://github.com/Xtiago87/tanko-reader/actions/runs/50520908262) (15:02) falhou de novo, agora com o diagnóstico:

```
O certificado de assinatura do APK não corresponde a RELEASE_CERT_SHA256.
SHA-256 encontrado no APK: <ausente>
SHA-256 esperado: 843e2ca9…cdf90
```

O valor esperado estava normalizado e certo. O que faltava era o do APK: **o script não conseguia ler a saída do `apksigner` no Linux do runner.** O teste local do #67 e o do #68 rodaram no macOS, com o Build Tools 36.0.0 (citado no #68). No runner, a extração ancorada em `^Signer #N certificate SHA-256 digest:` voltava vazia, e o log não guardou a saída do `apksigner`. Se a causa era o formato da linha ou o `apksigner` que o `find` escolhia: não registrado. A 1ª falha provavelmente tinha a mesma origem, mas o log dela não mostra o valor do APK: não confirmado.

O [#69](https://github.com/Xtiago87/tanko-reader/pull/69), do Codex, foi aberto às 15:07 e mergeado às 15:12 (`5ee1dde`), sem revisão:

- **`apksigner` pelo caminho completo**: o script percorre `$ANDROID_HOME/build-tools/*/apksigner`, fica só com os executáveis e escolhe o Build Tools mais recente;
- **extração robusta**: lê o último campo da primeira linha com `certificate SHA-256 digest`, sem depender do prefixo `Signer #1`. Se a extração vier vazia, o log mostra a saída inteira do `apksigner`;
- **um script só**, `scripts/verify-apk.sh`, usado pelo Release e pelo CI. O CI dos PRs (no `ubuntu-latest`) ganhou um passo que roda o script no APK de debug com o certificado de debug. A partir daí, **a verificação roda no Linux em todo PR**, sem expor a chave oficial;
- **o modo de teste**: `workflow_dispatch` com a entrada `publicar`, desligada por padrão. Com `publicar=false`, o workflow compila, assina com a chave oficial, confere o certificado e só envia o artefato `TankoReader-release-test`, sem tag, sem notas e sem Release.

## O modo de teste e a publicação

1. **15:12**, 16 s depois do merge do #69: `gh workflow run release.yml --ref main -f publicar=false`. O run [50521978248](https://github.com/Xtiago87/tanko-reader/actions/runs/50521978248) passou em 2 min 27 s e gerou o artefato `TankoReader-release-test` (11,4 MB compactado). Foi a primeira vez que a assinatura oficial foi conferida sem depender de uma tag.
2. A tag `v0.1.0` foi apagada e recriada no `5ee1dde`.
3. **15:19**: o run [50522764527](https://github.com/Xtiago87/tanko-reader/actions/runs/50522764527) passou em todos os passos e criou a Release às 15:21, com as notas do CHANGELOG e o `TankoReader-v0.1.0.apk` (12.014.440 bytes) como único arquivo.
4. **15:27**: o Tiago fechou a #22 com o comentário "vamoooo".

A instalação no celular e no tablet, que a #22 e o passo 6 do `RELEASE.md` pedem: não registrada. A issue foi fechada sem relato. O contador de downloads do APK na Release estava em 0 quando este diário foi escrito. Isso pode significar instalação pelo artefato de teste ou por outro caminho: não registrado.

## Linha do tempo

| Quando (-03) | Quem | O que aconteceu |
| --- | --- | --- |
| 19/12, 10:20 | Codex | PR #67 aberto (2 commits) |
| 10:20 | Codex | Revisão do #67 pelo próprio Codex: aprovado |
| 10:33 | Revisor (Claude) | Revisão do #67: aprovado com 5 sugestões, simulação do workflow e APK de release no emulador |
| 10:41 | Codex | 2 commits com as 5 sugestões (`43baea8`, `dacba4d`) |
| 10:57–10:59 | Mantenedor | Secrets `KEYSTORE_BASE64`, `KEY_PASSWORD` e `KEYSTORE_PASSWORD` |
| 11:01 | Mantenedor | Merge do #67 (`d938e08`) e 1ª tag `v0.1.0` |
| 11:02–11:04 | Release | 1º run, 1ª tentativa: "não corresponde" |
| 11:16–11:20 | Mantenedor / Release | Variável salva de novo; 2ª tentativa: "não corresponde" |
| 11:24 | Codex | PR #68 aberto |
| 14:59 | Mantenedor | Merge do #68 (`47af1ee`), sem revisão |
| 15:00 | Mantenedor | Variável `KEY_ALIAS` criada |
| 15:02–15:05 | Release | 2ª tag; 2º run: "encontrado: \<ausente\>" |
| 15:07–15:12 | Codex / mantenedor | PR #69 aberto e mergeado (`5ee1dde`), sem revisão |
| 15:12–15:14 | Mantenedor / Release | Modo de teste (`publicar=false`), disparado pelo Tiago: verde |
| 15:19–15:21 | Release | 3ª tag; 3º run verde, Release v0.1.0 publicada |
| 15:27 | Mantenedor | #22 fechada |

Horários convertidos do GitHub (UTC) para -03. CI: 7 execuções, todas verdes (4 de PR: 2 no #67, 1 no #68 e 1 no #69; 3 de push na `main`, um por merge). Workflow Release: 4 runs e 5 tentativas, 3 falhas e 2 verdes.

## Problemas e como foram resolvidos

- **Autor revisando o próprio PR** (#67): o Codex aprovou o que ele mesmo tinha feito, 34 s depois de abrir. Resolvido com a revisão do Claude, pedida pelo Tiago, que achou as 5 lacunas.
- **`RELEASE_CERT_SHA256` como secret** em vez de variável: corrigido antes da 1ª tag.
- **Mensagem de erro sem os valores** (1ª falha): o #68 passou a logar as duas impressões digitais.
- **`KEY_ALIAS` mascarando o nome do repositório** nos logs: virou variável (#68), e o `RELEASE.md` manda apagar o secret antigo.
- **Teste local no macOS, falha no Linux** (2ª falha): o #69 levou a verificação para um script que roda no CI dos PRs, no mesmo Ubuntu do Release.
- **Cada tentativa custava uma tag**: o #69 criou o modo de teste, que roda a assinatura oficial sem publicar.

## Resultado

A [v0.1.0](https://github.com/Xtiago87/tanko-reader/releases/tag/v0.1.0) está publicada como "Latest", com o APK assinado pela chave oficial e conferido pelo SHA-256 fixado. A `main` (`5ee1dde`) tem:

- `release.yml` com tag só da `main`, notas do CHANGELOG, conferência de versão e de certificado e o modo de teste;
- `scripts/verify-apk.sh`, rodado também no CI de cada PR;
- `docs/RELEASE.md`, o passo a passo do dono no macOS;
- o README com a instalação direta e pelo Obtainium.

Configuração no GitHub: 3 secrets (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_PASSWORD`) e 2 variáveis (`KEY_ALIAS`, `RELEASE_CERT_SHA256`).

A issue #22 foi fechada. Ficou aberta a #21 (diário). A próxima etapa é o Pós-MVP / v0.2.0.

## Lições

- **Teste no mesmo ambiente do CI.** O script foi validado no macOS e falhou no Ubuntu do runner. Agora ele roda no CI de todo PR.
- **Tenha um modo de teste antes de depender de tag.** Foram três tags e três runs com falha até existir o `publicar=false`, que passou na primeira vez.
- **Autor revisando o próprio PR vale pouco.** A autorrevisão do Codex aprovou sem rodar nada. A revisão de outro modelo achou 5 pontos e testou o APK de verdade. O #68 e o #69 entraram sem revisão nenhuma.
- **Secret mascara qualquer ocorrência do valor nos logs.** Um valor curto e comum, como `tanko`, esconde até o nome do repositório. O que é público (alias, impressão digital do certificado) vai em variável.

## Decisões da fase

Ver [decisoes.md](decisoes.md), entradas D-046 a D-051.
