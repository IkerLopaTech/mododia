const { onDocumentWritten, onDocumentCreated } = require("firebase-functions/v2/firestore");
const { initializeApp } = require("firebase-admin/app");
const { getFirestore } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");

initializeApp();
const db = getFirestore();

const ROTULOS = {
  NAO_SILABICO: "Não silábico 🔇",
  MONOSSILABICO: "Monossilábico 💬",
  TAGARELA: "Tagarela 🗣️",
};

async function enviarParaPar(casalId, meuUid, dados) {
  const casalSnap = await db.doc(`casais/${casalId}`).get();
  const casal = casalSnap.data();
  if (!casal) return;

  const alvoUid = casal.usuarioA === meuUid ? casal.usuarioB : casal.usuarioA;
  if (!alvoUid) return;

  const alvoSnap = await db.doc(`usuarios/${alvoUid}`).get();
  const token = alvoSnap.get("fcmToken");
  if (!token) return;

  await getMessaging().send({ token, data: dados });
}

// statusHoje/{casalId_data}/usuarios/{uid} — notifica o par quando o status muda
exports.notificarMudancaStatus = onDocumentWritten(
  "statusHoje/{chave}/usuarios/{uid}",
  async (event) => {
    const chave = event.params.chave; // "casal_ABC123_2026-12-14"
    const uidAutor = event.params.uid;
    const casalId = chave.substring(0, chave.lastIndexOf("_"));

    const after = event.data && event.data.after ? event.data.after.data() : null;
    if (!after || !after.estado) return;

    // ignora escritas sem mudança de estado
    const before = event.data.before && event.data.before.exists
      ? event.data.before.data()
      : null;
    if (before && before.estado === after.estado && before.nota === after.nota) return;

    const autorSnap = await db.doc(`usuarios/${uidAutor}`).get();
    const estilo = autorSnap.get("estilo") || "MULHER";
    const ehMenino = estilo === "HOMEM";
    const pronome = ehMenino ? "Ele" : "Ela";
    const autor = autorSnap.get("nome") || pronome;
    const rotulo = ROTULOS[after.estado] || after.estado;

    await enviarParaPar(casalId, uidAutor, {
      tipo: "status",
      titulo: `${autor} atualizou 💞`,
      corpo: `${pronome} está: ${rotulo}${after.nota ? ` — “${after.nota}”` : ""}`,
      nome: autor,
      estilo: estilo,
      estado: after.estado,
      nota: after.nota || "",
    });
  }
);

// casais/{casalId}/tarefas/{tarefaId} — notifica o par quando uma tarefa é criada
exports.notificarNovaTarefa = onDocumentCreated(
  "casais/{casalId}/tarefas/{tarefaId}",
  async (event) => {
    const casalId = event.params.casalId;
    const tarefa = event.data ? event.data.data() : null;
    if (!tarefa || !tarefa.criadoPor) return;

    // descobre o uid do criador pelo nome (criadoPor salva o nome no app)
    const usuariosSnap = await db.collection("usuarios")
      .where("casalId", "==", casalId).get();
    const criadorDoc = usuariosSnap.docs.find(
      (u) => u.get("nome") === tarefa.criadoPor
    );
    if (!criadorDoc) return;

    const estilo = criadorDoc.get("estilo") || "MULHER";
    const posse = estilo === "HOMEM" ? "dele" : "dela";

    const data = tarefa.dataHoraMillis
      ? new Date(tarefa.dataHoraMillis).toLocaleString("pt-BR", {
          weekday: "short", day: "numeric", month: "short",
          hour: "2-digit", minute: "2-digit",
        })
      : "sem data";

    await enviarParaPar(casalId, criadorDoc.id, {
      tipo: "tarefa",
      titulo: `Nova tarefa ${posse} 💞`,
      corpo: `${tarefa.criadoPor} criou “${tarefa.titulo}” para ${data}`,
      estilo: estilo,
    });
  }
);

// casais/{casalId}/alarmes/{alarmeId} — toca o alarme remoto no celular do par
exports.enviarAlarme = onDocumentCreated(
  "casais/{casalId}/alarmes/{alarmeId}",
  async (event) => {
    const casalId = event.params.casalId;
    const alarmeId = event.params.alarmeId;
    const alarme = event.data ? event.data.data() : null;
    if (!alarme || !alarme.deUid) return;

    const casalSnap = await db.doc(`casais/${casalId}`).get();
    const casal = casalSnap.data();
    if (!casal) return;

    const alvoUid = casal.usuarioA === alarme.deUid ? casal.usuarioB : casal.usuarioA;
    if (!alvoUid || alvoUid === alarme.deUid) return;

    // Anti-rajada: se dois alarmes chegarem quase juntos, só o mais novo toca.
    const recentes = await db
      .collection(`casais/${casalId}/alarmes`)
      .orderBy("criadoEm", "desc")
      .limit(2)
      .get();
    if (!recentes.empty && recentes.docs[0].id !== alarmeId) {
      const tAtual = Number(alarme.criadoEm) || 0;
      const tMaisNovo = Number(recentes.docs[0].get("criadoEm")) || 0;
      if (tMaisNovo - tAtual < 10000) return;
    }

    const alvoSnap = await db.doc(`usuarios/${alvoUid}`).get();
    const token = alvoSnap.get("fcmToken");
    if (!token) return;

    const autorSnap = await db.doc(`usuarios/${alarme.deUid}`).get();
    const deNome = alarme.deNome || autorSnap.get("nome") || "";

    await getMessaging().send({
      token,
      data: {
        tipo: "alarme",
        deNome: String(deNome),
        alarmeId: String(alarmeId),
        criadoEm: String(alarme.criadoEm || Date.now()),
      },
      android: {
        priority: "high",
        ttl: 60 * 1000,
      },
    });
  }
);
