# Publicar uma versão do TankoReader no macOS

O GitHub Actions assina e publica o APK quando você envia uma tag `v*`. Prepare a chave uma vez e reutilize-a em todas as versões. Os comandos abaixo foram testados no macOS com JDK 21.

## 1. Criar e guardar a chave

Se já existe uma chave oficial, use o arquivo e o alias originais. Para a primeira publicação, execute no Terminal, escolha uma senha forte e responda às perguntas do `keytool`. Os dados do certificado ficam públicos no APK.

```sh
keytool -genkeypair -v -keystore ~/tanko-release.jks -alias tanko \
  -keyalg RSA -keysize 4096 -validity 10000
```

Apesar da extensão `.jks`, o JDK 21 usa PKCS12 por padrão. A chave e o arquivo usam **uma única senha**.

**Faça backup do arquivo `~/tanko-release.jks` e da senha** em locais seguros e separados, fora do repositório. Sem eles, você perde a capacidade de assinar atualizações compatíveis com as instalações existentes. Nunca inclua o arquivo, a senha ou o Base64 em commits, issues ou logs.

## 2. Cadastrar os três secrets

Copie o arquivo em Base64 para a área de transferência, em uma única linha.

```sh
base64 -i ~/tanko-release.jks | tr -d '\n' | pbcopy
```

No repositório do GitHub, abra **Settings → Secrets and variables → Actions → Secrets**. Use **New repository secret** para cada entrada.

| Secret | Valor |
| --- | --- |
| `KEYSTORE_BASE64` | Cole o conteúdo copiado pelo comando acima. |
| `KEYSTORE_PASSWORD` | Senha escolhida no `keytool`. |
| `KEY_PASSWORD` | A mesma senha de `KEYSTORE_PASSWORD`. |

Após colar o Base64, limpe a área de transferência com `pbcopy < /dev/null`.

## 3. Configurar o alias e fixar o certificado oficial

Em **Settings → Secrets and variables → Actions → Variables → New repository variable**, crie `KEY_ALIAS` com o valor `tanko`. O alias é público. Se já existir um secret com esse nome, remova-o depois de criar a variável para evitar que o GitHub mascare o nome do repositório nos logs.

Consulte a chave guardada e informe a senha quando solicitado.

```sh
keytool -list -v -keystore ~/tanko-release.jks -alias tanko
```

Na seção de impressões digitais do certificado, copie apenas o valor após `SHA256:`. Em **Settings → Secrets and variables → Actions → Variables → New repository variable**, crie **`RELEASE_CERT_SHA256`** com esse valor. São 64 dígitos hexadecimais, com ou sem os dois-pontos e em maiúsculas ou minúsculas.

Se já tiver um APK oficial de confiança, também pode consultar o campo `Signer #1 certificate SHA-256 digest` com o `apksigner` do Android SDK Build Tools.

```sh
apksigner verify --print-certs TankoReader-v0.1.0.apk
```

Sem a variável, o workflow para antes de assinar e mostra o comando `keytool`. A comparação ignora espaços, dois-pontos e diferenças entre maiúsculas e minúsculas. Em caso de divergência, o log mostra as duas impressões digitais públicas normalizadas. Se a assinatura for inválida ou o certificado do APK divergir, a publicação falha. Confira a chave e o alias com o backup antes de alterar a variável.

## 4. Testar a assinatura sem publicar

Ao alterar a verificação do APK, teste também no Ubuntu do CI, que roda `scripts/verify-apk.sh` no APK de debug. A extração do certificado pode se comportar de modo diferente no macOS.

Após o merge, execute na pasta do repositório.

```sh
gh workflow run release.yml --ref main -f publicar=false
```

Em **Actions → Release**, abra a execução manual. Com `publicar` desmarcado (padrão), o workflow compila e assina com a chave oficial, verifica o certificado e envia apenas o artefato **TankoReader-release-test**. Dispensa tag e notas de versão. O APK tem assinatura oficial. Confira o resultado antes de enviar a tag.

O commit selecionado precisa pertencer ao histórico da main. Com `publicar=true`, selecione uma tag `v*` já existente. O envio de uma tag `v*` continua publicando automaticamente. Ambos os caminhos de publicação exigem notas e versão correspondente.

Aguarde o sucesso do ensaio e anote o SHA do commit. Antes da tag, o mantenedor instala o APK assinado do ensaio sobre a versão anterior no celular e no tablet, sem desinstalar. Confira biblioteca, progresso e leitura nos dois. Esse teste físico fica para o ensaio da versão, sem exigir instalação a cada PR.

## 5. Enviar a tag após o merge

Só o mantenedor cria e envia a tag. O ensaio não valida a versão. O PR da versão precisa incluir os dois primeiros itens. Confira os três antes da tag.

- em `app/build.gradle.kts`, o novo `versionName` e um `versionCode` maior que o da versão anterior (sem isso, o Android não atualiza o app);
- em [CHANGELOG.md](../CHANGELOG.md), a seção com o título exato `## v` seguido do `versionName`, acima das anteriores. Ela vira o texto da Release.
- o SHA de `origin/main` deve ser o mesmo do ensaio aprovado. Se a `main` mudou depois do ensaio, pare e repita o ensaio da seção 4 no novo commit, inclusive nos dois aparelhos, antes de criar a tag.

Confira o CI e o merge do PR na `main`. No diretório de trabalho da `main`, atualize a branch e confira o commit que vai receber a tag.

```sh
git switch main && git pull --ff-only origin main &&
  git log -1 --oneline origin/main
```

Leia a versão desse commit e confira as notas. O comando deve mostrar o título da versão que você vai publicar.

```sh
VERSAO=$(git show origin/main:app/build.gradle.kts | sed -n 's/.*versionName = "\(.*\)".*/\1/p')
git show origin/main:CHANGELOG.md | grep -Fx "## v$VERSAO"
```

Após aprovar o teste nos dois aparelhos e confirmar os três itens, envie somente a tag dessa versão, no mesmo Terminal.

```sh
git tag "v${VERSAO:?}" origin/main && git push origin "v${VERSAO:?}"
```

O workflow exige que o commit da tag pertença ao histórico da `main`.

## 6. Validar a publicação

1. Acompanhe **Actions → Release** e confira as notas e o arquivo `TankoReader-vX.Y.Z.apk`, com o número da versão, em **Releases**.
2. Instale pelo [download direto ou Obtainium](../README.md#instalar) no celular e no tablet, por cima da versão oficial anterior, e confira se a biblioteca e o progresso continuam. Se precisar desinstalar a versão de teste, você perderá o progresso e as preferências locais.
3. Nos dois aparelhos, confira a versão em **Configurações → Sobre** e abra um PDF e um quadrinho. Se houver uma issue da versão, feche-a manualmente.
