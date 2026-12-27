# Modo do Dia 💞

Aplicativo Android para casais acompanharem o humor, as tarefas e a localização um do outro em tempo real, com visual pastel, widget de tela inicial, notificações e alarme remoto para acordar o par.

## 📖 Descrição

O **Modo do Dia** conecta duas pessoas por um código de pareamento. A partir daí, cada uma pode compartilhar como está o dia (Não silábico, Monossilábico ou Tagarela), criar tarefas para o casal, chamar o par com um alarme remoto e, opcionalmente, compartilhar sua localização em tempo real. Os dados ficam no Firebase (Firestore + Authentication + Cloud Messaging) e o app funciona sem servidor próprio.

## ✨ Funcionalidades

- **Pareamento por código** — cria um casal (`casal_XXXXXX`) e permite que a outra pessoa entre com o código (máximo 2 pessoas por casal).
- **Status do dia** — humor em três níveis + recado livre, com reset automático a cada novo dia.
- **Tarefas do casal** — criação, atribuição (`ambos`, `usuarioA`, `usuarioB`), recorrência (diária/semanal/mensal) e conclusão.
- **Recados rápidos** — chips de “em reunião”, “estudando”, “trânsito”, “sono”.
- **Notificações** — humor e novas tarefas do parceiro, com textos personalizados pelo perfil (menino/menina) e usando o nome do parceiro.
- **Alarme remoto** — botão **“Acordar [nome do par]”** na aba Hoje: grava `casais/{casalId}/alarmes/{id}`, a Cloud Function envia um push FCM de alta prioridade e o celular do par toca `acorda_monark.mp3` em loop (com vibração e tela cheia) mesmo com o app fechado ou bloqueado. O alarme para pelo botão **“Já acordei”** na notificação/tela cheia, ao descartar a notificação ou sozinho após 5 minutos.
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
- **Cloud Firestore** como banco compartilhado do casal (protegido por `firestore.rules`):
  - `usuarios/{uid}` — perfil, casal e parceiro.
  - `casais/{casalId}` — vínculo dos dois usuários e código (leitura só por ID; listagem proibida).
  - `statusHoje/{casalId}_{yyyy-MM-dd}/usuarios/{uid}` — humor e recado do dia.
  - `casais/{casalId}/tarefas/{id}` — tarefas do casal.
  - `casais/{casalId}/localizacao/{uid}` — última localização compartilhada.
  - `casais/{casalId}/alarmes/{id}` — pedidos de alarme remoto (disparam o push de alta prioridade para o par).
- **DataStore Preferences** para persistência local (`casalId`, nome, preferências e caches).
- **Listeners em tempo real** (`addSnapshotListener`) para status, tarefas e localização enquanto o app está aberto.
- **Repositórios** (`CasalRepository`, `StatusRepository`, `TarefaRepository`, `LocalizacaoRepository`, `PreferenciasRepository`) isolando o acesso ao Firestore/DataStore.

### Segundo plano
- **WorkManager** (`WidgetRefreshWorker`) — verificação periódica a cada 15 minutos para atualizar o widget e notificar novidades, mesmo sem push.
- **Firebase Cloud Messaging** (`ModoDoDiaMessagingService`) — push para status, tarefas e alarme remoto quando o app está fechado.
- **Alarme remoto** (`AlarmeService` + `AlarmeActivity`) — foreground service do tipo `mediaPlayback` que toca `res/raw/acorda_monark.mp3` em loop com `AudioAttributes.USAGE_ALARM`, vibração, wake lock e notificação de categoria alarme com tela cheia e ação “Já acordei”.
- **Alarme remoto (sem Cloud Functions)** — `AlarmeRepository`, `AlarmeWorker` (WorkManager) e listener em tempo real no Firestore.
- **Foreground Service** (`LocationForegroundService`) com notificação persistente e tipo `location`.
- **FusedLocationProviderClient** (`play-services-location`) — atualizações a cada 30 s (mínimo 15 s) com prioridade balanceada.
- **MonitorParceiro** — compara o que já foi visto (`VistoParceiro`, `TarefasVistas`) para notificar apenas novidades e evitar duplicatas.

### Mapas
- **osmdroid** (OpenStreetMap) — mapa ativo, sem API key, com tiles `MAPNIK`, marcador, atribuição OSM e ciclo de vida do `MapView`.
- **Google Maps** — implementação mantida no código, porém **inativa** (flag `USAR_GOOGLE_MAPS = false` em `TrackingScreen.kt`), pois exige chave/billing. Para reativar: configure a chave (veja abaixo), mude a flag para `true` e faça um build novo.
- **Chave do Google Maps** — não fica no repositório. O `AndroidManifest.xml` usa o placeholder `${MAPS_API_KEY}`, preenchido pelo Gradle a partir de `local.properties` (`MAPS_API_KEY=...`), da propriedade Gradle `-PMAPS_API_KEY=...` ou da variável de ambiente `MAPS_API_KEY`. Sem chave, o app compila normalmente (osmdroid continua ativo).

