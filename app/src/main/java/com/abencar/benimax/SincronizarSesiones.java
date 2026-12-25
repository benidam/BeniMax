package com.abencar.benimax;

import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.util.Log;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

final class SincronizarSesiones {
    private static final int TRABAJO = 141;
    private static final Map<String, Task<Boolean>> activos = new HashMap<>();

    static boolean hayInternet(Context contexto) {
        ConnectivityManager red = contexto.getSystemService(ConnectivityManager.class);
        NetworkCapabilities capacidades = red == null ? null : red.getNetworkCapabilities(red.getActiveNetwork());
        return capacidades != null && capacidades.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
    }

    static void activar(Context contexto, String uid) {
        if (!titular(uid) || !hayPendientes(new ColaSesiones(contexto, uid))) return;
        programar(contexto);
        if (hayInternet(contexto)) ejecutar(contexto, uid);
    }

    static void reintentar(Context contexto, String uid) {
        if (!titular(uid)) return;
        ColaSesiones cola = new ColaSesiones(contexto, uid);
        for (SesionPendiente entrada : cola.listar()) {
            if (entrada.estado == SesionPendiente.Estado.PERMISO)
                cola.actualizar(entrada, SesionPendiente.Estado.PENDIENTE);
        }
        activar(contexto, uid);
    }

    private static void programar(Context contexto) {
        JobScheduler trabajos = contexto.getSystemService(JobScheduler.class);
        if (trabajos == null) return;
        JobInfo trabajo = new JobInfo.Builder(TRABAJO, new ComponentName(contexto, SincronizacionSesionesJob.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setBackoffCriteria(30_000, JobInfo.BACKOFF_POLICY_EXPONENTIAL)
                .setPersisted(true)
                .build();
        try {
            if (trabajos.getPendingJob(TRABAJO) == null && trabajos.schedule(trabajo) != JobScheduler.RESULT_SUCCESS) {
                Log.w("BeniMax", "No se pudo programar la sincronización de sesiones");
            }
        } catch (IllegalStateException | SecurityException error) {
            Log.w("BeniMax", "La sincronización se puede intentar al abrir la aplicación", error);
        }
    }

    static synchronized Task<Boolean> ejecutar(Context contexto, String uid) {
        if (!titular(uid)) return Tasks.forResult(false);
        Task<Boolean> activa = activos.get(uid);
        if (activa != null && !activa.isComplete()) return activa;
        Context app = contexto.getApplicationContext();
        ColaSesiones cola = new ColaSesiones(app, uid);
        Task<Boolean> tarea = siguiente(app, uid, cola, cola.listar().iterator());
        activos.put(uid, tarea);
        tarea.addOnCompleteListener(finalizada -> retirarTarea(uid, finalizada));
        return tarea;
    }

    private static synchronized void retirarTarea(String uid, Task<Boolean> tarea) {
        if (activos.get(uid) == tarea) activos.remove(uid);
    }

    private static Task<Boolean> siguiente(Context contexto, String uid, ColaSesiones cola,
                                           Iterator<SesionPendiente> turnos) {
        if (!titular(uid)) return Tasks.forResult(false);
        while (turnos.hasNext()) {
            SesionPendiente entrada = turnos.next();
            if (entrada.estado != SesionPendiente.Estado.PENDIENTE || !cola.contiene(entrada.id)) continue;
            // Una interrupción entre grabar la cola y retirar el borrador es recuperable.
            if (!new BorradorEntreno(contexto, uid).retirar(entrada.id)) return Tasks.forResult(true);
            return enviar(uid, entrada).continueWithTask(tarea -> {
                if (!titular(uid)) return Tasks.forResult(false);
                SesionPendiente.Estado estado = tarea.isSuccessful() ? tarea.getResult() : clasificar(tarea.getException());
                if (estado == SesionPendiente.Estado.PENDIENTE) return Tasks.forResult(true);
                cola.actualizar(entrada, estado);
                return siguiente(contexto, uid, cola, turnos);
            });
        }
        return Tasks.forResult(hayPendientes(cola));
    }

    private static Task<SesionPendiente.Estado> enviar(String uid, SesionPendiente entrada) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        DocumentReference destino = db.collection("usuarios").document(uid)
                .collection("sesiones").document(entrada.id);
        return db.runTransaction(transaccion -> {
            if (!titular(uid)) throw new FirebaseFirestoreException("La cuenta ha cambiado",
                    FirebaseFirestoreException.Code.CANCELLED);
            DocumentSnapshot anterior = transaccion.get(destino);
            SesionPendiente.Estado resultado = entrada.comparar(anterior.getData());
            if (resultado == SesionPendiente.Estado.PENDIENTE) {
                transaccion.set(destino, entrada.datos);
                return null;
            }
            return resultado;
        });
    }

    static boolean hayPendientes(ColaSesiones cola) {
        for (SesionPendiente entrada : cola.listar()) {
            if (entrada.estado == SesionPendiente.Estado.PENDIENTE) return true;
        }
        return false;
    }

    private static SesionPendiente.Estado clasificar(Exception error) {
        if (error instanceof FirebaseFirestoreException) {
            switch (((FirebaseFirestoreException) error).getCode()) {
                case PERMISSION_DENIED:
                case UNAUTHENTICATED: return SesionPendiente.Estado.PERMISO;
                case INVALID_ARGUMENT:
                case FAILED_PRECONDITION:
                case OUT_OF_RANGE: return SesionPendiente.Estado.RECHAZADA;
                default: break;
            }
        }
        return SesionPendiente.Estado.PENDIENTE;
    }

    private static boolean titular(String uid) {
        return uid != null && uid.equals(FirebaseAuth.getInstance().getUid());
    }

    private SincronizarSesiones() {}
}
