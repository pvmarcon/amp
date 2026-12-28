# Assinatura de APK e Releases do `amp`

Este guia explica como configurar a assinatura permanente dos APKs de release do **amp**, como funciona o versionamento para atualizações suaves (*in-place*) no Android e como o atualizador interno descobre e valida novas versões no GitHub Releases.

---

## 1. Por que a assinatura, o `applicationId` e o `versionCode` importam?

O Android só permite instalar uma atualização por cima de uma versão já instalada (preservando login, fila de reprodução, cache offline e preferências do usuário) quando **três condições** são satisfeitas simultaneamente:

1. **Mesmo `applicationId`**: o pacote do app permanece fixo em `com.pvmarcon.amp`.
2. **Mesma chave de assinatura**: o certificado do APK novo deve ser exatamente o mesmo usado no APK instalado. Se a chave mudar, o instalador do Android aborta com **`INSTALL_FAILED_UPDATE_INCOMPATIBLE`**, exigindo desinstalar o app antes (o que apaga todos os dados locais).
3. **`versionCode` estritamente crescente (monotônico)**: o novo APK precisa ter um `versionCode` maior que o da versão instalada; caso contrário, o Android recusa a atualização com **`INSTALL_FAILED_VERSION_DOWNGRADE`**.

### Cálculo do `versionCode` no workflow de Release

O workflow [`.github/workflows/release.yml`](../.github/workflows/release.yml) calcula o `versionCode` a partir do SemVer (`MAJOR.MINOR.PATCH`) usando a fórmula:

```text
versionCode = MAJOR * 100000 + MINOR * 1000 + PATCH * 10
```

Exemplos:

| Tag / `versionName` | `versionCode` |
| --- | --- |
| `v0.0.1` (`0.0.1`) | `10` |
| `v0.1.0` (`0.1.0`) | `1000` |
| `v0.1.1` (`0.1.1`) | `1010` |
| `v0.2.0` (`0.2.0`) | `2000` |
| `v1.0.0` (`1.0.0`) | `100000` |
| `v1.2.3` (`1.2.3`) | `102030` |

Caso o `versionName` não siga o padrão numérico `X.Y.Z`, o workflow usa o fallback `1000 + github.run_number`, garantindo continuidade crescente.

---

## 2. Gerando o keystore permanente de release

> **Importante:** gere o keystore **uma única vez** na sua máquina local, faça backup seguro (ex.: gerenciador de senhas ou cofre criptografado) e **nunca** faça commit do arquivo `release.jks` no repositório Git.

Execute o comando abaixo (JDK 21 / `keytool`):

```bash
keytool -genkeypair \
  -v \
  -keystore release.jks \
  -storetype PKCS12 \
  -keyalg RSA \
  -keysize 4096 \
  -validity 10000 \
  -alias amp-release
```

O `keytool` solicitará:
- A senha do keystore (`RELEASE_KEYSTORE_PASSWORD`)
- A senha da chave (`RELEASE_KEY_PASSWORD` — em PKCS12 normalmente igual à senha do keystore)
- Seus dados de identificação (CN, OU, O, cidade, estado, país)

---

## 3. Codificando o keystore em Base64

Converta o arquivo `release.jks` para uma única linha em Base64:

- **Linux:**
  ```bash
  base64 -w 0 release.jks > release.jks.base64
  ```
- **macOS:**
  ```bash
  base64 -i release.jks | tr -d '\n' > release.jks.base64
  ```

Copie todo o conteúdo de `release.jks.base64` e apague o arquivo temporário `.base64` após salvar o secret.

---

## 4. Configurando os 4 GitHub Secrets

No GitHub, acesse **Settings → Secrets and variables → Actions → New repository secret** no repositório `pvmarcon/amp` e cadastre os 4 secrets abaixo:

