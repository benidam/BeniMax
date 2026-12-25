const assert = require("node:assert/strict");
const { randomUUID } = require("node:crypto");
const { createRequire } = require("node:module");
const firebaseRequire = createRequire(require.resolve("../functions/package.json"));
const { initializeApp } = firebaseRequire("firebase-admin/app");
const { getAuth } = firebaseRequire("firebase-admin/auth");
const { getFirestore } = firebaseRequire("firebase-admin/firestore");

const proyecto = "demo-benimax";
const authHost = "127.0.0.1:19699";
const firestoreHost = "127.0.0.1:18666";
assert.equal(process.env.FIREBASE_AUTH_EMULATOR_HOST, authHost);
assert.equal(process.env.FIRESTORE_EMULATOR_HOST, firestoreHost);
initializeApp({ projectId: proyecto });
const auth = getAuth();
const db = getFirestore();

async function pedir(token, datos) {
    const headers = { "Content-Type": "application/json" };
    if (token) headers.Authorization = "Bearer " + token;
    return fetch("http://127.0.0.1:19501/" + proyecto + "/europe-west1/solicitarBorradoCuenta", {
        method: "POST", headers, body: JSON.stringify({ data: datos }),
    });
}

async function ejecutar() {
    const id = randomUUID().slice(0, 8);
    const uid = "eliminar-" + id;
    const otro = "conservar-" + id;
    const email = uid + "@example.test";
    const password = "Clave de prueba ejercicio 132";
    await auth.createUser({ uid, email, password });
    await auth.createUser({ uid: otro });

    const vinculo = uid + "~" + otro;
    const rutas = {
        ["usuarios/" + uid + "/rutinas/a/series/uno"]: { reps: 8 },
        ["usuarios/" + uid + "/pesos/uno"]: { pesoGramos: 72500 },
        ["usuarios/" + uid + "/sesiones/uno"]: { uid },
        ["usuarios/" + uid + "/ejercicios_personales/uno"]: { nombre: "Ejercicio propio" },
        ["usuarios/" + uid + "/favoritos_ejercicios/uno"]: { nombre: "Favorito" },
        ["usuarios/" + otro + "/rutinas/copia"]: { nombre: "Copia independiente", origenPropuesta: vinculo + "/prop" },
        ["codigos_amigos/" + uid]: { uid },
        ["codigos_amigos/" + otro]: { uid: otro },
        ["amistades/" + uid]: { origen: otro, destino: uid },
        ["invitaciones/" + uid]: { entrenador: uid },
        ["vinculos/" + vinculo]: { entrenador: uid, cliente: otro },
        ["vinculos/" + vinculo + "/propuestas/prop"]: { nombre: "Propuesta" },
        ["vinculos/" + vinculo + "/compartidas/compartida"]: { observacion: "Sesión compartida" },
        ["catalogo_ejercicios/" + id]: { nombre: "Catálogo compartido" },
    };
    await Promise.all(Object.entries(rutas).map(([ruta, campos]) => db.doc(ruta).set(campos)));

    const inicio = await fetch("http://" + authHost + "/identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=fake-api-key", {
        method: "POST", headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ email, password, returnSecureToken: true }),
    });
    assert.equal(inicio.status, 200);
    const { idToken } = await inicio.json();
    assert.equal((await pedir(null, { confirmacion: true })).status, 401);
    assert.equal((await pedir(idToken, { confirmacion: false })).status, 400);
    const respuesta = await pedir(idToken, { confirmacion: true, uid: otro });
    assert.equal(respuesta.status, 200, await respuesta.clone().text());
    assert.deepEqual((await respuesta.json()).result, { aceptada: true });

    const marcador = db.doc("borrados_cuenta/" + uid);
    for (let i = 0; i < 80; i++) {
        if ((await marcador.get()).get("estado") === "completada") break;
        await new Promise(resolve => setTimeout(resolve, 500));
    }
    assert.equal((await marcador.get()).get("estado"), "completada");
    assert.ok((await marcador.get()).get("expira").toMillis() > Date.now());
    await assert.rejects(auth.getUser(uid), { code: "auth/user-not-found" });
    assert.equal((await auth.getUser(otro)).uid, otro);
    for (const [ruta, datos] of Object.entries(rutas)) {
        const doc = await db.doc(ruta).get();
        if (ruta.endsWith("/rutinas/copia")) assert.deepEqual(doc.data(), { nombre: "Copia independiente" });
        else if (ruta === "codigos_amigos/" + otro || ruta.startsWith("catalogo_ejercicios/")) {
            assert.deepEqual(doc.data(), datos);
        } else assert.equal(doc.exists, false, ruta);
    }
    console.log("OK integración de borrado, aislamiento de la otra cuenta, catálogo y aportaciones compartidas");
}

ejecutar().catch(error => {
    console.error(error);
    process.exitCode = 1;
}).finally(() => db.terminate());
