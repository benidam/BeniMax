const test = require("node:test");
const assert = require("node:assert/strict");
const { eliminarCuenta, autenticacionReciente } = require("./borrado");

test("solo acepta un instante de autenticación reciente y válido", () => {
    const ahora = 1_800_000_000_000;
    assert.equal(autenticacionReciente(1_800_000_000, ahora), true);
    assert.equal(autenticacionReciente(1_799_999_700, ahora), true);
    assert.equal(autenticacionReciente(1_799_999_699, ahora), false);
    assert.equal(autenticacionReciente(1_800_000_001, ahora), false);
    assert.equal(autenticacionReciente("1800000000", ahora), false);
    assert.equal(autenticacionReciente(null, ahora), false);
});

test("un fallo del borrado de datos conserva la cuenta para el reintento", async () => {
    const llamadas = [];
    const db = {
        collection(nombre) {
            return {
                where: () => ({ limit: () => ({ get: async () => ({ empty: true }) }) }),
                doc: id => nombre + "/" + id,
            };
        },
        async recursiveDelete(ruta) {
            llamadas.push(ruta);
            if (llamadas.length === 1) throw Error("Fallo transitorio");
        },
    };
    const auth = { deleteUser: async uid => llamadas.push("auth/" + uid) };
    await assert.rejects(eliminarCuenta(db, auth, "titular", null), /Fallo transitorio/);
    assert.deepEqual(llamadas, ["usuarios/titular"]);
    await eliminarCuenta(db, auth, "titular", null);
    assert.deepEqual(llamadas, ["usuarios/titular", "usuarios/titular", "auth/titular"]);
});
