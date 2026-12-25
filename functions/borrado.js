const TAMANO_LOTE = 100;
const MAXIMA_ANTIGUEDAD_MS = 5 * 60 * 1000;

function autenticacionReciente(segundos, ahora) {
    if (!Number.isSafeInteger(segundos) || segundos <= 0) return false;
    const edad = ahora - segundos * 1000;
    return edad >= 0 && edad <= MAXIMA_ANTIGUEDAD_MS;
}

async function eliminarDocumentos(db, consulta) {
    for (;;) {
        const lote = await consulta.limit(TAMANO_LOTE).get();
        if (lote.empty) return;
        const cambios = db.batch();
        for (const doc of lote.docs) cambios.delete(doc.ref);
        await cambios.commit();
    }
}

async function quitarOrigenDeCopias(db, cliente, vinculo, borrarCampo) {
    const prefijo = vinculo + "/";
    const rutinas = db.collection("usuarios").doc(cliente).collection("rutinas");
    const consulta = rutinas.where("origenPropuesta", ">=", prefijo)
        .where("origenPropuesta", "<", vinculo + "0");
    for (;;) {
        const lote = await consulta.limit(TAMANO_LOTE).get();
        if (lote.empty) return;
        const cambios = db.batch();
        for (const doc of lote.docs) cambios.update(doc.ref, { origenPropuesta: borrarCampo });
        await cambios.commit();
    }
}

async function eliminarVinculos(db, campo, uid, borrarCampo) {
    const consulta = db.collection("vinculos").where(campo, "==", uid).limit(TAMANO_LOTE);
    for (;;) {
        const lote = await consulta.get();
        if (lote.empty) return;
        for (const vinculo of lote.docs) {
            const cliente = vinculo.get("cliente");
            if (campo === "entrenador" && cliente && cliente !== uid) {
                await quitarOrigenDeCopias(db, cliente, vinculo.id, borrarCampo);
            }
            // Conservar la raíz hasta que todos sus descendientes se hayan borrado.
            for (const subcoleccion of await vinculo.ref.listCollections()) {
                await db.recursiveDelete(subcoleccion);
            }
            await vinculo.ref.delete();
        }
    }
}

async function eliminarCuenta(db, auth, uid, borrarCampo) {
    const documentos = [
        ["codigos_amigos", "uid"],
        ["amistades", "origen"],
        ["amistades", "destino"],
        ["invitaciones", "entrenador"],
    ];
    for (const [coleccion, campo] of documentos) {
        await eliminarDocumentos(db, db.collection(coleccion).where(campo, "==", uid));
    }
    await eliminarVinculos(db, "entrenador", uid, borrarCampo);
    await eliminarVinculos(db, "cliente", uid, borrarCampo);
    // La ruta sigue siendo conocida si un intento previo solo borró el documento padre.
    await db.recursiveDelete(db.collection("usuarios").doc(uid));
    try {
        await auth.deleteUser(uid);
    } catch (error) {
        if (error.code !== "auth/user-not-found") throw error;
    }
}

module.exports = { eliminarCuenta, autenticacionReciente };