### Permissões
- `INTERNET`, `POST_NOTIFICATIONS`
- `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `ACCESS_BACKGROUND_LOCATION`
- `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_LOCATION`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`
- `VIBRATE`, `WAKE_LOCK`, `USE_FULL_SCREEN_INTENT`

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
    S["Switch de compartilhamento"] --> C{"Consentimento aceito?"}
    C -- "Não" --> D["Dialog de consentimento"]
    D -- "Concordo" --> P
    C -- "Sim" --> P{"Permissões concedidas?"}
    P -- "Não" --> R["Solicita localização<br/>notificações e segundo plano"]
    R --> P
    P -- "Sim" --> SV["LocationForegroundService"]
    SV --> GPS["FusedLocationProviderClient<br/>(30 s / mín. 15 s)"]
    GPS --> FS[("casais/{casalId}/localizacao/{uid}")]
    FS --> LS["Snapshot listener do parceiro"]
    LS --> M["Mapa osmdroid<br/>com marcador"]
    SW["Desparear ou desligar o switch"] --> STOP["Para o serviço, limpa o estado<br/>e marca compartilhando=false"]
```

## 📂 Estrutura do projeto

```
app/src/main/java/com/modododia/app/
├── MainActivity.kt              # Navegação e abas
├── ModoDoDiaApp.kt              # Application, canais e config do osmdroid
├── alarme/
│   ├── AlarmeService.kt         # Toca o áudio/vibração em loop e notificação "Já acordei"
│   └── AlarmeActivity.kt        # Tela cheia do alarme sobre a tela bloqueada
├── data/
│   ├── CasalRepository.kt       # Login, pareamento e perfis
│   ├── StatusRepository.kt      # Humor do dia
│   ├── TarefaRepository.kt      # Tarefas e recorrência
│   ├── LocalizacaoRepository.kt # Localização no Firestore
│   ├── AlarmeRepository.kt      # Cria o alarme remoto no Firestore
│   ├── RastreioPrefs.kt         # Estado local do rastreio e consentimento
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

Para rodar os testes unitários (e o build completo, como no CI):

```bash
./gradlew testDebugUnitTest assembleDebug
```

Para instalar em um dispositivo/emulador conectado:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### Publicar as regras do Firestore

As regras ficam em `firestore.rules` e a configuração em `firebase.json` / `.firebaserc` (projeto `modo-do-dia`). Com o Firebase CLI autenticado (`firebase login`):

```bash
firebase deploy --only firestore:rules
```

As regras liberam:
- leitura por ID de `casais/{casalId}` para entrar com o código (listagem proibida);
- leitura/escrita de tarefas, localização e status apenas para `usuarioA`/`usuarioB` do casal;
- cada usuário só grava a própria localização, o próprio status, o próprio alarme (`deUid == auth.uid`) e o próprio perfil (o parceiro só pode preencher `parceiroUid` com o próprio uid).

### Alarme remoto (sem plano Blaze)

O alarme remoto **não usa Cloud Functions**. O remetente grava o documento em
`casais/{casalId}/alarmes/{id}` e o app do parceiro:

- quando está aberto, escuta em tempo real (Firestore `addSnapshotListener`) e toca na hora;
- quando está fechado/bloqueado, um `AlarmeWorker` (WorkManager, a cada 15 min) consulta
  a subcoleção e toca o áudio localmente, marcando o alarme como processado.

Atraso máximo: até 15 minutos (e pode atrasar mais em restrições severas de bateria/Doze).
Nenhuma Cloud Function é necessária, então funciona no plano gratuito Spark.

### Integração contínua

O workflow `.github/workflows/ci.yml` roda `./gradlew assembleDebug testDebugUnitTest` em pushes para `master` e em pull requests.

## 📱 Como usar

1. Abra o app e digite seu apelido.
2. Escolha o perfil (menino ou menina).
3. Crie um casal e compartilhe o código com seu par — ou entre com o código dele(a).
4. Na aba **Hoje**, selecione seu humor, deixe um recado e use **“Acordar [nome do par]”** quando precisar chamar a atenção do parceiro (confirme no diálogo; o botão “Já acordei” para o alarme no celular dele).
5. Na aba **Tarefas**, crie tarefas para vocês dois.
6. Na aba **Rastreio**, ative o switch para compartilhar sua localização (o mapa mostra onde seu par está).
7. Na aba **Ajustes**, altere o perfil ou despareie.

## 🔐 Privacidade e segurança

- O login é anônimo: nenhum e-mail ou senha é solicitado.
- A localização é opcional: na primeira ativação o app pede consentimento explícito, mantém uma notificação permanente enquanto rastreia e pode ser desligada a qualquer momento.
- Ao **desparear**, o rastreio é interrompido, o serviço em primeiro plano é encerrado, o consentimento é limpo e o parceiro é avisado de que a localização não está mais sendo compartilhada.
- O mapa avisa quando a última localização tem mais de 5 minutos ("pode estar desatualizada").
- As **regras do Firestore** (`firestore.rules`) restringem o acesso aos membros do casal; publique-as com `firebase deploy --only firestore:rules`. O código de pareamento é gerado com `SecureRandom` e sua unicidade é confirmada no Firestore antes de criar o casal.
- O **alarme remoto** só pode ser disparado por quem é membro do casal (`deUid == auth.uid`), tem intervalo mínimo de 10 s no app e anti-rajada na Cloud Function; o áudio toca no máximo por 5 minutos e pode ser interrompido a qualquer momento em “Já acordei”.
- A chave do Google Maps fica fora do repositório (veja “Mapas”). O `google-services.json` contém identificadores públicos do projeto Firebase; não inclua chaves privadas ou keystores no repositório.
- `graphify-out/` (grafo gerado localmente) está no `.gitignore`.

## 🤝 Contribuição

1. Faça um fork do repositório.
2. Crie uma branch para sua feature.
3. Faça commit das alterações.
4. Abra um pull request.
