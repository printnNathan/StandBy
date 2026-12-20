# Política de Privacidade — StandBy for Android

**Última atualização:** 20 de dezembro de 2026  
**Desenvolvedor:** Nathan  
**Contato:** nathanferreira2222@gmail.com

---

## 1. Resumo (Privacy-First)
O **StandBy** foi projetado com privacidade em primeiro lugar. **Não coletamos, vendemos, armazenamos em servidores externos nem compartilhamos dados pessoais dos usuários.** Todo o processamento de sensores, preferências, fotos, mídia e notificações acontece **100% localmente no seu dispositivo**.

## 2. Dados e Permissões Utilizadas

### a) Fotos selecionadas pelo usuário (Android Photo Picker)
* O app utiliza exclusivamente o **Photo Picker nativo do Android** (`PickMultipleVisualMedia`), sem solicitar acesso amplo à galeria (`READ_MEDIA_IMAGES`).
* As fotos escolhidas voluntariamente são copiadas apenas para o armazenamento privado local do aplicativo (`filesDir`) para exibição offline no modo **Fotos** e podem ser apagadas a qualquer momento tocando em **Limpar Fotos**.

### b) Sensores do dispositivo e bateria
* Acelerômetro/gravidade, sensor de luminosidade (`TYPE_LIGHT`) e estado de carregamento são lidos **exclusivamente em memória local** para detectar quando o aparelho está carregando na horizontal e ajustar o brilho suavemente em ambientes escuros. Nenhum dado de sensor é gravado ou enviado para a internet.

### c) Acesso a Notificações e Mídia (Opcional — `NotificationListenerService`)
* Usado opcionalmente apenas quando o usuário ativa **Música ao Vivo e Alertas** nas configurações do Android.
* Permite exibir metadados da música tocando no momento (capa, título, artista e controles de reprodução) e banners temporários de notificações na tela do StandBy.
* **Nenhum conteúdo de notificação é salvo em disco ou transmitido para terceiros.** O usuário pode ativar o modo **Privacidade na tela bloqueada** para ocultar o texto das mensagens enquanto o aparelho estiver travado.

### d) Internet — Clima ao Vivo (`INTERNET`)
* Quando o widget de Clima está ativo, o aplicativo envia apenas a **cidade/coordenadas escolhidas manualmente pelo usuário** para a API pública **Open-Meteo** (`api.open-meteo.com` e `geocoding-api.open-meteo.com`) para obter temperatura e condição climática. O app **não** solicita nem coleta localização GPS.

### e) Exibir sobre outros apps (`SYSTEM_ALERT_WINDOW`)
* Usado exclusivamente para permitir que o modo StandBy seja exibido automaticamente sobre a tela de bloqueio quando o celular está carregando na horizontal.

## 3. Exclusão de Dados
Todas as preferências e fotos locais podem ser removidas instantaneamente limpando os dados do aplicativo nas configurações do Android ou desinstalando o **StandBy**.

## 4. Alterações nesta Política
Eventuais atualizações futuras serão publicadas nesta mesma página com a data de revisão atualizada.

---

## English Summary
**StandBy for Android** processes all sensor readings, preferences, photos, media playback controls, and live notification banners **100% locally on-device**. No personal data is collected, tracked, sold, or shared with third parties. Optional weather lookups query Open-Meteo using only the user's manually chosen city (no GPS permission is requested). Contact: `nathanferreira2222@gmail.com`.
