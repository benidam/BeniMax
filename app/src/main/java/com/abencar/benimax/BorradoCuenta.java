package com.abencar.benimax;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Source;
import com.google.firebase.functions.FirebaseFunctions;
import com.google.firebase.functions.FirebaseFunctionsException;

import java.util.Collections;
import java.util.Map;

final class BorradoCuenta {
    private static final String REGION = "europe-west1";
    private static final String SOLICITUDES = "borrados_cuenta";

    static Task<Boolean> solicitar(String uid) {
        return FirebaseFunctions.getInstance(REGION).getHttpsCallable("solicitarBorradoCuenta")
                .call(Collections.singletonMap("confirmacion", true)).continueWithTask(tarea -> {
                    if (tarea.isSuccessful() && respuestaAceptada(tarea.getResult().getData())) {
                        return Tasks.forResult(true);
                    }
                    Exception fallo = tarea.getException();
                    // Si se perdió la respuesta, comprobar si el servidor ya guardó la solicitud.
                    return solicitudExistente(uid).continueWithTask(consulta ->
                            consulta.isSuccessful() && Boolean.TRUE.equals(consulta.getResult())
                                    ? Tasks.forResult(true)
                                    : Tasks.forException(fallo == null ? new IllegalStateException() : fallo));
                });
    }

    static Task<Boolean> solicitudExistente(String uid) {
        return FirebaseFirestore.getInstance().collection(SOLICITUDES).document(uid)
                .get(Source.SERVER).onSuccessTask(doc -> Tasks.forResult(doc.exists()));
    }

    static boolean respuestaAceptada(Object datos) {
        return datos instanceof Map && Boolean.TRUE.equals(((Map<?, ?>) datos).get("aceptada"));
    }

    static boolean clavePertenece(String clave, String uid) {
        return clave.startsWith(uid + "/");
    }

    static Task<Boolean> cerrarSesion(Context contexto, String uid) {
        FirebaseAuth auth = FirebaseAuth.getInstance();
        String actual = auth.getUid();
        if (actual != null && !uid.equals(actual)) return Tasks.forResult(false);
        try {
            return limpiarDispositivo(contexto, uid);
        } catch (RuntimeException error) {
            return Tasks.forResult(false);
        } finally {
            if (uid.equals(auth.getUid())) auth.signOut();
        }
    }

    private static Task<Boolean> limpiarDispositivo(Context contexto, String uid) {
        AvisosDescanso.cancelar(contexto, uid);
        SharedPreferences perfil = contexto.getSharedPreferences("perfil", Context.MODE_PRIVATE);
        SharedPreferences.Editor borrar = perfil.edit();
        for (String clave : perfil.getAll().keySet()) {
            if (clavePertenece(clave, uid)) borrar.remove(clave);
        }
        boolean borradoPerfil = borrar.commit();
        boolean borradoPlan = contexto.deleteSharedPreferences("plan_" + uid);
        // deleteSharedPreferences puede devolver false si no había un archivo del plan.
        if (!borradoPlan) borradoPlan = contexto.getSharedPreferences("plan_" + uid, Context.MODE_PRIVATE)
                .edit().clear().commit();
        boolean borradoCola = new ColaSesiones(contexto, uid).borrarCuenta();
        boolean borradoLocal = borradoPerfil && borradoPlan && borradoCola;
        new BorradorEntreno(contexto, uid).borrarDatosCuenta();
        FotoPerfil.archivo(contexto, uid).delete();
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        return db.terminate().onSuccessTask(ignorado -> db.clearPersistence())
                .continueWith(tarea -> borradoLocal && tarea.isSuccessful());
    }

    static int mensaje(Exception error) {
        if (error instanceof FirebaseNetworkException) return R.string.cuenta_error_red;
        if (error instanceof FirebaseFunctionsException) {
            switch (((FirebaseFunctionsException) error).getCode()) {
                case UNAUTHENTICATED:
                case FAILED_PRECONDITION: return R.string.cuenta_borrado_reautenticar;
                case NOT_FOUND:
                case UNIMPLEMENTED: return R.string.cuenta_borrado_servicio_no_disponible;
                case DEADLINE_EXCEEDED:
                case UNAVAILABLE: return R.string.cuenta_borrado_incierto;
                default: return R.string.cuenta_borrado_error;
            }
        }
        return ErroresCuenta.mensaje(error, OperacionesCuenta.Accion.ELIMINAR);
    }

    private BorradoCuenta() {}
}
