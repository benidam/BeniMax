package com.abencar.benimax;

import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.MetadataChanges;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

final class FavoritosEjercicios {
    interface Resultado {
        void mostrar(Set<String> ids, int aviso);
    }

    private final CollectionReference favoritos;

    FavoritosEjercicios(String uid) {
        favoritos = FirebaseFirestore.getInstance().collection("usuarios").document(uid)
                .collection("favoritos_ejercicios");
    }

    ListenerRegistration escuchar(Resultado resultado) {
        return favoritos.addSnapshotListener(MetadataChanges.INCLUDE, (lista, error) -> {
            Set<String> ids = new HashSet<>();
            if (error != null || lista == null) {
                resultado.mostrar(ids, R.string.favoritos_error);
                return;
            }
            for (QueryDocumentSnapshot documento : lista) ids.add(documento.getId());
            int aviso = 0;
            if (lista.getMetadata().hasPendingWrites()) aviso = R.string.favoritos_pendientes;
            else if (lista.getMetadata().isFromCache()) aviso = R.string.favoritos_espera;
            resultado.mostrar(ids, aviso);
        });
    }

    // El ID del documento evita duplicar marcas y no copiamos el contenido del catálogo.
    Task<Void> cambiar(String id, boolean marcado) {
        DocumentReference marca = favoritos.document(id);
        if (marcado) return marca.delete();
        return marca.set(Collections.singletonMap("fecha", FieldValue.serverTimestamp()));
    }
}
