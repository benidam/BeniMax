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
    private HistorialSesiones historial;
    private int consulta;
    private boolean indicadorInicializado;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Navegacion.mostrar(this, R.layout.activity_main, 0);
        configurarAccesos();
        historial = new androidx.lifecycle.ViewModelProvider(this).get(HistorialSesiones.class);
        historial.mensaje.observe(this, this::pintarSemana);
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
        if (!indicadorInicializado) {
            AvisosDescanso.vigilarCuenta(this);
            new AvisoSincronizacion(this, findViewById(R.id.sincronizacionInicio), usuario.getUid());
            indicadorInicializado = true;
        }

        TextView saludo = findViewById(R.id.tvSaludo);
        String nombre = usuario.getDisplayName();
        if (nombre == null || nombre.trim().isEmpty()) {
            saludo.setText(R.string.dashboard_saludo);
        } else {
            saludo.setText(getString(R.string.dashboard_saludo_nombre, nombre.trim()));
        }
        TextView hoy = findViewById(R.id.hoyPlan);
        hoy.setText(PlanActivity.tituloHoy(PlanActivity.hoy(this, usuario.getUid()), null));
        Entrenamiento pendiente = new BorradorEntreno(this, usuario.getUid()).leer();
        if (pendiente != null && new ColaSesiones(this, usuario.getUid()).contiene(pendiente.id)) pendiente = null;
        android.widget.Button retomar = findViewById(R.id.retomar);
        retomar.setVisibility(pendiente == null ? View.GONE : View.VISIBLE);
        if (pendiente != null) {
            AvisosDescanso.actualizar(this, pendiente);
            Entrenamiento borrador = pendiente;
            retomar.setText(getString(R.string.continuar_sesion) + " · " + pendiente.plan.nombre);
            retomar.setOnClickListener(v -> startActivity(new Intent(this, EntrenamientoActivity.class)
                    .putExtra(Rutina.EXTRA, borrador.plan).putExtra("retomar", borrador.id)));
        }
        if (!historial.esTitular()) { finish(); return; }
        historial.semana(new Semana(System.currentTimeMillis()));
        mostrarResumen(usuario.getUid());
    }

    private void pintarSemana(int estado) {
        TextView resumen = findViewById(R.id.resumenSemana);
        TextView ultima = findViewById(R.id.ultimaSesion);
        int turno = ++consulta;
        ultima.setText("");
        if (!historial.esTitular()) { resumen.setText(""); return; }
        if (estado != 0 && estado != R.string.historial_vacio) {
            resumen.setText(estado);
            return;
        }
        long segundos = 0;
        for (SesionGuardada sesion : historial.sesiones) segundos += sesion.duracion;
        segundos /= 1000;
        int n = historial.sesiones.size();
        resumen.setText(String.format(java.util.Locale.getDefault(), "Esta semana · %d %s · %02d:%02d:%02d",
                n, n == 1 ? "sesión" : "sesiones", segundos / 3600, segundos / 60 % 60, segundos % 60));
        if (n > 0) {
            mostrarUltima(historial.sesiones.get(0));
            return;
        }
        // Si esta semana está vacía basta leer una sesión, sin descargar el historial.
        String uid = FirebaseAuth.getInstance().getUid();
        FirebaseFirestore.getInstance().collection("usuarios").document(uid).collection("sesiones")
                .orderBy("finMs", com.google.firebase.firestore.Query.Direction.DESCENDING).limit(1)
                .get(com.google.firebase.firestore.Source.SERVER).addOnCompleteListener(this, t -> {
                    if (turno != consulta || !historial.esTitular()) return;
                    if (!t.isSuccessful()) { ultima.setText(R.string.historial_error); return; }
                    if (t.getResult().isEmpty()) { ultima.setText(R.string.historial_vacio); return; }
                    DocumentSnapshot d = t.getResult().getDocuments().get(0);
                    try {
                        mostrarUltima(new SesionGuardada(d.getId(), uid, d.getData()));
                    } catch (IllegalArgumentException error) {
                        ultima.setText(R.string.historial_invalido);
                    }
                });
    }

    private void mostrarUltima(SesionGuardada s) {
        String fecha = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT,
                java.text.DateFormat.SHORT).format(new java.util.Date(s.fin));
        ((TextView) findViewById(R.id.ultimaSesion)).setText("Último entrenamiento · " + s.nombre + "\n" + fecha);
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
                    String id = PlanActivity.hoy(this, uid);
                    String prevista = null;
                    for (DocumentSnapshot r : activas) {
                        if (r.getId().equals(id) && r.get("nombre") instanceof String) prevista = r.getString("nombre");
                    }
                    ((TextView) findViewById(R.id.hoyPlan)).setText(PlanActivity.tituloHoy(id, prevista));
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
        findViewById(R.id.abrirPlan).setOnClickListener(v -> startActivity(new Intent(this, PlanActivity.class)));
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
