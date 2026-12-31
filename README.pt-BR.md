<p align="center">
  <a href="README.md">English</a> · <strong>Português (Brasil)</strong>
</p>

# amp — Cliente Android Nativo de Música para Navidrome & OpenSubsonic

[![Última Release](https://img.shields.io/github/v/release/pvmarcon/amp?style=flat-square&color=FA2D48)](https://github.com/pvmarcon/amp/releases/latest)
[![CI](https://img.shields.io/github/actions/workflow/status/pvmarcon/amp/ci.yml?branch=main&style=flat-square&label=CI)](https://github.com/pvmarcon/amp/actions/workflows/ci.yml)
[![Plataforma](https://img.shields.io/badge/Android-8.0%2B%20(API%2026%2B)-3DDC84?style=flat-square&logo=android&logoColor=white)](https://github.com/pvmarcon/amp/releases/latest)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.1-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![Rust DSP](https://img.shields.io/badge/Rust-Audio%20DSP%20JNI-DEA584?style=flat-square&logo=rust&logoColor=black)](rust/amp-dsp)

O **amp** é um player de música Android nativo, gratuito e open-source para servidores auto-hospedados **Navidrome** e **OpenSubsonic / Subsonic**, desenvolvido em **Kotlin, Jetpack Compose, AndroidX Media3 (ExoPlayer) e um núcleo de DSP de áudio em Rust (float 32-bit)**.

Projetado com uma **interface Dark-First inspirada no Apple Music**, o `amp` traz uma experiência de streaming moderna para a sua biblioteca pessoal — combinando tema dinâmico baseado na capa do álbum (`DynamicAlbumTheme`), reprodução *gapless* real, downloads offline, transcodificação inteligente por rede, Android Auto, letras sincronizadas (LRC via LRCLIB), motor local de recomendações (*Taste Graph*) e integração nativa com **Soulseek (`slskd`)**.

---

## Principais Recursos

| Categoria | Capacidades |
| :--- | :--- |
| **Motor de Áudio & Reprodução** | Reprodução *gapless* real (lookahead + pré-carregamento de 4 MB da próxima faixa), **DSP nativo em Rust 32-bit float** (modos Dinâmico / Clareza de Estúdio / Loudness), ReplayGain (`-14 LUFS`), Crossfade (`0–10s`), Sleep Timer e persistência da sessão de reprodução ao fechar e reabrir o app |
| **Offline & Transcodificação** | Downloads offline em segundo plano via WorkManager + Room, perfis independentes de transcodificação para Wi-Fi, Dados Móveis e Downloads (`RAW`/`FLAC`, `OPUS`, `MP3`) e modo Somente Offline |
| **Servidor & Conectividade** | **Navidrome** (com resiliência e fallback automático para multi-library `0.6x`), **OpenSubsonic** e API Subsonic, **troca automática entre URL Local e Externa** (rede LAN Wi-Fi vs. domínio remoto) |
| **Interface, Gestos & Tema** | Canvas Dark-First OLED (`#000000`), **Dynamic Album Theme** com contraste WCAG `>= 4.5:1`, gestos de arraste, toque duplo e clique longo no Now Playing, Mini-Player, Listas, Fila e re-toque na barra inferior para voltar ao topo |
| **Letras & Compartilhamento** | **Letras sincronizadas em LRC** (servidor + fallback em cache via **LRCLIB**) em card expansível estilo Spotify com transições suaves; **Cards de Compartilhamento** limpos (Instagram Stories, WhatsApp, compartilhamento nativo) com link opcional `createShare` do Navidrome |
| **Descoberta & Soulseek** | Tela Início editorial, mixes gerados pelo **Taste Graph local**, recomendações externas de artistas/álbuns (Deezer / Last.fm) e busca/download de álbuns via **Soulseek (`slskd`)** em diversos formatos de áudio com filtro opcional de qualidade (como lossless `FLAC`, `MP3`, etc.) |
| **Carro & Ecossistema** | **Android Auto** (`MediaLibraryService` com navegação por Início, Álbuns e Playlists), **Modo Demo** embutido (sem precisar de servidor) e **atualizador automático in-app via GitHub Releases** com verificação SHA-256 |

---

## Por que escolher o amp?

Se você procura um **cliente Navidrome ou OpenSubsonic moderno para Android**, o `amp` foi pensado para unir acabamento visual, fidelidade sonora e fluxos *self-hosted*:

- **Visual Dark-First inspirado no Apple Music:** Tipografia limpa, capas em alta resolução (`1000px` nas telas principais com cache Coil 3 separado por faixa de resolução), gradientes ambientais dinâmicos e navegação gestual fluida.
- **Pacote completo de áudio e offline:** Cache offline, perfis separados de transcodificação, ReplayGain, Android Auto, áudio *gapless* real, troca automática entre endereço local/externo e letras sincronizadas em uma base de código aberta em Kotlin + Rust.
- **Descoberta com Taste Graph e Soulseek (`slskd`):** Vá além de apenas ouvir sua biblioteca descobrindo álbuns relacionados e enviando downloads no formato de áudio de sua preferência diretamente para sua instância `slskd` sem sair do app.
- **Resiliente com Navidrome `0.6x`:** Detecta e contorna automaticamente peculiaridades da API multi-library do Navidrome `0.6x` (`getMusicFolders` vazio / `code 70` em `getArtists`) usando fallbacks via `getAlbumList2` / `search3` e diagnóstico claro na interface.
- **Teste imediato com Modo Demo:** Explore toda a interface, reprodução, temas dinâmicos, letras e descoberta antes mesmo de conectar um servidor.

---

## Servidores e Padrões Suportados

- **Navidrome** (recomendado, incluindo instâncias `0.6x` multi-library e `createShare.view`)
- Servidores compatíveis com **OpenSubsonic** (ex.: **Gonic**, **LMS**, **Airsonic-Advanced**)
- **Subsonic API** (`1.16.1` com autenticação via token + salt)
- **slskd** (opcional — busca de álbuns no Soulseek e envio de downloads em múltiplos formatos com filtros opcionais de qualidade)
- **LRCLIB** (opcional/automático — fallback gratuito e open-source para letras sincronizadas com cache local)

---

## Instalação e Atualizações

1. Baixe o APK assinado mais recente em [**GitHub Releases**](https://github.com/pvmarcon/amp/releases/latest).
2. Instale em qualquer dispositivo com **Android 8.0 (API 26) ou superior**.
3. Abra o **amp** e escolha:
   - Informar a URL, usuário e senha do seu servidor **Navidrome / OpenSubsonic** (opcionalmente adicionando uma **URL Local LAN** para troca automática no Wi-Fi), ou
   - Tocar em **Modo Demo** para testar o app imediatamente sem servidor.
4. Novas versões são notificadas e instaladas diretamente pelo **atualizador in-app** (com validação SHA-256 e assinatura contínua para atualização por cima sem desinstalar).

---

## Arquitetura & Stack Técnica

O `amp` segue **Fluxo Unidirecional de Dados (UDF)** com separação estrita entre `ui`, `domain`, `data` e `player`:

- **Linguagem & UI:** Kotlin `2.1`, Jetpack Compose (Material 3, Strong Skipping Mode), Navigation Compose
- **Áudio & Mídia:** AndroidX Media3 `1.5.1` (`ExoPlayer`, `MediaLibraryService` para Android Auto, OkHttp DataSource)
- **Núcleo DSP Nativo:** Crate Rust ([`rust/amp-dsp`](rust/amp-dsp)) compilado via `cargo-ndk` para JNI (`arm64-v8a`, `armeabi-v7a`, `x86_64`) para processamento de áudio em tempo real 32-bit float
- **Rede & Armazenamento:** Retrofit `2.11`, OkHttp `4.12`, `kotlinx.serialization`, Room `2.6`, Preferences DataStore, WorkManager `2.10`
- **Imagens & Tema:** Coil `3.0` (cache em disco de 150 MB com chaves por faixa de resolução), AndroidX Palette (`Dispatchers.Default`, clamping de contraste WCAG `>= 4.5:1`)
- **Injeção de Dependência:** Dagger Hilt `2.54` + KSP

Para a especificação visual completa, acessibilidade e guia de copywriting, consulte [`DESIGN.md`](DESIGN.md). Para regras de arquitetura e fluxo de engenharia, consulte [`AGENTS.md`](AGENTS.md).

---

## Compilando a partir do Código-Fonte

### Pré-requisitos
- **JDK 17+** (JDK 21 recomendado)
- **Android SDK** (`compileSdk 35`, `minSdk 26`)
- *(Opcional, apenas ao modificar o crate Rust DSP)* **Rust toolchain** + `cargo-ndk` + Android NDK

### Comandos de Build e Testes

```bash
# Executar todos os testes unitários JVM
./gradlew testDebugUnitTest

# Gerar APK de debug
./gradlew assembleDebug
```

```bash
# Opcional: recompilar bibliotecas nativas Rust DSP (.so)
cd rust/amp-dsp
cargo ndk -t armeabi-v7a -t arm64-v8a -t x86_64 -o ../../app/src/main/jniLibs build --release
```

---

## Perguntas Frequentes (FAQ)

### O que é o `amp`?
O `amp` é um cliente Android nativo e open-source para servidores **Navidrome** e **OpenSubsonic**, com visual escuro inspirado no Apple Music, DSP de áudio em Rust, downloads offline, Android Auto, letras sincronizadas e integração com Soulseek (`slskd`).

### O `amp` suporta reprodução offline e transcodificação?
Sim. Você pode baixar álbuns, playlists ou faixas individuais para ouvir offline (WorkManager + Room) e configurar perfis independentes de transcodificação (`RAW`/`FLAC`, `OPUS`, `MP3`, bitrate máximo) para Wi-Fi, Dados Móveis e Downloads.

### O `amp` funciona com Android Auto?
Sim. O `amp` implementa o `MediaLibraryService` do AndroidX Media3, exibindo Início, Álbuns e Playlists diretamente na multimídia do carro.

### O `amp` consegue alternar automaticamente entre meu IP local de casa e o domínio externo?
Sim. Basta cadastrar a URL externa (ex.: `https://musica.seudominio.com`) e a URL local da rede (ex.: `http://192.168.1.50:4533`), e o app alterna automaticamente quando você está no Wi-Fi de casa.

### Como funciona a integração com Soulseek (`slskd`)?
Nos Ajustes, conecte a URL e a API key da sua instância `slskd`. Na aba **Descobrir**, você pode buscar álbuns agrupados por lançamento em diversos formatos de áudio, aplicar filtros opcionais de qualidade (como `FLAC` lossless ou formatos comprimidos) e enviar downloads direto para o seu servidor — inclusive em um toque a partir das recomendações personalizadas.

### O `amp` lembra qual música eu estava ouvindo se eu fechar o app?
Sim. O app salva localmente a fila ativa, a faixa atual, a posição da reprodução, o modo aleatório e a repetição, restaurando a última música no card flutuante (Mini-Player) ao reabrir o aplicativo.
