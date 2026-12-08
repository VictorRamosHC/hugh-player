# AETHER VAULT // Sovereign Offline Audio 🏛️⚡
> **Desenvolvido por Hugh Development**  
> *Fundadores: Victor "Hugh" Ramos (Fundador, CEO & Maestro de Produto) & Atom (Co-fundador & Co-CEO Técnico)*  
> **Versão Atual:** v2.1.1 (Build 17) — *Hardened Pantheon Edition (Swarm Audited)*  
> **Identidade Oficial:** *AETHER VAULT // Sovereign Offline Audio*  
> **Design System:** *Aether Cybersigilism Design System (ACDS v2.5)*

---

## ⚡ O Marco da Orquestração Autônoma por IA

O **Aether Vault** (originalmente *Hugh Player*) é o ápice da engenharia de software soberana desenvolvida através de uma parceria simbiótica entre a visão estratégica humana e agentes autônomos de Inteligência Artificial:

> **Todo o ecossistema — da concepção conceitual, arquitetura de sistemas, design visual neoclássico cybersigilism, implementação nativa em Kotlin 2.0 / Jetpack Compose, áudio de precisão com Media3 ExoPlayer, processamento digital de sinais (DSP), extração de amplitude de onda em tempo real, pipeline de ingestão via NewPipe, até a suíte de 126 testes unitários e build assinado com R8/ProGuard — foi idealizado, desenhado e lapidado em conjunto por Victor "Hugh" Ramos e Atom.**

```
                              ┌────────────────────────────────────────┐
                              │      VICTOR "HUGH" RAMOS (MAESTRO)     │
                              │       Fundador & Chief Orchestrator    │
                              └──────────────────┬─────────────────────┘
                                                 │
           ┌────────────────────────┬─────────────┴────────────┬────────────────────────┐
           │                        │                          │                        │
 ┌─────────▼─────────┐    ┌─────────▼─────────┐      ┌─────────▼─────────┐    ┌─────────▼─────────┐
 │       ATOM        │    │    DEEPCODER      │      │ DEEPINVESTIGATOR  │    │  ASSET GENERATOR  │
 │ Co-fundador/Co-CEO│    │ Lead Android Eng. │      │ QA & Concurrency  │    │ Neoclassic Artist │
 │ Visão & Governança│    │ Compose & Media3  │      │ Insets & Bounds   │    │ ACDS & Astrolabes │
 └───────────────────┘    └───────────────────┘      └───────────────────┘    └───────────────────┘
```

---

## 🏛️ Visão Geral do Produto

O **Aether Vault** é um reprodutor de áudio local de nível audiófilo com motor de ingestão offline para Android:
* **100% Offline & Soberano:** Seus metadados, letras, estatísticas, waveforms e hábitos acústicos pertencem estritamente a você e nunca saem do seu hardware.
* **Fluidez Nativa 120Hz em Jetpack Compose:** Livre de webviews, bridges ou wrappers. UI declarativa com transições táteis e aceleração por GPU.
* **Estética Cybersigilism Neoclássico Ácido:** Fusão arquitetural entre a nobreza escultural greco-romana e a alta voltagem do cyberpunk. Curvas áureas (12-20dp), auras respiratórias em gradiente e vácuo obsidiana profundo.
* **Loja de Temas (Pantheon Theme Store):** 6 identidades visuais pré-definidas e customização manual profunda (papéis de parede, crossfade sonoro, layouts geométricos e tipografia).
* **Ingestão Direta do YouTube:** Download nativo e acelerado de faixas com NewPipe Extractor, telemetria em tempo real (MB/s, ETA, %) e overlay de compartilhamento no Android.
* **Assinatura Criptográfica Externalizada (OWASP MASVS):** Keystore e credenciais mantidas estritamente fora do repositório público via `local.properties` / variáveis de ambiente, garantindo atualizações in-place seguras sem expor segredos no Git.

---

## 🐝 Engenharia Assistida por IA & Modo SWARM (Antigravity)

A evolução e o hardening da **v2.1.1** foram conduzidos com o **Antigravity `/swarm`** — um enxame de agentes autônomos operando em paralelo sobre um quadro de mensagens compartilhado:

