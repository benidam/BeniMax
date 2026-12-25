package com.abencar.benimax;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Source;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public class AmigosActivity extends AppCompatActivity {
    private FirebaseUser usuario;
    private CollectionReference codigos, amistades;
    private final Map<String, DocumentSnapshot> entradas = new LinkedHashMap<>();
    private final Map<String, DocumentSnapshot> salidas = new LinkedHashMap<>();
    private String codigo = "";
    private boolean errorEntradas, errorSalidas, listasEntradas, listasSalidas;

    @Override protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        usuario = FirebaseAuth.getInstance().getCurrentUser();
        if (usuario == null) { finish(); return; }
        setContentView(R.layout.activity_amigos);
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        codigos = db.collection("codigos_amigos");
        amistades = db.collection("amistades");
        if (estado != null) codigo = estado.getString("codigo", "");
        mostrarCodigo();
        findViewById(R.id.volverAmigos).setOnClickListener(v -> finish());
        findViewById(R.id.generarCodigoAmigos).setOnClickListener(this::generar);
        findViewById(R.id.enviarAmistad).setOnClickListener(this::buscar);
        findViewById(R.id.compartirCodigoAmigos).setOnClickListener(v -> {
            if (!titular() || codigo.isEmpty()) return;
            Intent compartir = new Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, "Mi código de amistad en BeniMax: " + codigo);
            startActivity(Intent.createChooser(compartir, "Compartir código de BeniMax"));
        });
    }

    @Override protected void onStart() {
        super.onStart();
        if (!titular()) { finish(); return; }
        escuchar("destino", entradas, true);
        escuchar("origen", salidas, false);
        mostrarAmistades();
    }

    @Override protected void onSaveInstanceState(Bundle estado) {
        super.onSaveInstanceState(estado);
        estado.putString("codigo", codigo);
    }

    private boolean titular() {
        return usuario != null && usuario.getUid().equals(FirebaseAuth.getInstance().getUid());
    }

    private String nombre() {
        String nombre = usuario.getDisplayName();
        if (nombre == null || nombre.trim().isEmpty()) return "Usuario de BeniMax";
        String limpio = nombre.trim();
        return limpio.substring(0, limpio.offsetByCodePoints(0, Math.min(80, limpio.codePointCount(0, limpio.length()))));
    }

    private void generar(View boton) {
        if (!titular()) return;
        String nuevo = UUID.randomUUID().toString().replace("-", "");
        Map<String, Object> datos = new HashMap<>();
        datos.put("uid", usuario.getUid());
        datos.put("nombre", nombre());
        datos.put("creado", FieldValue.serverTimestamp());
        boton.setEnabled(false);
        codigos.document(nuevo).set(datos).addOnCompleteListener(this, t -> {
            boton.setEnabled(true);
            if (!titular()) return;
            if (!t.isSuccessful()) { aviso("No se pudo generar el código"); return; }
            codigo = nuevo;
            mostrarCodigo();
        });
    }

    private void mostrarCodigo() {
        TextView vista = findViewById(R.id.codigoAmigos);
        vista.setText(codigo + "\nVálido durante 24 horas desde su creación");
        vista.setVisibility(codigo.isEmpty() ? View.GONE : View.VISIBLE);
        findViewById(R.id.compartirCodigoAmigos).setVisibility(vista.getVisibility());
    }

    private void buscar(View boton) {
        if (!titular()) return;
        EditText entrada = findViewById(R.id.entradaCodigoAmigos);
        String token = entrada.getText().toString().trim().toLowerCase(Locale.ROOT);
        if (!token.matches("[a-f0-9]{32}")) { entrada.setError("Introduce un código válido"); return; }
        boton.setEnabled(false);
        codigos.document(token).get(Source.SERVER).addOnCompleteListener(this, t -> {
            boton.setEnabled(true);
            if (!titular()) return;
            if (!t.isSuccessful() || !t.getResult().exists()) {
                entrada.setError("Código no disponible. Revisa que esté vigente y comprueba la conexión.");
                return;
            }
            String uid = t.getResult().getString("uid");
            String alias = t.getResult().getString("nombre");
            if (uid == null || alias == null) { entrada.setError("Código incompleto"); return; }
            if (uid.equals(usuario.getUid())) { entrada.setError("Este es tu propio código"); return; }
            new MaterialAlertDialogBuilder(this).setTitle("Añadir a " + alias)
                    .setMessage("La otra persona tendrá que aceptar tu solicitud.")
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton("Enviar solicitud", (d, i) -> enviar(token, uid, alias, entrada)).show();
        });
    }

    private void enviar(String token, String destino, String alias, EditText entrada) {
        if (!titular()) return;
        String origen = usuario.getUid();
        String id = origen.compareTo(destino) < 0 ? origen + "~" + destino : destino + "~" + origen;
        Map<String, Object> datos = new HashMap<>();
        datos.put("origen", origen);
        datos.put("destino", destino);
        datos.put("nombreOrigen", nombre());
        datos.put("nombreDestino", alias);
        datos.put("codigo", token);
        datos.put("estado", "pendiente");
        datos.put("creada", FieldValue.serverTimestamp());
        amistades.document(id).set(datos).addOnCompleteListener(this, t -> {
            if (!titular()) return;
            if (t.isSuccessful()) { entrada.setText(""); aviso("Solicitud enviada"); }
            else aviso("No se pudo enviar. Puede que ya exista una solicitud o que el código haya caducado.");
        });
    }

    private void escuchar(String campo, Map<String, DocumentSnapshot> datos, boolean recibidas) {
        amistades.whereEqualTo(campo, usuario.getUid()).limit(50).addSnapshotListener(this, (lista, error) -> {
            if (!titular()) return;
            if (recibidas) { listasEntradas = true; errorEntradas = error != null; }
            else { listasSalidas = true; errorSalidas = error != null; }
            datos.clear();
            if (lista != null) for (DocumentSnapshot d : lista) datos.put(d.getId(), d);
            mostrarAmistades();
        });
    }

    private void mostrarAmistades() {
        LinearLayout filas = findViewById(R.id.listadoAmigos);
        filas.removeAllViews();
        List<DocumentSnapshot> todos = new ArrayList<>(entradas.values());
        todos.addAll(salidas.values());
        todos.sort(Comparator.comparing(d -> "aceptada".equals(d.getString("estado"))));
        for (DocumentSnapshot d : todos) {
            boolean recibida = usuario.getUid().equals(d.getString("destino"));
            boolean aceptada = "aceptada".equals(d.getString("estado"));
            String nombre = d.getString(recibida ? "nombreOrigen" : "nombreDestino");
            String estado = aceptada ? "Amistad" : recibida ? "Solicitud recibida" : "Solicitud enviada";
            new TarjetaRutina(filas, nombre, estado, () -> opciones(d, nombre, recibida, aceptada));
        }
        TextView estado = findViewById(R.id.estadoAmigos);
        String aviso = errorEntradas || errorSalidas ? "No se pudo cargar toda la lista. Vuelve a abrir Amigos para reintentar."
                : !listasEntradas || !listasSalidas ? "Consultando amistades…"
                : todos.isEmpty() ? "Comparte tu código o busca el de otra persona." : "";
        estado.setText(aviso);
        estado.setVisibility(aviso.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void opciones(DocumentSnapshot d, String nombre, boolean recibida, boolean aceptada) {
        if (!titular() || d.getMetadata().hasPendingWrites()) return;
        String retirar = aceptada ? "Eliminar amistad" : recibida ? "Rechazar solicitud" : "Cancelar solicitud";
        MaterialAlertDialogBuilder dialogo = new MaterialAlertDialogBuilder(this).setTitle(nombre)
                .setNegativeButton(android.R.string.cancel, null);
        if (!aceptada && recibida) dialogo.setPositiveButton("Aceptar", (m, i) -> {
            if (titular()) d.getReference().update("estado", "aceptada")
                    .addOnFailureListener(this, error -> aviso("No se pudo aceptar la solicitud"));
        }).setNeutralButton(retirar, (m, i) -> retirar(d, retirar, nombre));
        else dialogo.setPositiveButton(retirar, (m, i) -> retirar(d, retirar, nombre));
        dialogo.show();
    }

    private void retirar(DocumentSnapshot d, String accion, String nombre) {
        new MaterialAlertDialogBuilder(this).setTitle(accion).setMessage(nombre)
                .setNegativeButton(android.R.string.cancel, null).setPositiveButton("Confirmar", (m, i) -> {
                    if (titular()) d.getReference().delete()
                            .addOnFailureListener(this, error -> aviso("No se pudo completar el cambio"));
                }).show();
    }

    private void aviso(String mensaje) {
        Toast.makeText(this, mensaje, Toast.LENGTH_LONG).show();
    }
}