| Secret | Descrição |
| --- | --- |
| `RELEASE_KEYSTORE_BASE64` | Conteúdo Base64 do arquivo `release.jks` (sem quebras de linha). |
| `RELEASE_KEYSTORE_PASSWORD` | Senha do keystore definida no `keytool`. |
| `RELEASE_KEY_ALIAS` | Alias da chave (ex.: `amp-release`). |
| `RELEASE_KEY_PASSWORD` | Senha da chave privada associada ao alias. |

### Comportamento de fallback antes da configuração dos secrets

Se `RELEASE_KEYSTORE_BASE64` ainda não estiver configurado, o workflow `release.yml` não falha: ele assina o APK usando um keystore de fallback (`keystore/dev-release.jks`, se presente no repositório, ou gerado durante o job) e exibe um aviso no **Step Summary** do GitHub Actions lembrando de configurar os 4 secrets permanentes.

> **Atenção:** ao migrar de um APK assinado com o fallback para o primeiro APK assinado com o keystore permanente, será necessária **uma única desinstalação manual** antes da instalação. A partir daí, todas as atualizações futuras serão *in-place* e sem perda de dados.

---

## 5. Como publicar uma nova release

### Opção A — Via tag Git (recomendado)

```bash
git tag v0.1.0
git push origin v0.1.0
```

Qualquer tag no formato `v*.*.*` dispara automaticamente o workflow [`.github/workflows/release.yml`](../.github/workflows/release.yml).

### Opção B — Manualmente via GitHub Actions (`workflow_dispatch`)

1. Acesse a aba **Actions → Release → Run workflow**.
2. Opcionalmente informe `version_name` (ex.: `0.1.0`). Se ficar em branco, será usada a versão `0.1.<run_number>`.

O pipeline executa os testes unitários (`testDebugUnitTest`), compila e assina o APK (`assembleRelease`), renomeia o artefato para `amp-<versão>.apk`, gera `amp-<versão>.apk.sha256` e cria a GitHub Release com notas geradas automaticamente.

---

## 6. Como funciona o atualizador interno (in-app updater)

O aplicativo `amp` verifica e instala atualizações diretamente a partir do GitHub Releases seguindo este fluxo:

1. **Descoberta da versão mais recente**: consulta o endpoint público da API do GitHub:
   ```text
   https://api.github.com/repos/pvmarcon/amp/releases/latest
   ```
2. **Comparação de versão**: compara a `tag_name` / versão da release com a versão instalada no dispositivo (`BuildConfig.VERSION_NAME` / `VERSION_CODE`).
3. **Download dos artefatos**: quando há uma versão mais nova, localiza nos assets da release:
   - `amp-<versão>.apk`
   - `amp-<versão>.apk.sha256`
4. **Verificação de integridade (SHA-256)**: antes de abrir o instalador do Android, o app calcula o hash SHA-256 do APK baixado e compara com o digest esperado em `amp-<versão>.apk.sha256`. Se o hash não coincidir, o arquivo é descartado e a instalação é cancelada.
5. **Instalação in-place**: com o SHA-256 validado, o app expõe o APK via `FileProvider` e aciona o instalador do sistema (`ACTION_VIEW` / `ACTION_INSTALL_PACKAGE`, respeitando a permissão `REQUEST_INSTALL_PACKAGES`). Como o `applicationId` e a chave de assinatura são idênticos e o `versionCode` é maior, o Android atualiza o app preservando todos os dados do usuário.

---

## 7. Contrato com o Gradle (`app/build.gradle.kts`)

O workflow `release.yml` injeta as seguintes propriedades Gradle e variáveis de ambiente para o módulo `app`:

- **Propriedades Gradle (`-P`):**
  - `ampVersionCode` — inteiro positivo estritamente crescente
  - `ampVersionName` — string SemVer sem o prefixo `v` (ex.: `0.1.0`)
- **Variáveis de ambiente:**
  - `AMP_KEYSTORE_PATH` — caminho absoluto do arquivo `.jks`
  - `AMP_KEYSTORE_PASSWORD` — senha do keystore
  - `AMP_KEY_ALIAS` — alias da chave
  - `AMP_KEY_PASSWORD` — senha da chave
