# 🚀 Checklist de Publicação — Google Play Store (StandBy v1.1.0)

Este guia resume exatamente os passos técnicos e regulatórios para publicar o **StandBy** na Google Play Console sem rejeições.

---

## 1. Gerar Keystore de Upload (1 única vez — guarde com segurança!)
```bash
keytool -genkeypair -v -keystore standby-upload.jks -alias standby -keyalg RSA -keysize 2048 -validity 10000
```
> ⚠️ **Nunca** faça commit do arquivo `.jks` no Git (já está protegido no `.gitignore`).

## 2. Compilar o Android App Bundle (`.aab`) Assinado com R8/ProGuard
Defina as variáveis de ambiente (PowerShell) e rode `bundleRelease`:
```powershell
$env:STANDBY_KEYSTORE_PATH = "C:\caminho\seguro\standby-upload.jks"
$env:STANDBY_KEYSTORE_PASSWORD = "<sua-senha>"
$env:STANDBY_KEY_ALIAS = "standby"
$env:STANDBY_KEY_PASSWORD = "<sua-senha>"
.\gradlew.bat bundleRelease
```
Arquivo pronto para upload na Play Console:
`app/build/outputs/bundle/release/app-release.aab`

---

## 3. Declarações na Google Play Console (App Content)

### Política de Privacidade
* Ative **GitHub Pages** no repositório (ou use o link direto do `PRIVACY_POLICY.md` hospedado) e cole a URL em *Política de Privacidade*.

### Segurança dos Dados (Data Safety)
* **Coleta ou compartilha dados de usuário?** → **Não** (tudo é local no dispositivo; apenas a cidade escolhida manualmente consulta Open-Meteo sem identificadores).

### Declaração de Foreground Service (`FOREGROUND_SERVICE_SPECIAL_USE`)
* **Tipo:** `specialUse`
* **Justificativa pronta:** *"The foreground service monitors device charging state and horizontal orientation so the app can automatically wake and display the StandBy clock and widgets over the lock screen while charging, matching desk-stand smart display behavior. Sensors are only registered while the device is plugged into power."*
* **Vídeo curto (15–30s):** grave a tela mostrando o celular sendo plugado na tomada, virado na horizontal e abrindo o StandBy automaticamente.

### Acesso a Notificações (`NotificationListenerService`)
* **Justificativa pronta:** *"Optional user-enabled feature powering the live Now Playing media widget (Spotify, YouTube Music) via MediaSessionManager and temporary minimalist notification banners on the StandBy screen with lockscreen privacy mode. No notification data is stored or transmitted."*

### Identidade & Direitos Autorais (IP)
* Não use as palavras "iPhone", "Apple" ou "iOS" no título ou subtítulo da loja (use termos como *"Modo Em Espera"*, *"Relógio de Mesa OLED"*, *"Smart Display ao Carregar"*).

### Teste Fechado (Contas Pessoais Novas)
* Suba o `.aab` na faixa **Teste fechado (Closed Testing)**, convide 12 testadores por 14 dias consecutivos e, após a aprovação, promova para **Produção**.
