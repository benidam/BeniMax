package com.abencar.benimax;

import android.os.SystemClock;

import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

// La escritura sigue vinculada al entrenamiento si Android recrea la pantalla.
public class RegistroSeries extends ViewModel {
    Entrenamiento entrenamiento;
    final MutableLiveData<Boolean> resultado = new MutableLiveData<>();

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
