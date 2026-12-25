package com.abencar.benimax;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseAuth;

import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

public class HistorialActivity extends AppCompatActivity {
    private final SimpleDateFormat fecha = new SimpleDateFormat("dd/MM/yyyy · HH:mm:ss", Locale.ROOT);
    private final NumberFormat numero = NumberFormat.getNumberInstance(Locale.getDefault());
    private HistorialSesiones historial;
    private LinearLayout filas;
    private Button accion;
    private AlertDialog dialogo;
    private ColaSesiones cola;
    private final FirebaseAuth.AuthStateListener cambioCuenta = auth -> comprobarCuenta();

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        setContentView(R.layout.activity_historial);
        historial = new ViewModelProvider(this).get(HistorialSesiones.class);
        if (!comprobarCuenta()) return;
        String uid = FirebaseAuth.getInstance().getUid();
        cola = new ColaSesiones(this, uid);
        new AvisoSincronizacion(this, findViewById(R.id.sincronizacionHistorial), uid);
        findViewById(R.id.reintentarSesionesPendientes).setOnClickListener(v -> SincronizarSesiones.reintentar(this, uid));
        filas = findViewById(R.id.filasHistorial);
        accion = findViewById(R.id.accionHistorial);
        accion.setOnClickListener(v -> historial.cargar());
        findViewById(R.id.volverHistorial).setOnClickListener(v -> finish());
        findViewById(R.id.btnCargas).setOnClickListener(v -> elegirEjercicio());
        historial.mensaje.observe(this, this::mostrar);
        ColaSesiones.cambios().observe(this, cambio -> {
            if (!uid.equals(cambio.uid) || !historial.esTitular()) return;
            mostrarPendientes();
            if (cambio.confirmado) {
                filas.removeAllViews();
                historial.recargar();
            }
        });
        if (historial.mensaje.getValue() == null) historial.cargar();
    }

    private void mostrar(int mensaje) {
        if (!comprobarCuenta()) return;
        TextView estado = findViewById(R.id.estadoHistorial);
        estado.setVisibility(mensaje == 0 ? View.GONE : View.VISIBLE);
        if (mensaje != 0) estado.setText(mensaje);
        boolean error = mensaje != 0 && mensaje != R.string.historial_vacio
                && mensaje != R.string.historial_cargando;
        accion.setText(error ? R.string.historial_reintentar : R.string.historial_mas);
        accion.setVisibility(error || (mensaje == 0 && historial.hayMas) ? View.VISIBLE : View.GONE);
        if (historial.sesiones.isEmpty()) filas.removeAllViews();
        for (int i = filas.getChildCount(); i < historial.sesiones.size(); i++) agregarFila(i);
        mostrarPendientes();
        mostrarSemana();
    }

    private void mostrarSemana() {
        View resumen = findViewById(R.id.resumenSemanal);
        resumen.setVisibility(historial.sesiones.isEmpty() ? View.GONE : View.VISIBLE);
        Estadisticas semana = Estadisticas.semana(historial.sesiones, historial.hayMas, Calendar.getInstance());
        TextView texto = findViewById(R.id.actividadSemanal);
        texto.setText(semana.semanaCompleta ? getString(R.string.historial_semana_resumen,
                semana.sesiones, semana.series, duracion(semana.duracion), numero.format(semana.volumen))
                : getString(R.string.historial_semana_incompleta));
    }

    private void agregarFila(int posicion) {
        SesionGuardada sesion = historial.sesiones.get(posicion);
        View fila = getLayoutInflater().inflate(R.layout.item_rutina, filas, false);
        TextView titulo = fila.findViewById(R.id.nombreRutina);
        TextView datos = fila.findViewById(R.id.detalleRutina);
        titulo.setText(sesion.nombre);
        datos.setText(getString(R.string.historial_fila, fecha.format(new Date(sesion.fin)),
                duracion(sesion.duracion), sesion.series.size(), numero.format(sesion.volumen)));
        fila.setOnClickListener(v -> detalle(posicion));
        filas.addView(fila);
    }

    private String duracion(long milisegundos) {
        long s = milisegundos / 1000;
        if (s < 3600) return getString(R.string.historial_minutos, s / 60, s % 60);
        return getString(R.string.historial_duracion, s / 3600, s / 60 % 60, s % 60);
    }

    private void detalle(int posicion) {
        detalle(historial.sesiones.get(posicion), posicion);
    }

    private void detalle(SesionGuardada sesion, int posicion) {
        StringBuilder texto = new StringBuilder(getString(R.string.historial_detalle,
                fecha.format(new Date(sesion.inicio)), fecha.format(new Date(sesion.fin)),
                duracion(sesion.duracion), sesion.series.size(), numero.format(sesion.volumen)));
        SesionGuardada anterior = posicion < 0 ? null : Estadisticas.anterior(historial.sesiones, posicion);
        if (anterior != null) {
            double diferencia = sesion.volumen - anterior.volumen;
            texto.append(getString(R.string.historial_comparacion, fecha.format(new Date(anterior.fin)),
                    sesion.series.size() - anterior.series.size(),
                    (diferencia > 0 ? "+" : "") + numero.format(diferencia)));
        } else if (posicion >= 0) {
            texto.append(getString(historial.hayMas ? R.string.historial_falta_anterior
                    : R.string.historial_sin_anterior));
        }
        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL); panel.setPadding(16,12,16,12); scroll.addView(panel);
        TarjetasMetricas.pintar(panel,"DURACIÓN",duracion(sesion.duracion),"EFECTIVAS",String.valueOf(sesion.efectivas()),"VOLUMEN · KG",numero.format(sesion.volumen),"CALENTAMIENTO",String.valueOf(sesion.series.size()-sesion.efectivas()));
        new TarjetaRutina(panel,"Datos de la sesión",texto.toString(),null);
        texto.setLength(0);
        long ejercicio = -1;
        int n = 0;
        String ultimoNombre = "";
        for (SesionGuardada.Serie serie : sesion.series) {
            if (ejercicio != serie.posicion || !serie.ejercicio.equals(ultimoNombre)) {
                if (n > 0) new TarjetaRutina(panel,ultimoNombre,texto.toString().trim(),null);
                texto.setLength(0);
                ejercicio = serie.posicion;
                ultimoNombre = serie.ejercicio;
                n = 0;
            }
            texto.append("\nSerie ").append(++n).append(serie.calentamiento ? " · Calentamiento · " : " · Efectiva · ").append(
                    TipoSerie.detalle(serie.tipo, serie.peso, serie.reps, serie.segundos, serie.rir));
        }
        if (n > 0) new TarjetaRutina(panel,ultimoNombre,texto.toString().trim(),null);
        dialogo = new MaterialAlertDialogBuilder(this).setTitle(sesion.nombre).setView(scroll).setPositiveButton(android.R.string.ok,null).show();
    }

    private void mostrarPendientes() {
        if (!historial.esTitular() || cola == null) return;
        LinearLayout locales = findViewById(R.id.filasPendientesHistorial);
        locales.removeAllViews();
        boolean reintentar = false;
        for (SesionPendiente entrada : cola.listar()) {
            SesionGuardada sesion = entrada.detalle();
            if (entrada.estado == SesionPendiente.Estado.PENDIENTE
                    && historial.sesiones.stream().anyMatch(remota -> remota.id.equals(sesion.id))) continue;
            int estado;
            switch (entrada.estado) {
                case PERMISO: estado = R.string.sesion_pendiente_permiso; reintentar = true; break;
                case CONFLICTO: estado = R.string.sesion_pendiente_conflicto; break;
                case RECHAZADA: estado = R.string.sesion_pendiente_rechazada; break;
                default: estado = R.string.sesion_pendiente_red; reintentar = true; break;
            }
            String subtitulo = fecha.format(new Date(sesion.fin)) + "\n" + getString(estado);
            new TarjetaRutina(locales, sesion.nombre, subtitulo, () -> detalle(sesion, -1));
        }
        findViewById(R.id.panelPendientesHistorial).setVisibility(locales.getChildCount() == 0 ? View.GONE : View.VISIBLE);
        findViewById(R.id.reintentarSesionesPendientes).setVisibility(reintentar ? View.VISIBLE : View.GONE);
    }

    private void elegirEjercicio() {
        Set<String> nombres = new TreeSet<>();
        for (SesionGuardada sesion : historial.sesiones) nombres.addAll(sesion.cargas.keySet());
        if (nombres.isEmpty()) {
            mostrarDialogo("Evolución de cargas", "No hay series con peso en las sesiones cargadas.");
            return;
        }
        String[] opciones = nombres.toArray(new String[0]);
        dialogo = new MaterialAlertDialogBuilder(this).setTitle(R.string.catalogo_seleccionar)
                .setItems(opciones, (d, i) -> evolucion(opciones[i])).show();
    }

    private void evolucion(String ejercicio) {
        SesionGuardada mejor = Estadisticas.maxima(historial.sesiones, ejercicio, historial.hayMas);
        StringBuilder texto = new StringBuilder();
        if (mejor == null) {
            texto.append(getString(historial.hayMas ? R.string.historial_marca_pendiente
                    : R.string.historial_sin_marca));
        } else {
            texto.append(getString(R.string.historial_marca, numero.format(mejor.cargas.get(ejercicio)),
                    fecha.format(new Date(mejor.fin))));
        }
        texto.append(getString(R.string.historial_maximos));
        for (SesionGuardada sesion : historial.sesiones) {
            Double carga = sesion.cargas.get(ejercicio);
            if (carga != null) texto.append(getString(R.string.historial_carga,
                    fecha.format(new Date(sesion.fin)), numero.format(carga)));
        }
        mostrarDialogo(ejercicio, texto);
    }

    private void mostrarDialogo(String titulo, CharSequence contenido) {
        dialogo = new MaterialAlertDialogBuilder(this).setTitle(titulo).setMessage(contenido)
                .setPositiveButton(android.R.string.ok, null).show();
    }

    private boolean comprobarCuenta() {
        if (historial.esTitular()) return true;
        if (dialogo != null) dialogo.dismiss();
        findViewById(R.id.pantallaHistorial).setVisibility(View.GONE);
        finish();
        return false;
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (comprobarCuenta()) {
            FirebaseAuth.getInstance().addAuthStateListener(cambioCuenta);
            mostrarSemana();
            mostrarPendientes();
        }
    }

    @Override
    protected void onStop() {
        FirebaseAuth.getInstance().removeAuthStateListener(cambioCuenta);
        super.onStop();
    }
}
