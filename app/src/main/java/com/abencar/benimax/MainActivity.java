package com.abencar.benimax;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.MetadataChanges;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    private ListenerRegistration escuchaRutinas;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        configurarAccesos();
    }

    @Override
    protected void onStart() {
        super.onStart();
        FirebaseUser usuario = FirebaseAuth.getInstance().getCurrentUser();
        if (usuario == null) {
            Intent login = new Intent(this, LoginActivity.class);
            login.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(login);
            finish();
            return;
        }

        TextView saludo = findViewById(R.id.tvSaludo);
        String nombre = usuario.getDisplayName();
        if (nombre == null || nombre.trim().isEmpty()) {
            saludo.setText(R.string.dashboard_saludo);
        } else {
            saludo.setText(getString(R.string.dashboard_saludo_nombre, nombre.trim()));
        }
        mostrarResumen(usuario.getUid());
    }

    private void mostrarResumen(String uid) {
        TextView total = findViewById(R.id.tvTotalRutinas);
        TextView ultima = findViewById(R.id.tvUltimaRutina);
        total.setText(R.string.rutinas_cargando);
        ultima.setVisibility(View.GONE);

        escuchaRutinas = FirebaseFirestore.getInstance().collection("usuarios").document(uid)
                .collection("rutinas").addSnapshotListener(MetadataChanges.INCLUDE, (rutinas, error) -> {
                    ultima.setVisibility(View.GONE);
                    if (error != null || rutinas == null) {
                        total.setText(R.string.rutinas_error);
                        return;
                    }
                    // La caché puede contener solo parte de la colección.
                    if (rutinas.getMetadata().isFromCache()) {
                        total.setText(R.string.rutinas_sin_conexion);
                        return;
                    }
                    if (rutinas.getMetadata().hasPendingWrites()) {
                        total.setText(R.string.rutinas_sincronizando);
                        return;
                    }
                    List<DocumentSnapshot> activas = new ArrayList<>();
                    for (DocumentSnapshot rutina : rutinas) {
                        if (!Boolean.TRUE.equals(rutina.get("archivada"))) activas.add(rutina);
                    }
                    if (activas.isEmpty()) {
                        total.setText(R.string.rutinas_vacio);
                        return;
                    }
                    int cantidad = activas.size();
                    total.setText(getResources().getQuantityString(
                            R.plurals.rutinas_guardadas, cantidad, cantidad));
                    String nombre = nombreUltimaRutina(activas);
                    if (nombre != null) {
                        ultima.setText(getString(R.string.dashboard_ultima_rutina, nombre));
                        ultima.setVisibility(View.VISIBLE);
                    }
                });
    }

    private String nombreUltimaRutina(List<DocumentSnapshot> rutinas) {
        Timestamp fechaMasReciente = null;
        String nombre = null;
        for (DocumentSnapshot rutina : rutinas) {
            Object fecha = rutina.get("fecha");
            // Una rutina antigua sin fecha podría ser la más reciente.
            if (!(fecha instanceof Timestamp)) return null;
            Timestamp actual = (Timestamp) fecha;
            int orden = fechaMasReciente == null ? 1 : actual.compareTo(fechaMasReciente);
            if (orden > 0) {
                fechaMasReciente = actual;
                Object valor = rutina.get("nombre");
                nombre = valor instanceof String ? ((String) valor).trim() : null;
            } else if (orden == 0) {
                nombre = null;
            }
        }
        return nombre == null || nombre.isEmpty() ? null : nombre;
    }

    @Override
    protected void onStop() {
        if (escuchaRutinas != null) {
            escuchaRutinas.remove();
            escuchaRutinas = null;
        }
        super.onStop();
    }

    private void configurarAccesos() {
        // El entrenamiento empieza eligiendo la rutina que contiene sus ejercicios.
        View.OnClickListener elegirRutina = v -> startActivity(new Intent(this, MisRutinasActivity.class)
                .putExtra(MisRutinasActivity.EXTRA_ENTRENAR, true));
        findViewById(R.id.btnComenzarEntreno).setOnClickListener(elegirRutina);
        findViewById(R.id.btnEntrenar).setOnClickListener(elegirRutina);
        findViewById(R.id.btnMisRutinas).setOnClickListener(v ->
                startActivity(new Intent(this, MisRutinasActivity.class)));

        findViewById(R.id.btnCrearRutina).setOnClickListener(v ->
                startActivity(new Intent(this, CrearRutinaActivity.class)));

        findViewById(R.id.btnBiblioteca).setOnClickListener(v ->
                startActivity(new Intent(this, BibliotecaActivity.class)));
        findViewById(R.id.btnMiProgreso).setOnClickListener(v ->
                startActivity(new Intent(this, MiProgresoActivity.class)));
        findViewById(R.id.btnHistorial).setOnClickListener(v ->
                startActivity(new Intent(this, HistorialActivity.class)));
    }
}
