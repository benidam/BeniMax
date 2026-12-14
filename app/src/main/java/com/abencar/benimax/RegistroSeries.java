package com.abencar.benimax;

import android.os.SystemClock;

import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;

import java.util.HashMap;
import java.util.Map;

// La escritura sigue vinculada al entrenamiento si Android recrea la pantalla.
public class RegistroSeries extends ViewModel {
    Entrenamiento entrenamiento;
    final MutableLiveData<Boolean> resultado = new MutableLiveData<>();
    enum Cierre { ENVIANDO, GUARDADA, PERMISO, ERROR, CONFLICTO }
    final MutableLiveData<Cierre> cierre = new MutableLiveData<>();

    void finalizar(String nombre) {
        Entrenamiento sesion = entrenamiento;
        if (cierre.getValue() == Cierre.ENVIANDO || cierre.getValue() == Cierre.GUARDADA
                || !sesion.cerrar(SystemClock.elapsedRealtime())) return;
        if (!sesion.uid.equals(FirebaseAuth.getInstance().getUid())) {
            cierre.setValue(Cierre.PERMISO);
            return;
        }
        cierre.setValue(Cierre.ENVIANDO);
        Map<String, Object> datos = SesionGuardada.documento(sesion, nombre);
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        DocumentReference destino = db.collection("usuarios").document(sesion.uid)
                .collection("sesiones").document(sesion.id);
        // Si se perdió la respuesta anterior, comprobar el mismo ID sin sobrescribirlo.
        db.runTransaction(transaccion -> {
            DocumentSnapshot anterior = transaccion.get(destino);
            if (anterior.exists()) return datos.equals(anterior.getData());
            transaccion.set(destino, datos);
            return true;
        }).addOnCompleteListener(tarea -> {
            if (tarea.isSuccessful()) {
                cierre.setValue(tarea.getResult() ? Cierre.GUARDADA : Cierre.CONFLICTO);
                return;
            }
            Exception error = tarea.getException();
            boolean denegado = error instanceof FirebaseFirestoreException
                    && ((FirebaseFirestoreException) error).getCode()
                    == FirebaseFirestoreException.Code.PERMISSION_DENIED;
            cierre.setValue(denegado ? Cierre.PERMISO : Cierre.ERROR);
        });
    }

    void guardar() {
        Entrenamiento sesion = entrenamiento;
        if (!sesion.uid.equals(FirebaseAuth.getInstance().getUid())) {
            resolver(false);
            return;
        }
        Entrenamiento.Serie serie = sesion.pendiente;
        Map<String, Object> datos = new HashMap<>();
        datos.put("ejercicio", sesion.actual().nombre);
        datos.put("Serie", sesion.actual().series.size() + 1);
        datos.put("peso", serie.peso);
        datos.put("reps", serie.reps);
        datos.put("rir", serie.rir);

        // Se conservan la ruta y los cinco campos que usan las rutinas anteriores.
        FirebaseFirestore.getInstance().collection("usuarios").document(sesion.uid)
                .collection("rutinas").document(sesion.rutinaId)
                .collection("series").document(sesion.claveSerie()).set(datos)
                .addOnCompleteListener(tarea -> resolver(tarea.isSuccessful()));
    }

    private void resolver(boolean exito) {
        entrenamiento.resolver(exito, SystemClock.elapsedRealtime());
        resultado.setValue(exito);
    }
}
