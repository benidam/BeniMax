package com.abencar.benimax;

import android.content.Context;
import android.os.SystemClock;

import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

// La escritura sigue vinculada al entrenamiento si Android recrea la pantalla.
public class RegistroSeries extends ViewModel {
    Entrenamiento entrenamiento;
    BorradorEntreno archivo;
    boolean terminado;

    boolean persistir() {
        return terminado || archivo.guardar(entrenamiento);
    }

    void retirar() {
        terminado = true;
        archivo.retirar(entrenamiento.id);
    }

    // Al morir el proceso, el SDK mantiene su cola. Nunca reenviar a ciegas.
    void comprobarSerie() {
        Entrenamiento e = entrenamiento;
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        DocumentReference ref = db.collection("usuarios").document(e.uid).collection("rutinas")
                .document(e.rutinaId).collection("series").document(e.claveSerie());
        db.waitForPendingWrites().onSuccessTask(v -> ref.get(com.google.firebase.firestore.Source.CACHE))
                .addOnCompleteListener(t -> {
                    if (terminado || !e.uid.equals(FirebaseAuth.getInstance().getUid())) return;
                    DocumentSnapshot d = t.isSuccessful() ? t.getResult() : null;
                    resolver(d != null && d.exists() && !d.getMetadata().hasPendingWrites()
                            && datosSerie(e, e.pendiente).equals(d.getData()));
                });
    }
    final MutableLiveData<Boolean> resultado = new MutableLiveData<>();
    enum Cierre { GUARDADA_LOCAL, ERROR }
    final MutableLiveData<Cierre> cierre = new MutableLiveData<>();

    void finalizar(Context contexto, String nombre) {
        Entrenamiento sesion = entrenamiento;
        if (terminado || !sesion.uid.equals(FirebaseAuth.getInstance().getUid())) return;
        long finAnterior = sesion.fechaFin;
        if (!sesion.cerrar(SystemClock.elapsedRealtime())) return;
        ColaSesiones cola = new ColaSesiones(contexto, sesion.uid);
        if (!cola.guardar(new SesionPendiente(sesion, nombre))) {
            sesion.fechaFin = finAnterior;
            cierre.setValue(Cierre.ERROR);
            return;
        }
        retirar();
        AvisosDescanso.cancelar(contexto, sesion.uid);
        SincronizarSesiones.activar(contexto, sesion.uid);
        cierre.setValue(Cierre.GUARDADA_LOCAL);
    }

    boolean guardarEnBorrador() {
        Entrenamiento sesion = entrenamiento;
        if (!sesion.uid.equals(FirebaseAuth.getInstance().getUid())) {
            sesion.pendiente = null;
            return false;
        }
        Entrenamiento.Ejercicio ejercicio = sesion.actual();
        String peso = ejercicio.peso, reps = ejercicio.reps, rir = ejercicio.rir;
        Entrenamiento.Descanso descansoAnterior = sesion.descanso;
        int hueco = -1;
        Entrenamiento.Serie vacia = null;
        if (!sesion.pendiente.calentamiento) {
            for (int i = 0; i < ejercicio.series.size(); i++) {
                if (!ejercicio.series.get(i).vacia()) continue;
                hueco = i;
                vacia = ejercicio.series.get(i);
                break;
            }
        }
        sesion.descanso = new Entrenamiento.Descanso();
        sesion.resolver(true, SystemClock.elapsedRealtime());
        if (hueco >= 0) ejercicio.series.set(hueco, ejercicio.series.remove(ejercicio.series.size() - 1));
        if (persistir()) return true;

        if (hueco >= 0) ejercicio.series.set(hueco, vacia);
        else ejercicio.series.remove(ejercicio.series.size() - 1);
        ejercicio.peso = peso;
        ejercicio.reps = reps;
        ejercicio.rir = rir;
        sesion.descanso = descansoAnterior;
        return false;
    }

    private void resolver(boolean exito) {
        entrenamiento.resolver(exito, SystemClock.elapsedRealtime());
        persistir();
        resultado.setValue(exito);
    }

    private Map<String, Object> datosSerie(Entrenamiento sesion, Entrenamiento.Serie serie) {
        Map<String, Object> datos = new HashMap<>();
        datos.put("ejercicio", sesion.actual().nombre);
        datos.put("Serie", sesion.actual().series.size() + 1L);
        serie.escribir(datos);
        return datos;
    }
}
