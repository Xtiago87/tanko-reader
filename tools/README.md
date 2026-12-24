# tools

- [`fixtures/`](fixtures/README.md) — biblioteca sintética de testes e o gerador dela.
- `debug.keystore` — chave que assina os APKs de debug, no CI e em todas as máquinas.

## Chave de debug

| Campo | Valor |
| --- | --- |
| Alias | `androiddebugkey` |
| Senha (arquivo e chave) | `android` |
| SHA-256 | `CA:24:39:7A:0D:3D:64:95:65:CF:12:5E:B4:34:07:62:C3:9D:77:5C:6B:DE:A8:5D:8C:2D:29:1B:CB:EA:5F:FC` |

É uma chave **pública de propósito**, com as credenciais padrão do Android, criada só para este projeto. Ela existe para que qualquer APK de debug atualize outro com `adb install -r`, sem perder pastas nem progresso. O `app/build.gradle.kts` já aponta para ela e não há nada a configurar.

- **Nunca** use esta chave em uma release. Qualquer pessoa pode assinar com ela. A chave oficial fica fora do repositório ([guia de release](../docs/RELEASE.md)).
- Não gere outra no lugar. Trocar a chave obriga todos a desinstalar o app de debug.
- **Só na primeira vez:** um APK de debug assinado com a chave antiga (a de `~/.android` ou a de um CI anterior) precisa ser desinstalado antes, com `adb uninstall dev.tiago.tankoreader`. Isso apaga a biblioteca e o progresso daquele app.
- APK de debug e APK oficial continuam com assinaturas diferentes, então um não atualiza o outro.
