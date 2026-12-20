<div align="center">

# ⏱️ StandBy for Android

**Engenharia reversa nativa do Modo Em Espera (StandBy) do iOS construída em Kotlin + Jetpack Compose.**

[![Android CI](https://img.shields.io/github/actions/workflow/status/printnNathan/StandBy/android-ci.yml?branch=main&style=for-the-badge&logo=githubactions&logoColor=white&label=Android%20CI)](https://github.com/printnNathan/StandBy/actions/workflows/android-ci.yml)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.3-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![Android](https://img.shields.io/badge/Android-API%2026--36-3DDC84?style=for-the-badge&logo=android&logoColor=black)](https://developer.android.com/)
[![License: MIT](https://img.shields.io/badge/License-MIT-black?style=for-the-badge)](LICENSE)

*Conecte o carregador, vire o celular na horizontal e transforme a tela bloqueada em um smart display OLED interativo — sem precisar abrir o app nem desbloquear o aparelho.*

</div>

---

## 📸 Preview Real (Pixel 10 Pro • OLED Dark)

<table align="center">
  <tr>
    <td align="center" width="50%">
      <img src="docs/screenshots/standby-widgets.png" alt="Modo Widgets Smart Stacks" width="100%" /><br/>
      <sub><b>Modo Widgets (Smart Stacks)</b> — Relógio Analógico + Calendário ao vivo</sub>
    </td>
    <td align="center" width="50%">
      <img src="docs/screenshots/standby-clock-float.png" alt="Relógio Float em Tela Cheia" width="100%" /><br/>
      <sub><b>Relógio Float</b> — Gradiente orgânico + indicadores verticais</sub>
    </td>
  </tr>
  <tr>
    <td align="center" width="50%">
      <img src="docs/screenshots/standby-clock-flip.png" alt="Relógio Flip Retro" width="100%" /><br/>
      <sub><b>Relógio Flip Retro</b> — Cartões mecânicos com animação de troca</sub>
    </td>
    <td align="center" width="50%">
      <img src="docs/screenshots/standby-clock-solar.png" alt="Relógio Solar Glow" width="100%" /><br/>
      <sub><b>Relógio Solar Glow</b> — Aura luminosa minimalista sobre OLED puro</sub>
    </td>
  </tr>
  <tr>
    <td align="center" width="50%">
      <img src="docs/screenshots/standby-photos.png" alt="Modo Fotos e Arte Ambiente" width="100%" /><br/>
      <sub><b>Modo Fotos & Ambiente</b> — Artes procedurais + Android Photo Picker</sub>
    </td>
    <td align="center" width="50%">
      <img src="docs/screenshots/dashboard.png" alt="Painel de Controle e Ativação Automática" width="44%" /><br/>
      <sub><b>Central de Controle</b> — Preview ao vivo, sensores e setup em 1 toque</sub>
    </td>
  </tr>
</table>

---

## 🎯 Sobre o Projeto

Este projeto nasceu como um desafio prático de **engenharia reversa de produto e sistemas Android**: replicar com fidelidade visual e técnica a experiência do **Modo Em Espera (StandBy)** do iOS em dispositivos Android, respeitando as políticas modernas da **Google Play Store** (Android 14–16 / API 36) e priorizando economia de bateria, proteção de telas OLED e fluidez de animações.

---

## ✨ Principais Funcionalidades

### ⚡ Ativação Automática sem Toque (Sobre a Tela Bloqueada)
* **Gatilho por Hardware em Segundo Plano (`StandByMonitorService`):** serviço leve em primeiro plano (`foregroundServiceType="specialUse"`) com consumo praticamente nulo fora da tomada (os sensores de orientação permanecem **desligados** quando desconectado).
* **Despertar Inteligente:** ao conectar o carregador (`AC`, `USB` ou `Sem Fio`) e posicionar o aparelho na horizontal, acorda a tela sobre a tela de bloqueio (`showWhenLocked` + `turnScreenOn`) sem exigir desbloqueio.
* **Proteção Contextual:** opção ativa por padrão para disparar **apenas com a tela bloqueada ou apagada** (evitando interromper vídeos ou jogos na horizontal), além de trava inteligente anti-loop ao fechar manualmente.
* **Saída Fluida Automática:** ao desconectar o carregador ou retornar o aparelho para a vertical, a interface recua suavemente em escala (`1.0 → 0.91`) com *fade-out* até o preto OLED puro antes de encerrar a janela.
* **Integração Nativa com Protetor de Tela (`DreamService`):** implementação oficial da API `DreamService` hospedando Jetpack Compose com `LifecycleOwner`, `SavedStateRegistryOwner` e `ViewModelStoreOwner`.

### 🧩 3 Modos Interativos (Swipe Horizontal `↔`)
1. **Widgets (*Smart Stacks* personalizáveis):** dois painéis translúcidos lado a lado com rolagem vertical independente (`VerticalPager`), **Editor de Pilhas** no Dashboard (escolha e reordene quais widgets ficam à esquerda ou à direita) e **8 widgets interativos**:
   * **Música ao Vivo (*Now Playing*):** capa do álbum, faixa, artista e controles reais (*Play/Pause/Anterior/Próxima*) integrados ao Spotify, YouTube Music e players do Android via `MediaSessionManager`
   * **Clima ao Vivo:** temperatura, condição localizada e máx./mín. via **Open-Meteo** com busca de qualquer cidade do mundo (zero permissão de GPS!)
   * **Relógio Analógico** com ponteiro contínuo
   * **Relógio Digital** em destaque
   * **Calendário mensal** ao vivo com destaque do dia atual
   * **Anel de Bateria** e tipo de carregamento
   * **Timer de Foco** interativo (iniciar, pausar, `±5 min`, resetar direto no modo descanso)
   * **Cronômetro** ao vivo com décimos de segundo
2. **Fotos & Galeria Ambiente:**
   * Integração com o **Android Photo Picker nativo** (`PickMultipleVisualMedia`) com cópia otimizada em armazenamento privado do app e desbloqueio seguro (`requestDismissKeyguard`) quando acionado da tela bloqueada — **sem exigir permissões invasivas de galeria**, 100% aderente às diretrizes da Play Store.
   * Slideshow com *crossfade* e efeito *Ken Burns* suave + 4 artes procedurais animadas em `Canvas`.
3. **10 Relógios em Tela Cheia (Swipe Vertical `↕`):**
   * **Float:** números orgânicos com gradiente e flutuação sutil
   * **Digital Bold:** tipografia tabular de alto contraste com barra de progresso dos segundos
   * **Analógico Studio:** mostrador desenhado em `Canvas` com 60 marcações e complicação de data
   * **Flip Retro:** cartões mecânicos com linha de dobra central e transição vertical animada
   * **Solar Glow:** halo radial luminoso minimalista
   * **World Atlas:** mapa-múndi pontilhado em `Canvas` + fusos ao vivo de Nova York, Londres e Tóquio
   * **Neon Outline:** números vazados com traço arquitetural e brilho ambiente
   * **Chrono Ring:** anéis orbitais concêntricos de segundos e minutos
   * **Editorial Serif:** tipografia serifada clássica com data por extenso
   * **Pixel Matrix:** display LED retrô de matriz 5×7 sobre OLED puro

### 🔔 Alertas Minimalistas & Privacidade na Tela Bloqueada
* **Live Alerts estilo iOS:** banners flutuantes discretos por 6 segundos no topo do StandBy ao receber notificações relevantes (WhatsApp, alarmes, mensagens).
* **Modo Privacidade:** quando o aparelho está bloqueado, oculta automaticamente o conteúdo das mensagens (*"Nova notificação • Desbloqueie para ler"*).

### 🎨 Personalização & Proteção OLED
* **Edição ao Vivo (Toque Longo):** segure a tela dentro do StandBy para alterar entre **7 paletas de cores**, estilo de relógio, formato 24h/AM-PM, segundos, fotos e comportamento noturno.
* **Escurecimento Suave por Sensor de Luz (`TYPE_LIGHT`):** detecção com *debounce* (2,5s) + histerese (evita piscar ao passar a mão) e animação contínua de brilho (`ValueAnimator` de 1,4s) preservando a paleta de cores escolhida (filtro vermelho monocromático disponível como opção).
* **Proteção Anti Burn-in OLED:** fundo `#000000` puro e micro-deslocamento suave (*pixel-shift*) periódico a cada 45 segundos.

---

## 🏗️ Arquitetura & Engenharia Reversa

```mermaid
flowchart LR
    subgraph Hardware["Sensores & Eventos do Sistema"]
        BAT["BatteryManager<br/>(AC / USB / Wireless)"]
        ACC["Gravity / Accelerometer<br/>(Filtro Passa-Baixa + Histerese)"]
        LUX["Light Sensor<br/>(TYPE_LIGHT + Debounce)"]
    end

    subgraph Engine["Core Engine (engine/)"]
        SVC["StandByMonitorService<br/>(Foreground specialUse)"]
        BOOT["StandByBootReceiver<br/>(BOOT_COMPLETED)"]
        TRK["StandBySessionTracker<br/>(Anti-loop & Sync)"]
        DRM["StandByDreamService<br/>(Native Screen Saver)"]
    end

    subgraph Data["Persistência Reativa (data/)"]
        DS["Jetpack DataStore<br/>(Preferences Flow)"]
    end

    subgraph UI["Jetpack Compose UI (ui/)"]
        VM["StandByViewModel<br/>(StateFlow + Timers)"]
        ACT["StandByActivity<br/>(singleInstance + Lockscreen)"]
        DASH["SetupDashboardScreen<br/>(Telemetria + Config)"]
    end

    BAT --> SVC
    ACC --> SVC
    BOOT --> SVC
    SVC <--> TRK
    SVC -->|Wake + Exact Orientation| ACT
    DS --> SVC
    DS --> VM
    BAT --> VM
    ACC --> VM
    LUX --> VM
    VM --> ACT
    VM --> DRM
    VM --> DASH
    ACT <--> TRK
```

### Desafios Técnicos Resolvidos
| Desafio no Android | Solução Implementada |
|---|---|
| **Flash vertical ao acordar sobre a tela de bloqueio** | O `StandByMonitorService` detecta o lado exato (`LANDSCAPE` vs `REVERSE_LANDSCAPE`) e envia via `Intent` antes do primeiro frame; a UI aguarda `maxWidth > maxHeight` em preto `#000000` e realiza *fade-in* com escala suave. |
| **Loop infinito ou disparo único na rotação** | `StandByActivity` isolada em *Task* dedicada (`singleInstance` + `taskAffinity`), histerese nos eixos `X/Y` e sincronização explícita via `StandBySessionTracker` ao retornar para retrato. |
| **Compose dentro de `DreamService`** | Implementação manual de `LifecycleRegistry`, `SavedStateRegistryController` e `ViewModelStore` anexados à `DecorView` e à `ComposeView`. |
| **Consumo de bateria em segundo plano** | Sensores e `PARTIAL_WAKE_LOCK` só são registrados enquanto o dispositivo está efetivamente conectado à energia. |
| **Conformidade e transparência (Google Play)** | Uso do *Photo Picker* oficial (zero `READ_MEDIA_IMAGES`), `DreamService` nativo e política de privacidade explícita; o modo de ativação instantânea usa `SYSTEM_ALERT_WINDOW` + `FOREGROUND_SERVICE_SPECIAL_USE` (sujeito a revisão manual com justificativa e vídeo na Play Console — veja [PLAY_STORE_CHECKLIST.md](docs/PLAY_STORE_CHECKLIST.md)). |
| **Privacidade na tela bloqueada** | Fotos pessoais ocultas por padrão com tela bloqueada segura (opção configurável), alertas com modo privacidade e bloqueio de alterações de configuração sem desbloqueio (`requestDismissKeyguard`). |
| **Qualidade & Regressão (21 testes)** | Suíte combinando JUnit 4 + **Robolectric 4.18** cobrindo ciclo do `StandByMonitorService`, `StandByActivity`, ruído de sensor de luz, classificação de orientação (mesa plana vs suporte vs tablet), revogação de URIs e precisão monotônica do cronômetro. |

---

## 🛠️ Stack Tecnológica

* **Linguagem:** Kotlin 2.3 (Coroutines, StateFlow, CallbackFlow)
* **UI & Animações:** Jetpack Compose, Material 3, `HorizontalPager` / `VerticalPager`, custom `Canvas`, `ValueAnimator`
* **Arquitetura:** MVVM reativo com Unidirectional Data Flow (UDF)
* **Persistência:** Jetpack DataStore Preferences
* **Imagens:** Coil Compose + Android Photo Picker (`ActivityResultContracts.PickMultipleVisualMedia`)
* **Build & Tooling:** Gradle 9.1 (Kotlin DSL + Version Catalog), AGP 9.0, compileSdk 36.1, minSdk 26
* **Testes:** JUnit 4 + Kotlin Coroutines Test + Robolectric 4.18 (testes de Service, Activity e ViewModel em SDK 36)

---

## 📂 Estrutura do Projeto

```text
app/src/main/kotlin/com/standby/clock/
├── MainActivity.kt                      # Painel de controle, permissões guiadas e Photo Picker
├── StandByActivity.kt                   # Tela cheia imersiva sobre lockscreen + animações de brilho/saída
├── data/
│   ├── StandByModels.kt                 # Modelos de estado, paletas, modos, estilos de relógio e sensores
│   └── StandByPreferencesRepository.kt  # Persistência reativa com Jetpack DataStore
├── engine/
│   ├── StandBySensorMonitor.kt          # Flow reativo de bateria, inclinação/ângulo e luminosidade (lux)
│   ├── StandByMonitorService.kt         # Serviço em segundo plano de ativação automática na horizontal
│   ├── StandByDreamService.kt           # Protetor de Tela oficial do Android com Jetpack Compose
│   ├── StandByBootReceiver.kt           # Restauração automática do monitor após reinicialização
│   └── StandBySessionTracker.kt         # Sincronização de sessão e trava anti-loop
└── ui/
    ├── StandByViewModel.kt              # Orquestração de estado, debounce de luz, timer e cronômetro
    ├── dashboard/
    │   └── SetupDashboardScreen.kt      # Dashboard estilo iOS com preview ao vivo e telemetria real
    ├── standby/
    │   ├── StandByExperienceScreen.kt   # Shell principal (3 modos, HUD, personalização por toque longo, OLED)
    │   ├── WidgetsModeScreen.kt         # Smart Stacks interativos (6 widgets)
    │   ├── ClocksModeScreen.kt          # 5 relógios em tela cheia (Float, Digital, Analógico, Flip, Solar)
    │   ├── PhotosModeScreen.kt          # Porta-retratos com galeria nativa e artes procedurais
    │   └── TimeTicker.kt                # Ticker de alta precisão e formatação localizada (pt-BR)
    └── theme/
        └── Theme.kt                     # Tema OLED Dark (#000000) e tipografia
```

---

## 🚀 Como Executar Localmente

### Pré-requisitos
* **Android Studio** (JDK 17 ou 21)
* **Android SDK** com plataforma `android-36.1` (ou ajuste `compileSdk` no `app/build.gradle.kts`)
* Dispositivo físico Android 8.0+ (recomendado para testar sensores reais de carregador, gravidade e luz) ou Emulador

### Compilar e rodar testes
```bash
# Clonar o repositório
git clone https://github.com/printnNathan/StandBy.git
cd StandBy

# Executar testes unitários
./gradlew testDebugUnitTest

# Gerar APK de debug
./gradlew assembleDebug
```

O APK será gerado em `app/build/outputs/apk/debug/app-debug.apk`.

### Configurar no dispositivo (Experiência completa)
1. Instale e abra o **StandBy**.
2. No cartão **Ativação Automática (Igual ao iPhone)**, autorize **Exibir sobre outros apps**.
3. *(Recomendado em dispositivos Samsung One UI / Xiaomi)* Em **Informações do app → Bateria**, selecione **Não restrito**.
4. Bloqueie a tela, conecte o carregador e apoie o celular na horizontal — o StandBy despertará automaticamente sobre a tela bloqueada.

---

## 🗺️ Roadmap & Publicação

- [x] Widget de controle de mídia ao vivo (Spotify / YouTube Music via `NotificationListenerService` + `MediaSessionManager`)
- [x] Widget de previsão do tempo ao vivo (Open-Meteo + busca de cidades sem GPS)
- [x] Editor visual para escolher e reordenar widgets nos *Smart Stacks*
- [x] Alertas minimalistas de notificações com modo privacidade na tela bloqueada
- [x] Ícone adaptativo customizado, GitHub Actions CI, build `.aab` com R8/ProGuard, [Política de Privacidade](PRIVACY_POLICY.md) e [Checklist Play Store](docs/PLAY_STORE_CHECKLIST.md)
- [ ] Suporte opcional a widgets de terceiros do Android (`AppWidgetHost`)
- [ ] Publicação oficial na Google Play Store (Teste Fechado → Produção)

---

## 📄 Licença

Distribuído sob a licença MIT. Consulte [LICENSE](LICENSE) para mais informações.

---

<div align="center">
Desenvolvido por <strong>Nathan</strong> • Kotlin & Jetpack Compose
</div>
