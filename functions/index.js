const { initializeApp } = require("firebase-admin/app");
const { getAuth } = require("firebase-admin/auth");
const { getFirestore, FieldValue, Timestamp } = require("firebase-admin/firestore");
const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { onDocumentCreated } = require("firebase-functions/v2/firestore");
const { eliminarCuenta, autenticacionReciente } = require("./borrado");

initializeApp();
const db = getFirestore();
const auth = getAuth();
const region = "europe-west1";
const cola = "borrados_cuenta";
const RETENCION_MS = 2 * 60 * 60 * 1000;

exports.solicitarBorradoCuenta = onCall({ region, maxInstances: 5 }, async (request) => {
    if (!request.auth) throw new HttpsError("unauthenticated", "Se requiere una cuenta autenticada.");
    if (request.data?.confirmacion !== true) {
        throw new HttpsError("invalid-argument", "Se requiere confirmación.");
    }
    const uid = request.auth.uid;
    if (!uid || uid.includes("/") || uid === "." || uid === "..") {
        throw new HttpsError("invalid-argument", "Identidad no válida para esta operación.");
    }
    const instanteAuth = request.auth.token.auth_time;
    if (!autenticacionReciente(instanteAuth, Date.now())) {
        throw new HttpsError("failed-precondition", "Vuelve a autenticarte.", { motivo: "REAUTENTICAR" });
    }
    const solicitud = db.collection(cola).doc(uid);
    if ((await solicitud.get()).exists) return { aceptada: true };
    const cuenta = await auth.getUser(uid).catch(error => {
        if (error.code === "auth/user-not-found") return null;
        throw error;
    });
    if (!cuenta || cuenta.disabled || instanteAuth < Date.parse(cuenta.tokensValidAfterTime) / 1000) {
        throw new HttpsError("unauthenticated", "La sesión ha caducado.");
    }
    // El identificador se toma exclusivamente de la credencial verificada por onCall.
    await db.runTransaction(async tx => {
        if (!(await tx.get(solicitud)).exists) tx.create(solicitud, {
            estado: "pendiente",
            solicitada: FieldValue.serverTimestamp(),
        });
    });
    return { aceptada: true };
});

exports.procesarBorradoCuenta = onDocumentCreated({
    region, document: cola + "/{uid}", retry: true, timeoutSeconds: 540, maxInstances: 3,
}, async (event) => {
    const uid = event.params.uid;
    const solicitud = db.collection(cola).doc(uid);
    const estado = (await solicitud.get()).get("estado");
    if (estado !== "pendiente") return;
    await eliminarCuenta(db, auth, uid, FieldValue.delete());
    await db.runTransaction(async tx => {
        if ((await tx.get(solicitud)).get("estado") === "pendiente") tx.update(solicitud, {
            estado: "completada",
            expira: Timestamp.fromMillis(Date.now() + RETENCION_MS),
        });
    });
});
