package com.abencar.benimax;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldPath;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.MetadataChanges;
import com.google.firebase.firestore.Source;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

// Todas las operaciones quedan bajo el UID autenticado. No se escribe en el historial.
final class RutinasUsuario {
    private final String uid;
    private final CollectionReference rutinas;

    RutinasUsuario(String uid) {
        this.uid = uid;
        rutinas = FirebaseFirestore.getInstance().collection("usuarios").document(uid).collection("rutinas");
    }

    interface Resultado {
        void mostrar(List<Rutina> lista, int aviso);
    }

    ListenerRegistration escuchar(Resultado resultado) {
        // Filtrar por archivada en Firestore descartaría los documentos antiguos.
        return rutinas.addSnapshotListener(MetadataChanges.INCLUDE, (documentos, error) -> {
            List<Rutina> lista = new ArrayList<>();
            if (error != null || documentos == null) {
                resultado.mostrar(lista, R.string.rutinas_error);
                return;
            }
            int aviso = 0;
            if (documentos.getMetadata().isFromCache()) aviso = R.string.rutinas_cache;
            if (documentos.getMetadata().hasPendingWrites()) aviso = R.string.rutinas_sincronizando;
            for (DocumentSnapshot doc : documentos) {
                try {
                    Rutina rutina = Rutina.leer(uid, doc.getId(), doc.getData());
                    Object fecha = doc.get("fecha");
                    if (fecha instanceof Timestamp) rutina.fecha = ((Timestamp) fecha).toDate();
                    lista.add(rutina);
                } catch (IllegalArgumentException e) {
                    // Nunca guardar una versión parcial de un documento con formato desconocido.
                    aviso = R.string.rutinas_formato;
                }
            }
            resultado.mostrar(lista, aviso);
        });
    }

    Task<Rutina> paraEntrenar(String id) {
        // Comprobar el estado real al pulsar Iniciar. La consulta por ID funciona con el list anterior.
        return rutinas.whereEqualTo(FieldPath.documentId(), id).get(Source.SERVER).onSuccessTask(datos -> {
            if (datos.isEmpty() || datos.getMetadata().hasPendingWrites()) return Tasks.forResult(null);
            return Tasks.forResult(Rutina.leer(uid, id, datos.getDocuments().get(0).getData()));
        });
    }

    Task<Boolean> guardar(Rutina original, Rutina borrador) {
        Map<String, Object> datos = borrador.datosPlan();
        if (original != null) return actualizar(original, datos);
        datos.put("fecha", FieldValue.serverTimestamp());
        datos.put("archivada", false);
        return rutinas.add(datos).onSuccessTask(doc -> Tasks.forResult(true));
    }

    Task<Boolean> cambiarArchivo(Rutina original) {
        return actualizar(original, Collections.singletonMap("archivada", !original.archivada));
    }

    private Task<Boolean> actualizar(Rutina original, Map<String, Object> campos) {
        DocumentReference destino = rutinas.document(original.id);
        return rutinas.getFirestore().runTransaction(transaccion -> {
            DocumentSnapshot actual = transaccion.get(destino);
            // Si otro dispositivo editó o archivó la rutina, no pisar sus cambios.
            if (!actual.exists() || !original.mismaVersion(Rutina.leer(uid, original.id, actual.getData()))) {
                return false;
            }
            transaccion.update(destino, campos);
            return true;
        });
    }

    static int errorGuardado(Task<Boolean> tarea) {
        if (tarea.isSuccessful()) return tarea.getResult() ? 0 : R.string.rutina_conflicto;
        Exception error = tarea.getException();
        if (error instanceof FirebaseFirestoreException
                && ((FirebaseFirestoreException) error).getCode() == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
            return R.string.rutina_permiso;
        }
        return R.string.rutina_error_guardar;
    }
}
