# Modo do Dia 💞

Aplicativo Android para casais acompanharem o humor, as tarefas e a localização um do outro em tempo real, com visual pastel, widget de tela inicial e notificações.

## 📖 Descrição

O **Modo do Dia** conecta duas pessoas por um código de pareamento. A partir daí, cada uma pode compartilhar como está o dia (Não silábico, Monossilábico ou Tagarela), criar tarefas para o casal e, opcionalmente, compartilhar sua localização em tempo real. Os dados ficam no Firebase (Firestore + Authentication + Cloud Messaging) e o app funciona sem servidor próprio.

## ✨ Funcionalidades

- **Pareamento por código** — cria um casal (`casal_XXXXXX`) e permite que a outra pessoa entre com o código (máximo 2 pessoas por casal).
- **Status do dia** — humor em três níveis + recado livre, com reset automático a cada novo dia.
- **Tarefas do casal** — criação, atribuição (`ambos`, `usuarioA`, `usuarioB`), recorrência (diária/semanal/mensal) e conclusão.
- **Recados rápidos** — chips de “em reunião”, “estudando”, “trânsito”, “sono”.
- **Notificações** — humor e novas tarefas do parceiro, com textos personalizados pelo perfil (menino/menina).
- **Widget Glance** — mostra o status mais recente do parceiro na tela inicial.
- **Rastreio em tempo real** — mapa OpenStreetMap (osmdroid) com a localização do parceiro, switch de consentimento e serviço em primeiro plano para continuar rastreando com o app fechado.
- **Privacidade** — a localização só é compartilhada quando cada pessoa ativa o switch; o parceiro vê quando o compartilhamento é desligado.

## 🛠️ Métodos e tecnologias aplicados

### Interface
- **Jetpack Compose** com Material 3 e tema pastel customizado (`ui/theme/`).
- Navegação por abas (`NavigationBar`) com estado em `MainActivity` (`Aba.HOJE`, `TAREFAS`, `RASTREIO`, `AJUSTES`).
- Componentes reutilizáveis (`PastelCard`, `PastelPillButton`, `PastelTextField`, `KawaiiHeartDivider`).
- **Glance AppWidget** para o widget da tela inicial.

### Dados e autenticação
- **Firebase Authentication** com login anônimo (`signInAnonymously`).
- **Cloud Firestore** como banco compartilhado do casal:
  - `usuarios/{uid}` — perfil, casal e parceiro.
  - `casais/{casalId}` — vínculo dos dois usuários e código.
  - `casais/{casalId}/status/{uid}` — humor e recado do dia.
  - `casais/{casalId}/tarefas/{id}` — tarefas do casal.
  - `casais/{casalId}/localizacao/{uid}` — última localização compartilhada.
- **DataStore Preferences** para persistência local (`casalId`, nome, preferências e caches).
- **Listeners em tempo real** (`addSnapshotListener`) para status, tarefas e localização enquanto o app está aberto.
- **Repositórios** (`CasalRepository`, `StatusRepository`, `TarefaRepository`, `LocalizacaoRepository`, `PreferenciasRepository`) isolando o acesso ao Firestore/DataStore.

### Segundo plano
- **WorkManager** (`WidgetRefreshWorker`) — verificação periódica a cada 15 minutos para atualizar o widget e notificar novidades, mesmo sem push.
- **Firebase Cloud Messaging** (`ModoDoDiaMessagingService`) — push para status e tarefas quando o app está fechado.
- **Foreground Service** (`LocationForegroundService`) com notificação persistente e tipo `location`.
- **FusedLocationProviderClient** (`play-services-location`) — atualizações a cada 30 s (mínimo 15 s) com prioridade balanceada.
- **MonitorParceiro** — compara o que já foi visto (`VistoParceiro`, `TarefasVistas`) para notificar apenas novidades e evitar duplicatas.

### Mapas
- **osmdroid** (OpenStreetMap) — mapa ativo, sem API key, com tiles `MAPNIK`, marcador, atribuição OSM e ciclo de vida do `MapView`.
- **Google Maps** — implementação mantida no código, porém **inativa** (flag `USAR_GOOGLE_MAPS = false` em `TrackingScreen.kt`), pois exige chave/billing. Para reativar: configure `com.google.android.geo.API_KEY` no `AndroidManifest.xml` e mude a flag para `true`.

