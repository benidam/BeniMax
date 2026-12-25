package com.abencar.benimax;

import android.util.Log;

import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.ArrayList;
import java.util.List;

// La biblioteca y el selector comparten una única forma de leer el catálogo.
final class CatalogoEjercicios {
    interface Resultado {
        void mostrar(List<EjercicioCatalogo> ejercicios, boolean desdeCache, int error);
    }

    static CollectionReference personales(String uid) {
        return FirebaseFirestore.getInstance().collection("usuarios").document(uid)
                .collection("ejercicios_personales");
    }

    static void cargarConPersonales(Resultado resultado) {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) {
            resultado.mostrar(new ArrayList<>(), false, R.string.catalogo_sesion);
            return;
        }
        cargar((publicos, cache, error) -> personales(uid).get().addOnCompleteListener(tarea -> {
            if (!uid.equals(FirebaseAuth.getInstance().getUid())) return;
            List<EjercicioCatalogo> unidos = new ArrayList<>(publicos);
            if (tarea.isSuccessful()) {
                for (QueryDocumentSnapshot documento : tarea.getResult()) {
                    EjercicioCatalogo e = new EjercicioCatalogo(documento.getId(), documento.getData(), "");
                    if (!e.nombre.isEmpty()) unidos.add(e);
                }
            }
            resultado.mostrar(unidos, cache || error != 0, unidos.isEmpty() ? error : 0);
        }));
    }

    static void cargar(Resultado resultado) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        String bucket = db.getApp().getOptions().getStorageBucket();
        db.collection("catalogo_ejercicios").get().addOnCompleteListener(tarea -> {
            List<EjercicioCatalogo> ejercicios = new ArrayList<>();
            if (!tarea.isSuccessful()) {
                resultado.mostrar(ejercicios, false, mensajeError(tarea.getException()));
                return;
            }

            QuerySnapshot documentos = tarea.getResult();
            boolean cache = documentos.getMetadata().isFromCache();
            for (QueryDocumentSnapshot documento : documentos) {
                EjercicioCatalogo ejercicio = new EjercicioCatalogo(
                        documento.getId(), documento.getData(), bucket);
                if (!ejercicio.nombre.isEmpty()) ejercicios.add(ejercicio);
            }
            int error = 0;
            if (documentos.isEmpty()) {
                error = cache ? R.string.catalogo_sin_conexion : R.string.catalogo_vacio;
            } else if (ejercicios.isEmpty()) {
                error = R.string.catalogo_formato;
            }
            resultado.mostrar(ejercicios, cache, error);
        });
    }

    private static int mensajeError(Exception error) {
        Log.w("CatalogoEjercicios", "Error al leer el catálogo", error);
        if (error instanceof FirebaseFirestoreException) {
            switch (((FirebaseFirestoreException) error).getCode()) {
                case PERMISSION_DENIED:
                    return R.string.catalogo_permiso;
                case UNAUTHENTICATED:
                    return R.string.catalogo_sesion;
                case UNAVAILABLE:
                case DEADLINE_EXCEEDED:
                    return R.string.catalogo_sin_conexion;
            }
        }
        return R.string.catalogo_error;
    }
}