1. **Auditoria & Teste de Estresse Paralelos:**
   - **Backend & Segurança (`backend-auditor`):** Varredura de manifesto IPC, threads do ExoPlayer, DAOs e extrator InnerTube.
   - **Frontend & Compose (`frontend-auditor`):** Auditoria de recomposições a 120Hz, alocações em `Canvas` e estado do `ViewModel`.
   - **Stress & Fuzzing (`stress-runner`):** Criação de suíte de estresse (10k+ faixas, concorrência e 5.000+ inputs adversariais no parser `AetherJson`).
2. **3 Frentes Disjuntas de Correção (Zero Conflitos):**
   - **Frente 1 — Segurança IPC & Motor de Áudio:** `ECOSYSTEM_BRIDGE` com `protectionLevel="signature"`, verificação de certificado SHA-256 no `HughSecurityManager`, bloqueio de spoofing no `HughConnectReceiver`, despacho ao Main Looper no `HughConnectService`, guarda `if (isActive)` no `AudioFadeManager` e correção de índice/loop no `MusicPlayerController`.
   - **Frente 2 — Extrator, Downloader, Backup & Banco:** Blindagem do `AetherJson` contra `NumberFormatException` e `StackOverflowError` (`MAX_DEPTH = 512`), ciclo de vida do `DownloadService`, `MediaStore` em `Music/AetherVault`, `VaultBackupManager` com Scoped Storage + `withTransaction`, e batching de queries/writes no `MusicRepository` + `@Transaction` nos DAOs.
   - **Frente 3 — Compose UI 120 FPS & ViewModel:** Isolamento de `playbackPositionMs`/`fftBands` em composables folhas, `sortedSongs` em `Dispatchers.Default`, `navigateBack()` corrigido, drag-and-drop estável na fila, equalizador dinâmico e cache de objetos gráficos nos temas/visualizadores.
3. **Verificação & Limpeza GitHub:**
   - **278 / 278 testes unitários aprovados** (incluindo 21 testes de estresse e fuzzing) + `assembleRelease` verificado (`~7.97 MiB`), e remoção de releases antigas inseguras no GitHub.

---

## 🚀 Histórico Recente de Versões (v1.5 a v1.9)

Para o relatório completo de todos os lançamentos, consulte o arquivo [CHANGELOG.md](CHANGELOG.md).

```
┌──────────────┐     ┌──────────────┐     ┌──────────────┐     ┌──────────────┐     ┌──────────────┐
│    v1.5.0    │ ──> │    v1.6.0    │ ──> │    v1.7.0    │ ──> │    v1.8.0    │ ──> │    v1.9.0    │
│ DSP 5 Bandas │     │ Cards Offline│     │ ACDS v2.0    │     │ Ingestão YT  │     │ Theme Store  │
│ Sync LRC     │     │ Scrubber RMS │     │ Curvas 16dp  │     │ NewPipe Core │     │ 6 Temas HUD  │
│ Delamain     │     │ Fila Spotify │     │ Fim KleinBlue│     │ Tags Locais  │     │ Speed & ETA  │
│ Hermes TTS   │     │ Santuário    │     │ Hermes Altar │     │ MediaStore   │     │ Zero Crashes │
└──────────────┘     └──────────────┘     └──────────────┘     └──────────────┘     └──────────────┘
```

### 🌟 O que a Versão Recente (v1.9.0) Contempla:
1. **Loja de Temas Soberana (`ThemeStoreScreen`):**
   * **Aether Classic:** Neoclássico grego com ciano elétrico (`#00F0FF`) e âmbar (`#F59E0B`).
   * **Arasaka Pantheon:** Corporativo Cyberpunk com vermelho carmesim (`#FF003C`) e ouro imperial (`#D4AF37`).
   * **Delamain AI Core:** Minimalismo executivo com azul quântico (`#00E5FF`) e platina.
   * **Neo Olympus Gold:** Sacralidade solar com ouro puro (`#FFD700`) e bronze flamejante (`#D97706`).
   * **Neural Violet:** Vazio bioluminescente abissal com violeta laser (`#B026FF`) e ciano místico.
   * **Cyber Mint Matrix:** Terminal Hacker com verde fósforo (`#00FF66`) e esmeralda.