### Permissões
- `INTERNET`, `POST_NOTIFICATIONS`
- `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `ACCESS_BACKGROUND_LOCATION`
- `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_LOCATION`

## 🧭 Fluxograma do aplicativo

### Navegação principal

```mermaid
flowchart TD
    A["Abertura do app"] --> B["Login anônimo no Firebase"]
    B --> C{"Existe casal salvo no DataStore?"}
    C -- "Não" --> D["Tela de Pareamento"]
    D --> E["Criar novo casal"]
    D --> F["Entrar com código de 6 caracteres"]
    E --> G["Home — aba Hoje"]
    F --> G
    C -- "Sim" --> G
    G --> H["Aba Tarefas"]
    G --> I["Aba Rastreio"]
    G --> J["Aba Ajustes"]
    H --> K["Criar / concluir tarefas"]
    I --> L["Ativar compartilhamento de localização"]
    J --> M["Perfil, estilo e desparear"]
```

### Dados e notificações

```mermaid
flowchart LR
    U["Ação do usuário<br/>(humor, recado, tarefa)"] --> FS[("Cloud Firestore")]
    FS --> L["Listener em tempo real<br/>(app aberto)"]
    FS --> W["WorkManager<br/>(a cada 15 min)"]
    FS --> FCM["Firebase Cloud Messaging"]
    L --> UI["UI Compose"]
    W --> N["Notificações locais"]
    FCM --> N
    FS --> WG["Widget Glance"]
```

### Rastreio de localização

```mermaid
flowchart TD
    S["Switch de compartilhamento"] --> P{"Permissões concedidas?"}
    P -- "Não" --> R["Solicita localização<br/>notificações e segundo plano"]
    R --> P
    P -- "Sim" --> SV["LocationForegroundService"]
    SV --> GPS["FusedLocationProviderClient<br/>(30 s / mín. 15 s)"]
    GPS --> FS[("casais/{casalId}/localizacao/{uid}")]
    FS --> LS["Snapshot listener do parceiro"]
    LS --> M["Mapa osmdroid<br/>com marcador"]
```

## 📂 Estrutura do projeto

```
app/src/main/java/com/modododia/app/
├── MainActivity.kt              # Navegação e abas
├── ModoDoDiaApp.kt              # Application, canais e config do osmdroid
├── data/
│   ├── CasalRepository.kt       # Login, pareamento e perfis
│   ├── StatusRepository.kt      # Humor do dia
│   ├── TarefaRepository.kt      # Tarefas e recorrência
│   ├── LocalizacaoRepository.kt # Localização no Firestore
│   └── PreferenciasRepository.kt
├── monitor/MonitorParceiro.kt   # Checagem de novidades do parceiro
├── push/                        # FCM e notificações
├── service/                     # Foreground Service de localização
├── ui/                          # Telas Compose (Home, Tarefas, Rastreio, Ajustes)
├── util/                        # Avatares, agenda e código de pareamento
└── widget/                      # Widget Glance + WorkManager
```

## 📦 Requisitos

- Android 8.0+ (API 26+)
- Android Studio com JDK 17
- Projeto Firebase com Authentication (anônimo), Firestore e Cloud Messaging
- Arquivo `app/google-services.json` (já incluído no repositório)

## 🚀 Como compilar

```bash
git clone git@github.com:IkerLopaTech/mododia.git
cd mododia
./gradlew assembleDebug
```

O APK é gerado em `app/build/outputs/apk/debug/app-debug.apk`.

Para instalar em um dispositivo/emulador conectado:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## 📱 Como usar

1. Abra o app e digite seu apelido.
2. Escolha o perfil (menino ou menina).
3. Crie um casal e compartilhe o código com seu par — ou entre com o código dele(a).
4. Na aba **Hoje**, selecione seu humor e deixe um recado.
5. Na aba **Tarefas**, crie tarefas para vocês dois.
6. Na aba **Rastreio**, ative o switch para compartilhar sua localização (o mapa mostra onde seu amor está).
7. Na aba **Ajustes**, altere o perfil ou despareie.

## 🔐 Privacidade e segurança

- O login é anônimo: nenhum e-mail ou senha é solicitado.
- A localização é opcional e só é enviada enquanto o switch estiver ativo.
- Recomenda-se configurar as **regras do Firestore** para permitir leitura/escrita apenas aos membros do casal (`usuarioA`/`usuarioB`).
- O `google-services.json` contém identificadores públicos do projeto Firebase; não inclua chaves privadas ou keystores no repositório.

## 🤝 Contribuição

1. Faça um fork do repositório.
2. Crie uma branch para sua feature.
3. Faça commit das alterações.
4. Abra um pull request.

## 📜 Licença

MIT
