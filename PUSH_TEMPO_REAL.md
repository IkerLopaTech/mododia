# Notificações e segundo plano

## Como funciona hoje (sem servidor, plano Spark)

O app acompanha o parceiro sozinho, sem precisar de Cloud Functions:

| Quando | O que acontece |
|---|---|
| App aberto | Listener do Firestore em tempo real: a tela atualiza na hora |
| A cada ~15 min | `WidgetRefreshWorker` (WorkManager) busca o status e atualiza o widget |
| Ao abrir o app | Checagem imediata e marca o status como "já visto" |

Quando o humor **ou** a mensagem do parceiro mudam, chega uma notificação:

> **Ana atualizou 💞**
> Monossilábico 💬 — “Vim te buscar às 20h”

Regras para não incomodar:
- Não notifica o que a pessoa acabou de ver com o app aberto.
- Não repete a mesma notificação (compara com o último status visto).
- Só notifica mudanças reais de humor/nota; na primeira sincronização fica quieto.

O 15 min é o mínimo que o Android permite para trabalho periódico em segundo
plano. Em Doze (tela apagada por muito tempo) o sistema pode atrasar um pouco.

## Push instantâneo (opcional, exige plano Blaze)

Para notificação **instantânea** mesmo com o app fechado, é preciso um servidor
que envie o FCM. As funções já estão prontas em `functions/`:

| Função | Gatilho | Efeito |
|---|---|---|
| `notificarMudancaStatus` | escrita em `statusHoje/...` | notifica o par + atualiza o widget dele |
| `notificarNovaTarefa` | criação em `casais/{id}/tarefas` | notifica o par da nova tarefa |
| `enviarAlarme` | criação em `casais/{id}/alarmes` | manda push de alta prioridade para o par; o app toca `acorda_monark.mp3` em loop com “Já acordei” |

O app já está 100% pronto para receber (serviço FCM, canal, permissão e toque
para abrir). O **alarme remoto não depende** dessa função: ele é tratado pelo cliente
(WorkManager + listener em tempo real), então funciona no plano Spark.

```bash
cd ~/Área\ de\ trabalho/ModoDoDia/functions
npm install
npm install -g firebase-tools
firebase login
firebase use modo-do-dia
firebase deploy --only functions
```

Enquanto as funções não estiverem publicadas, o app usa a checagem local
descrita acima — funciona igual, só não é instantâneo.
