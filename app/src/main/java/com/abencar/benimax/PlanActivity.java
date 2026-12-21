package com.abencar.benimax;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.ListenerRegistration;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class PlanActivity extends AppCompatActivity {
    private static final String LIBRE = "#descanso";
    private final List<Rutina> activas = new ArrayList<>();
    private String uid;
    private SharedPreferences plan;
    private Semana semana;
    private HistorialSesiones historial;
    private ListenerRegistration escucha;
    private RutinasUsuario datos;
    private int aviso;
    private boolean iniciando;

    static String hoy(Context contexto, String uid) {
        int dia = new Semana(System.currentTimeMillis()).hoy;
        return contexto.getSharedPreferences("plan_" + uid, MODE_PRIVATE).getString("dia" + dia, "");
    }

    static String tituloHoy(String id, String nombre) {
        if (id.isEmpty()) return "Hoy · Sin programar";
        if (LIBRE.equals(id)) return "Hoy · Descanso";
        return "Hoy · " + (nombre == null ? "Rutina no disponible" : nombre);
    }

    @Override protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) { finish(); return; }
        setContentView(R.layout.activity_plan);
        findViewById(R.id.volverPlan).setOnClickListener(v -> finish());
        plan = getSharedPreferences("plan_" + uid, MODE_PRIVATE);
        datos = new RutinasUsuario(uid);
        historial = new ViewModelProvider(this).get(HistorialSesiones.class);
        historial.mensaje.observe(this, mensaje -> mostrar());
    }

    @Override protected void onStart() {
        super.onStart();
        if (uid == null || !historial.esTitular()) { finish(); return; }
        semana = new Semana(System.currentTimeMillis());
        historial.semana(semana);
        aviso = R.string.rutinas_cargando;
        iniciando = false;
        escucha = datos.escuchar((lista, mensaje) -> {
            activas.clear();
            for (Rutina r : lista) if (r.sePuedeEntrenar()) activas.add(r);
            aviso = mensaje;
            mostrar();
        });
    }

    @Override protected void onStop() {
        if (escucha != null) escucha.remove();
        super.onStop();
    }

    private void mostrar() {
        if (semana == null || !historial.esTitular()) return;
        LinearLayout filas = findViewById(R.id.diasPlan);
        filas.removeAllViews();
        String[] dias = getResources().getStringArray(R.array.dias_semana);
        SimpleDateFormat fecha = new SimpleDateFormat("d MMM", new Locale("es"));
        Integer estado = historial.mensaje.getValue();
        boolean confirmado = estado != null && (estado == 0 || estado == R.string.historial_vacio);
        String nota = "Se repite cada semana en este dispositivo. Toca un día para organizarlo.";
        if (aviso != 0) nota += "\n" + getString(aviso);
        if (!confirmado && estado != null) nota += "\n" + getString(estado);
        ((TextView) findViewById(R.id.avisoPlan)).setText(nota);
        for (int i = 0; i < 7; i++) {
            String id = plan.getString("dia" + i, "");
            Rutina elegida = null;
            for (Rutina r : activas) if (r.id.equals(id)) elegida = r;
            String titulo = (i == semana.hoy ? "HOY · " : "") + dias[i] + " " + fecha.format(new Date(semana.limites[i]));
            String detalle = getString(R.string.sin_plan);
            if (LIBRE.equals(id)) detalle = getString(R.string.descanso_dia);
            else if (!id.isEmpty()) {
                detalle = elegida == null ? "Rutina no disponible" : elegida.nombre;
                if (confirmado) detalle += semana.completada(historial.sesiones, i, id) ? " · Completado" : " · Pendiente";
            }
            int dia = i;
            Rutina actual = elegida;
            new TarjetaRutina(filas, titulo, detalle, () -> opciones(dia, titulo, actual));
        }
    }

    private void opciones(int dia, String titulo, Rutina actual) {
        List<String> opciones = new ArrayList<>();
        opciones.add(getString(R.string.sin_plan));
        opciones.add(getString(R.string.descanso_dia));
        List<Rutina> disponibles = new ArrayList<>(activas);
        for (Rutina r : disponibles) opciones.add(r.nombre + " · " + r.pasos.size() + " ejercicios");
        MaterialAlertDialogBuilder dialogo = new MaterialAlertDialogBuilder(this, R.style.DialogoRutina)
                .setTitle(titulo).setItems(opciones.toArray(new String[0]), (d, i) -> {
                    if (!historial.esTitular()) return;
                    String valor = i == 0 ? "" : i == 1 ? LIBRE : disponibles.get(i - 2).id;
                    plan.edit().putString("dia" + dia, valor).apply();
                    mostrar();
                }).setNegativeButton(android.R.string.cancel, null);
        if (actual != null) dialogo.setPositiveButton("Entrenar ahora", (d, i) -> iniciar(actual));
        dialogo.show();
    }

    private void iniciar(Rutina rutina) {
        if (iniciando || !historial.esTitular()) return;
        iniciando = true;
        datos.paraEntrenar(rutina.id).addOnCompleteListener(this, tarea -> {
            iniciando = false;
            if (!historial.esTitular()) return;
            if (!tarea.isSuccessful() || !rutina.mismaVersion(tarea.getResult())) {
                Toast.makeText(this, R.string.rutina_comprobar_error, Toast.LENGTH_LONG).show();
                return;
            }
            startActivity(new Intent(this, EntrenamientoActivity.class).putExtra(Rutina.EXTRA, rutina));
        });
    }
}
