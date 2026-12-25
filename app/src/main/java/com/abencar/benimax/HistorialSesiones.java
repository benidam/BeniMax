package com.abencar.benimax;

import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.Source;

import java.util.ArrayList;
import java.util.List;

public class HistorialSesiones extends ViewModel {
    private static final int PAGINA = 20;
    private final String uid = FirebaseAuth.getInstance().getUid();
    private DocumentSnapshot cursor;
    final List<SesionGuardada> sesiones = new ArrayList<>();
    final MutableLiveData<Integer> mensaje = new MutableLiveData<>();
    boolean hayMas;

    boolean esTitular() {
        return uid != null && uid.equals(FirebaseAuth.getInstance().getUid());
    }

    private long desde, hasta;
    private int lectura;

    void semana(Semana semana) {
        if (Integer.valueOf(R.string.historial_cargando).equals(mensaje.getValue())) return;
        limpiar();
        desde = semana.limites[0];
        hasta = semana.limites[7];
        cargar();
    }

    void cargar() {
        if (!esTitular() || Integer.valueOf(R.string.historial_cargando).equals(mensaje.getValue())) return;
        mensaje.setValue(R.string.historial_cargando);
        siguientePagina();
    }

    void recargar() {
        if (!esTitular()) return;
        limpiar();
        mensaje.setValue(R.string.historial_cargando);
        siguientePagina();
    }

    private void siguientePagina() {
        Query consulta = FirebaseFirestore.getInstance().collection("usuarios").document(uid)
                .collection("sesiones").orderBy("finMs", Query.Direction.DESCENDING).limit(PAGINA + 1);
        if (hasta > 0) consulta = consulta.whereGreaterThanOrEqualTo("finMs", desde)
                .whereLessThan("finMs", hasta);
        // El cursor conserva el orden incluso si dos sesiones terminan en el mismo milisegundo.
        if (cursor != null) consulta = consulta.startAfter(cursor);
        int turno = ++lectura;
        consulta.get(Source.SERVER).addOnCompleteListener(tarea -> {
            if (!esTitular() || turno != lectura) return;
            if (!tarea.isSuccessful()) {
                Exception error = tarea.getException();
                boolean denegado = error instanceof FirebaseFirestoreException
                        && ((FirebaseFirestoreException) error).getCode()
                        == FirebaseFirestoreException.Code.PERMISSION_DENIED;
                if (denegado) limpiar();
                mensaje.setValue(denegado ? R.string.historial_permiso : R.string.historial_error);
                return;
            }
            List<DocumentSnapshot> documentos = tarea.getResult().getDocuments();
            int cantidad = Math.min(documentos.size(), PAGINA);
            try {
                for (int i = 0; i < cantidad; i++) {
                    DocumentSnapshot documento = documentos.get(i);
                    sesiones.add(new SesionGuardada(documento.getId(), uid, documento.getData()));
                }
            } catch (IllegalArgumentException error) {
                limpiar();
                mensaje.setValue(R.string.historial_invalido);
                return;
            }
            if (cantidad > 0) cursor = documentos.get(cantidad - 1);
            hayMas = documentos.size() > PAGINA;
            if (hasta > 0 && hayMas) {
                siguientePagina();
                return;
            }
            mensaje.setValue(sesiones.isEmpty() ? R.string.historial_vacio : 0);
        });
    }

    private void limpiar() {
        sesiones.clear();
        cursor = null;
        hayMas = false;
    }
}