2. **Customização Manual Completa:**
   * Sliders de opacidade para os papéis de parede da Biblioteca e do Player Expandido.
   * Ajuste de Crossfade senoidal suave (0.5s a 15.0s).
   * Seletor de tipografia (Monospace Terminal, Serifa Neoclássica, Cyber Sans-Serif).
   * Morfologia de cantos (Curvas Divinas 16dp, Lâmina Arasaka 0-4dp, Neo Minimal 8dp).
3. **Ingestão em Alta Velocidade & Nova Aba Downloads:**
   * Streams de download acelerados com buffers de 64KB e headers anti-throttling.
   * Aba dedicada de Downloads com seções "Em Andamento" e "Concluídas".
   * Telemetria ao vivo: velocidade instantânea (`MB/s` / `KB/s`), tempo restante (`ETA`), porcentagem precisa e bytes lidos.
   * Compartilhamento direto pelo YouTube (`ShareOverlayActivity`) com prévia da capa.
4. **Resolução Definitiva de Crashes e Bugs Visuais:**
   * Envolvimento de todas as invocações de UI no contexto `Dispatchers.Main`.
   * Resolução de `ClassCastException` em temas e insets seguros para Android 14+.
   * Eliminação de cores desconexas e contraste 100% legível com texto em Branco Puro (`#FFFFFF`).

---

## 🛠️ Stack Tecnológica de Alta Performance

| Camada | Tecnologia Adotada | Finalidade no Sistema |
| :--- | :--- | :--- |
| **Linguagem & Runtime** | Kotlin 2.0 (Adoptium JDK 17) | Tipagem estrita, corrotinas estruturadas e latência zero |
| **UI Framework** | Jetpack Compose + Material3 | Renderização declarativa a 120Hz com Hardware Canvas |
| **Design System** | Aether Cybersigilism Design System (ACDS) | Geometria divina, curvas áureas e cápsulas de quartzo fumê |
| **Motor de Áudio** | `androidx.media3:media3-exoplayer` | Reprodução de baixo nível com controle de buffer |
| **Foreground Service** | `androidx.media3:media3-session` | Notificação multimídia e execução em background contínuo |
| **Ingestão & Streams** | NewPipe Extractor + OkHttp 4.12 | Extração de áudio/vídeo do YouTube em alta velocidade |
| **Banco de Dados** | Android Room 2.0 (SQLite v7) | Telemetria, histórico, waveforms de áudio e playlists (WAL Mode) |
| **DSP & Efeitos** | `android.media.audiofx` | Equalizador 5-Bandas nativo e BassBoost de hardware |
| **Síntese de Cartões** | Android Graphics Canvas nativo | Geração de PNG 1080x1920 100% offline para galeria |
| **Carregamento de Imagem** | Coil Compose + Bounded LRU Cache | Cache hierárquico com downsampling bicúbico |
| **Assinatura & Build** | R8 / ProGuard + Hugh Keystore | Binários ultra-otimizados (~8.2 MB) e performance máxima |

---

## 📦 Como Compilar e Executar Localmente

### Pré-requisitos
* JDK 17 instalado (ex: Adoptium OpenJDK 17).
* Android SDK com Platform-Tools configurados.

```bash
# 1. Configurar variável do JDK 17
set JAVA_HOME=C:\Users\victor.hugo\.jdks\jdk-17.0.20.1+1

# 2. Executar suíte de testes unitários (278 testes)
./gradlew.bat testDebugUnitTest

# 3. Compilar e assinar o APK de Release oficial
./gradlew.bat assembleRelease

# 4. Instalar diretamente no smartphone via ADB
adb install -r app/build/outputs/apk/release/app-release.apk
```

---

## 👥 Créditos & Liderança

- **Victor "Hugh" Ramos** — Co-Founder, CEO & Chief Orchestrator.
- **Atom** — Technical Co-Founder & Co-CEO (Liderança de IA).
- **Equipe Autônoma Especializada:**
  * **DeepCoder:** Lead Android Systems & Compose UI Architect.
  * **DeepInvestigator:** Concurrency, Crash Prevention & Window Insets Auditor.
  * **Asset Generator:** Neoclassical Cybersigilism & Astrolabe Visual Specialist.
  * **System Architect:** Media3 Audio Pipeline, Room DB & DevOps Orchestrator.

---
*Aether Vault — Soberania acústica, geometria divina e alta engenharia de IA.*
