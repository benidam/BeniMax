package com.abencar.benimax;

import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.Source;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Conserva las consultas y el envío en curso cuando Android recrea la pantalla.
public class HistorialPeso extends ViewModel {
    static final int PAGINA = 30;
    enum Estado { CARGANDO, LISTO, GUARDANDO, SIN_PERMISO, ERROR_LECTURA, ERROR_ENVIO, PENDIENTE, SESION }

    final MutableLiveData<Estado> estado = new MutableLiveData<>();
    final List<RegistroPeso> registros = new ArrayList<>();
    final String uid = FirebaseAuth.getInstance().getUid();
    private DocumentSnapshot cursor;
    boolean hayMas;
    boolean guardado;
    String borrador = "";

    boolean esTitular() {
        return uid != null && uid.equals(FirebaseAuth.getInstance().getUid());
    }

    private CollectionReference pesos() {
        return FirebaseFirestore.getInstance().collection("usuarios").document(uid).collection("pesos");
    }

    void actualizar() {
        if (estado.getValue() == Estado.GUARDANDO || estado.getValue() == Estado.CARGANDO) return;
        cursor = null;
        hayMas = false;
        cargar();
    }

    void cargar() {
        if (!esTitular()) {
            estado.setValue(Estado.SESION);
            return;
        }
        if (estado.getValue() == Estado.CARGANDO || estado.getValue() == Estado.GUARDANDO) return;
        consultarPagina();
    }

    private void consultarPagina() {
        estado.setValue(Estado.CARGANDO);
        // Un documento adicional indica si queda otra página. El cursor incluye los empates de fecha.
        Query consulta = pesos().orderBy("fecha", Query.Direction.DESCENDING).limit(PAGINA + 1);
        if (cursor != null) consulta = consulta.startAfter(cursor);
        consulta.get(Source.SERVER).addOnCompleteListener(tarea -> {
            if (!esTitular()) {
                estado.setValue(Estado.SESION);
            } else if (!tarea.isSuccessful()) {
                error(tarea.getException(), Estado.ERROR_LECTURA);
            } else {
                recibir(tarea.getResult());
            }
        });
    }

    private void recibir(QuerySnapshot pagina) {
        // Un valor pendiente en la caché local no es una medición confirmada.
        if (pagina.getMetadata().hasPendingWrites()) {
            estado.setValue(Estado.PENDIENTE);
            return;
        }
        List<RegistroPeso> nuevos = new ArrayList<>();
        List<DocumentSnapshot> documentos = pagina.getDocuments();
        int cantidad = Math.min(PAGINA, documentos.size());
        for (int i = 0; i < cantidad; i++) {
            DocumentSnapshot documento = documentos.get(i);
            Object gramos = documento.get("pesoGramos");
            Object fecha = documento.get("fecha");
            if (!(gramos instanceof Long) || (long) gramos <= 0 || (long) gramos > 999999
                    || !(fecha instanceof Timestamp)) {
                estado.setValue(Estado.ERROR_LECTURA);
                return;
            }
            nuevos.add(new RegistroPeso(((Long) gramos).intValue(), ((Timestamp) fecha).toDate().getTime()));
        }
        if (cursor == null) registros.clear();
        registros.addAll(nuevos);
        if (cantidad > 0) cursor = documentos.get(cantidad - 1);
        hayMas = pagina.size() > PAGINA;
        estado.setValue(Estado.LISTO);
    }

    boolean puedeGuardar() {
        return estado.getValue() == Estado.LISTO || estado.getValue() == Estado.ERROR_ENVIO;
    }

    void guardar(int gramos) {
        if (!esTitular() || !puedeGuardar()) return;
        estado.setValue(Estado.GUARDANDO);
        Map<String, Object> datos = new HashMap<>();
        datos.put("pesoGramos", gramos);
        datos.put("fecha", FieldValue.serverTimestamp());
        // Cada alta tiene ID propio. No se sobrescriben mediciones del mismo día.
        pesos().add(datos).addOnCompleteListener(tarea -> {
            if (!esTitular()) {
                estado.setValue(Estado.SESION);
            } else if (!tarea.isSuccessful()) {
                error(tarea.getException(), Estado.ERROR_ENVIO);
            } else {
                borrador = "";
                guardado = true;
                cursor = null;
                hayMas = false;
                consultarPagina();
            }
        });
    }

    private void error(Exception causa, Estado tipo) {
        if (causa instanceof FirebaseFirestoreException) {
            FirebaseFirestoreException.Code codigo = ((FirebaseFirestoreException) causa).getCode();
            if (codigo == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                registros.clear();
                cursor = null;
                hayMas = false;
                tipo = Estado.SIN_PERMISO;
            }
            if (codigo == FirebaseFirestoreException.Code.UNAUTHENTICATED) tipo = Estado.SESION;
        }
        estado.setValue(tipo);
    }
}
