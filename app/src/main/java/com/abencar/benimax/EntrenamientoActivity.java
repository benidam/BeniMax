package com.abencar.benimax;

import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.SystemClock;
import android.text.TextUtils;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.ViewFlipper;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseAuth;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Locale;

public class EntrenamientoActivity extends AppCompatActivity {
    private static final String ESTADO = "entrenamiento";
    private static final String EN_RESUMEN = "enResumen";
    private static final int DIRECTO = 0;
    private static final int RESUMEN = 1;
    private final ImagenesEjercicio imagenes = new ImagenesEjercicio();
    private final ArrayList<EjercicioCatalogo> catalogo = new ArrayList<>();
    private VideoEjercicio reproductor;
    private HistorialSesiones historial;
    private Entrenamiento sesion;
    private RegistroSeries registro;
    private EditText peso, reps, rir;
    private TextView reloj;
    private Button guardar, pausa;
    private CountDownTimer contador;
    private String nombreRutina;
    private ViewFlipper pantallas;

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        String uid = FirebaseAuth.getInstance().getUid();
        Rutina plan = (Rutina) getIntent().getSerializableExtra(Rutina.EXTRA);
        if (uid == null || plan == null || !uid.equals(plan.uid) || !plan.sePuedeEntrenar()) {
            cerrarPorSesion();
            return;
        }

        registro = new ViewModelProvider(this).get(RegistroSeries.class);
        registro.archivo = new BorradorEntreno(this, uid);
        boolean recuperarSerie = false;
        if (registro.entrenamiento == null) {
            Entrenamiento anterior = registro.archivo.leer();
            String solicitado = getIntent().getStringExtra("retomar");
            if (estado != null && anterior == null) anterior = (Entrenamiento) estado.getSerializable(ESTADO);
            if (solicitado != null && (anterior == null || !solicitado.equals(anterior.id))) {
                finish();
                return;
            }
            if (anterior != null && !plan.id.equals(anterior.rutinaId)) {
                Toast.makeText(this, "Continúa o finaliza primero " + anterior.plan.nombre, Toast.LENGTH_LONG).show();
                finish();
                return;
            }
            registro.entrenamiento = anterior == null ? plan.iniciar(ahora()) : anterior;
            recuperarSerie = anterior != null && anterior.pendiente != null;
        }
        sesion = registro.entrenamiento;
        plan = sesion.plan;
        if (!uid.equals(sesion.uid) || !plan.id.equals(sesion.rutinaId)) {
            cerrarPorSesion();
            return;
        }

        setContentView(R.layout.pantallas_entrenamiento);
        pantallas = findViewById(R.id.pantallasEntreno);
        nombreRutina = plan.nombre;
        if (nombreRutina.trim().isEmpty()) nombreRutina = getString(R.string.rutina_sin_nombre);
        texto(R.id.tvRutina, nombreRutina);
        peso = findViewById(R.id.etPeso);
        reps = findViewById(R.id.etReps);
        rir = findViewById(R.id.etRir);
        guardar = findViewById(R.id.btnGuardarSerie);
        reloj = findViewById(R.id.tvTemporizador);
        pausa = findViewById(R.id.btnPausa);
        historial = new ViewModelProvider(this).get(HistorialSesiones.class);
        historial.mensaje.observe(this, mensaje -> { mostrarAnterior(); if (pantallas.getDisplayedChild() == RESUMEN) mostrarMarcasResumen(); });
        if (historial.mensaje.getValue() == null) historial.cargar();
        configurarBotones();
        CatalogoEjercicios.cargar((lista, cache, error) -> {
            if (isFinishing() || isDestroyed() || error != 0) return;
            catalogo.addAll(lista);
            // La respuesta tardía nunca debe volver a rellenar los campos de la serie.
            mostrarDemo(sesion.actual().nombre);
        });
        mostrarEjercicio();
        if (recuperarSerie) registro.comprobarSerie();
        persistir();
        observarEntradas();
        if (sesion.fechaFin != 0 || (estado != null && estado.getBoolean(EN_RESUMEN))) resumen();
        if (sesion.fechaFin != 0 && registro.cierre.getValue() == null) {
            registro.cierre.setValue(RegistroSeries.Cierre.ERROR);
        }
        registro.cierre.observe(this, this::mostrarCierre);
        registro.resultado.observe(this, exito -> {
            if (exito == null) return;
            registro.resultado.setValue(null);
            if (pantallas.getDisplayedChild() == RESUMEN) actualizarResumen();
            if (!exito) Toast.makeText(this, R.string.error_envio, Toast.LENGTH_LONG).show();
            mostrarEjercicio();
            actualizarReloj();
        });
    }

    private void cerrarPorSesion() {
        Toast.makeText(this, R.string.sin_rutina, Toast.LENGTH_SHORT).show();
        finish();
    }

    private void configurarBotones() {
        guardar.setOnClickListener(v -> guardarSerie());
        findViewById(R.id.btnAnterior).setOnClickListener(v -> mover(-1));
        findViewById(R.id.btnSiguienteEjercicio).setOnClickListener(v -> mover(1));
        findViewById(R.id.notasEjercicio).setOnClickListener(v -> NotasEjercicio.editar(this, sesion.uid, sesion.actual().nombre));
        findViewById(R.id.cambiarEjercicio).setOnClickListener(v -> cambiarEjercicio());
        findViewById(R.id.btnConfigurar).setOnClickListener(v -> configurarEjercicio());
        findViewById(R.id.btnFinalizar).setOnClickListener(v -> resumen());
        findViewById(R.id.btnContinuarEntreno).setOnClickListener(v -> continuar());
        findViewById(R.id.btnCerrarEntreno).setOnClickListener(v -> {
            if (sesion.pendiente != null) return;
            if (sesion.registradas() == 0) { registro.retirar(); finish(); }
            else registro.finalizar(nombreRutina);
        });
        findViewById(R.id.guardarSalida).setOnClickListener(v -> {
            if (persistir()) finish();
        });
        findViewById(R.id.btnSalirSinHistorial).setOnClickListener(v -> confirmarSalida());
        pausa.setOnClickListener(v -> alternarDescanso());
        findViewById(R.id.btnMasTiempo).setOnClickListener(v -> {
            sesion.descanso.ampliar(ahora());
            actualizarReloj();
        });
        findViewById(R.id.btnSaltar).setOnClickListener(v -> {
            sesion.descanso.saltar();
            actualizarReloj();
        });
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (sesion.fechaFin != 0) confirmarSalida();
                else if (pantallas.getDisplayedChild() == RESUMEN) continuar();
                else resumen();
            }
        });
    }

    private void texto(int id, String valor) {
        TextView vista = findViewById(id);
        vista.setText(valor);
        vista.setVisibility(valor.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void mostrarEjercicio() {
        Entrenamiento.Ejercicio e = sesion.actual();
        int total = sesion.ejercicios.size();
        texto(R.id.tvPosicion, getString(R.string.posicion, sesion.indice + 1, total));
        texto(R.id.tvEjercicioActual, e.nombre);
        mostrarDemo(e.nombre);
        mostrarAnterior();
        texto(R.id.tvSerie, e.completo() ? getString(R.string.series_completas, e.objetivo)
                : getString(R.string.serie_actual, e.efectivas() + 1, e.objetivo));
        mostrarProgreso();
        mostrarDetalles(e);

        boolean libre = sesion.pendiente == null;
        boolean editable = libre && !e.completo();
        ((View) peso.getParent()).setVisibility(e.tipo == TipoSerie.CARGA ? View.VISIBLE : View.GONE);
        ((View) rir.getParent()).setVisibility(e.tipo == TipoSerie.TIEMPO ? View.GONE : View.VISIBLE);
        texto(R.id.unidadSerie, e.tipo == TipoSerie.TIEMPO ? "Segundos" : "Repeticiones");
        android.widget.CheckBox calentar = findViewById(R.id.calentar);
        calentar.setChecked(e.calentamiento);
        calentar.setEnabled(editable);
        calentar.setOnClickListener(v -> { e.calentamiento = calentar.isChecked(); persistir(); });
        findViewById(R.id.cambiarEjercicio).setEnabled(editable && sesion.fechaFin == 0);
        peso.setText(e.peso);
        reps.setText(e.reps);
        rir.setText(e.rir);
        peso.setEnabled(editable);
        reps.setEnabled(editable);
        rir.setEnabled(editable);
        guardar.setEnabled(editable);
        int accion = e.segundos == 0 ? R.string.solo_guardar : R.string.save_set;
        if (e.completo()) accion = R.string.ej_completo;
        guardar.setText(libre ? accion : R.string.guardando);
        findViewById(R.id.btnConfigurar).setEnabled(libre);
        findViewById(R.id.btnAnterior).setEnabled(libre && sesion.indice > 0);
        findViewById(R.id.usarAnterior).setEnabled(editable);
        mostrarRelojSerie();
        findViewById(R.id.btnSiguienteEjercicio).setEnabled(libre && sesion.indice < total - 1);
    }

    private void mostrarAnterior() {
        Button usar = findViewById(R.id.usarAnterior);
        usar.setVisibility(View.GONE);
        texto(R.id.ultimaCarga, "");
        if (!historial.esTitular() || sesion.fechaFin != 0) return;
        Integer estado = historial.mensaje.getValue();
        if (estado == null || estado == R.string.historial_vacio) return;
        if (estado != 0) {
            texto(R.id.ultimaCarga, getString(estado));
            if (estado == R.string.historial_error) {
                usar.setText(R.string.catalogo_reintentar);
                usar.setVisibility(View.VISIBLE);
                usar.setOnClickListener(v -> historial.cargar());
            }
            return;
        }
        java.util.List<SesionGuardada.Serie> series = SesionGuardada.anteriores(
                historial.sesiones, sesion.actual().nombre, sesion.id, sesion.actual().tipo);
        if (series.isEmpty()) {
            if (historial.hayMas) historial.cargar();
            return;
        }
        StringBuilder detalle = new StringBuilder("Última sesión");
        String[] opciones = new String[series.size()];
        for (int i = 0; i < series.size(); i++) {
            SesionGuardada.Serie s = series.get(i);
            opciones[i] = "Serie " + (i + 1) + " · " + TipoSerie.detalle(s.tipo, s.peso, s.reps, s.segundos, s.rir);
            detalle.append("\n").append(opciones[i]);
        }
        texto(R.id.ultimaCarga, detalle.toString());
        if (sesion.pendiente != null || sesion.actual().completo()) return;
        usar.setVisibility(View.VISIBLE);
        usar.setText(R.string.usar_anterior);
        usar.setOnClickListener(v -> new MaterialAlertDialogBuilder(this, R.style.DialogoRutina)
                .setTitle(R.string.usar_anterior).setItems(opciones, (d, i) -> {
                    SesionGuardada.Serie s = series.get(i);
                    String kg = java.math.BigDecimal.valueOf(s.peso).stripTrailingZeros().toPlainString();
                    if (kg.length() > 9 || s.segundos > 99999 || s.reps > 99999 || s.rir > 99999) {
                        Toast.makeText(this, "Valores fuera del rango del formulario", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (s.tipo == TipoSerie.TIEMPO) {
                        reps.setText(String.valueOf(s.segundos));
                        return;
                    }
                    if (s.tipo == TipoSerie.CARGA) peso.setText(kg);
                    reps.setText(String.valueOf(s.reps));
                    rir.setText(String.valueOf(s.rir));
                    persistir();
                }).show());
    }

    private void mostrarDemo(String nombre) {
        // Las rutinas guardan nombres. Si hay homónimos evitamos mostrar un vídeo equivocado.
        EjercicioCatalogo encontrado = null;
        for (EjercicioCatalogo ejercicio : catalogo) {
            if (!ejercicio.nombre.equals(nombre)) continue;
            if (encontrado != null) {
                encontrado = null;
                break;
            }
            encontrado = ejercicio;
        }
        EjercicioCatalogo actual = encontrado;
        imagenes.mostrar(findViewById(R.id.imagenEntreno), actual);
        View boton = findViewById(R.id.demoEntreno);
        boolean disponible = actual != null && actual.tieneVideo();
        boton.setVisibility(disponible ? View.VISIBLE : View.GONE);
        boton.setOnClickListener(disponible ? v -> {
            guardarBorrador();
            reproductor = new VideoEjercicio(this, actual);
        } : null);
    }

    private void mostrarProgreso() {
        int hechas = sesion.realizadas();
        int total = sesion.totalSeries();
        ProgressBar barra = findViewById(R.id.progreso);
        barra.setMax(total);
        barra.setProgress(hechas);
        texto(R.id.tvProgreso, getString(R.string.progreso_entreno, hechas, total,
                sesion.seriesPendientes(), sesion.ejerciciosPendientes()));
    }

    private void mostrarDetalles(Entrenamiento.Ejercicio e) {
        ArrayList<String> objetivos = new ArrayList<>();
        if (!e.pesoPrevisto.isEmpty()) objetivos.add(getString(R.string.objetivo_peso, e.pesoPrevisto));
        if (!e.repsPrevistas.isEmpty()) objetivos.add(e.tipo == TipoSerie.TIEMPO
                ? e.repsPrevistas + " s" : getString(R.string.objetivo_reps, e.repsPrevistas));
        texto(R.id.tvObjetivo, objetivos.isEmpty() ? "" :
                getString(R.string.objetivo_plan, TextUtils.join(" · ", objetivos)));
        ArrayList<String> filas = new ArrayList<>();
        for (Entrenamiento.Serie serie : e.series) {
            filas.add((serie.calentamiento ? "Calentamiento" : "Efectiva") + " · " + (serie.ejercicioReal == null ? e.nombre : serie.ejercicioReal) + " · " +
                    TipoSerie.detalle(serie.tipo, serie.peso, serie.reps, serie.segundos, serie.rir));
        }
        texto(R.id.tvGuardadas, TextUtils.join("\n", filas));
    }

    private boolean persistir() {
        if (peso == null || registro.terminado) return false;
        guardarBorrador();
        if (registro.persistir()) return true;
        Toast.makeText(this, "No se pudo guardar el borrador local", Toast.LENGTH_LONG).show();
        return false;
    }

    private final Runnable guardarCambios = this::persistir;

    private void observarEntradas() {
        android.text.TextWatcher cambios = new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int inicio, int n, int despues) {}
            public void onTextChanged(CharSequence s, int inicio, int antes, int n) {}
            public void afterTextChanged(android.text.Editable texto) {
                peso.removeCallbacks(guardarCambios);
                peso.postDelayed(guardarCambios, 300);
            }
        };
        peso.addTextChangedListener(cambios);
        reps.addTextChangedListener(cambios);
        rir.addTextChangedListener(cambios);
    }

    private void guardarBorrador() {
        Entrenamiento.Ejercicio e = sesion.actual();
        e.peso = peso.getText().toString().trim();
        e.reps = reps.getText().toString().trim();
        e.rir = rir.getText().toString().trim();
    }

    private void mover(int paso) {
        guardarBorrador();
        if (sesion.mover(paso)) {
            mostrarEjercicio();
            actualizarReloj();
            findViewById(R.id.pantallaEntreno).scrollTo(0, 0);
        }
    }

    private void guardarSerie() {
        guardarBorrador();
        try {
            if (!sesion.prepararSerie()) return;
        } catch (IllegalArgumentException error) {
            if (sesion.actual().tipo == TipoSerie.TIEMPO) reps.setError("Indica los segundos realizados");
            else if (sesion.actual().tipo == TipoSerie.LIBRE)
                Toast.makeText(this, "Revisa las repeticiones y el RIR", Toast.LENGTH_LONG).show();
            else Toast.makeText(this, R.string.error_serie, Toast.LENGTH_LONG).show();
            return;
        }
        mostrarEjercicio();
        registro.guardar();
    }

    private void cambiarEjercicio() {
        if (sesion.pendiente != null || sesion.fechaFin != 0) return;
        Entrenamiento.Ejercicio actual = sesion.actual();
        EjercicioCatalogo origen = null;
        for (EjercicioCatalogo e : catalogo) if (e.nombre.equals(actual.nombre)) origen = e;
        if (origen == null || origen.grupo.isEmpty()) {
            Toast.makeText(this, "No hay grupo muscular confirmado", Toast.LENGTH_SHORT).show();
            return;
        }
        final String grupo = origen.grupo, equipo = origen.equipo;
        java.util.List<EjercicioCatalogo> opciones = new ArrayList<>();
        for (EjercicioCatalogo e : catalogo) if (!e.nombre.equals(actual.nombre) && grupo.equals(e.grupo)) opciones.add(e);
        opciones.sort(java.util.Comparator.comparing(e -> !equipo.equals(e.equipo)));
        if (opciones.isEmpty()) { Toast.makeText(this, "Sin alternativas", Toast.LENGTH_SHORT).show(); return; }
        String[] nombres = new String[opciones.size()];
        for (int i = 0; i < nombres.length; i++) nombres[i] = opciones.get(i).nombre + " · " + opciones.get(i).equipo;
        new MaterialAlertDialogBuilder(this).setTitle("Alternativas del mismo grupo")
                .setItems(nombres, (d, i) -> {
                    String elegido = opciones.get(i).nombre;
                    d.dismiss();
                    peso.post(() -> elegirCambio(elegido));
                }).show();
    }

    private void elegirCambio(String nombre) {
        new MaterialAlertDialogBuilder(this).setTitle(nombre + " · Tipo de registro")
                .setSingleChoiceItems(TipoSerie.NOMBRES, sesion.actual().tipo, null)
                .setPositiveButton("Solo esta sesión", (d, i) -> aplicarCambio(nombre, ((AlertDialog)d).getListView().getCheckedItemPosition(), false))
                .setNeutralButton("También en rutina", (d, i) -> {
                    int tipo = ((AlertDialog)d).getListView().getCheckedItemPosition();
                    d.dismiss();
                    peso.post(() -> new MaterialAlertDialogBuilder(this).setTitle("¿Modificar la rutina guardada?")
                            .setMessage("Comprueba técnica y equipamiento. Las sesiones y series anteriores se mantienen.")
                            .setNegativeButton("Cancelar", null).setPositiveButton("Confirmar", (a,b) -> aplicarCambio(nombre,tipo,true)).show());
                }).show();
    }

    private void aplicarCambio(String nombre, int tipo, boolean permanente) {
        if (!sesion.uid.equals(FirebaseAuth.getInstance().getUid())) return;
        guardarBorrador();
        if (!sesion.sustituir(nombre, tipo, ahora())) {
            Toast.makeText(this, "No se puede cambiar durante el reloj o con un borrador anterior incompatible", Toast.LENGTH_LONG).show();
            return;
        }
        persistir();
        mostrarEjercicio();
        if (!permanente) return;
        Rutina original = sesion.plan;
        Rutina copia = original.borrador();
        Rutina.Paso paso = original.pasos.get(sesion.indice);
        copia.pasos.set(sesion.indice, new Rutina.Paso(nombre, paso.series,
                paso.tipo == tipo ? paso.repeticiones : "", paso.descanso, tipo));
        new RutinasUsuario(sesion.uid).guardar(original, copia).addOnCompleteListener(this, t -> {
            if (t.isSuccessful() && Boolean.TRUE.equals(t.getResult())) { sesion.plan = copia; registro.persistir(); }
            Toast.makeText(this, t.isSuccessful() && Boolean.TRUE.equals(t.getResult()) ? "Rutina actualizada" : "Cambio aplicado solo a esta sesión", Toast.LENGTH_LONG).show();
        });
    }

    private void configurarEjercicio() {
        guardarBorrador();
        Entrenamiento.Ejercicio e = sesion.actual();
        View vista = getLayoutInflater().inflate(R.layout.dialogo_objetivos, null);
        EditText cantidad = vista.findViewById(R.id.cantidad);
        EditText carga = vista.findViewById(R.id.carga);
        EditText previstas = vista.findViewById(R.id.previstas);
        EditText segundos = vista.findViewById(R.id.segundos);
        cantidad.setText(String.valueOf(e.objetivo));
        if (e.tipo != TipoSerie.CARGA) {
            carga.setVisibility(View.GONE);
            vista.findViewById(R.id.etiquetaCarga).setVisibility(View.GONE);
        }
        if (e.tipo == TipoSerie.TIEMPO)
            ((TextView) vista.findViewById(R.id.etiquetaPrevistas)).setText("Segundos previstos");
        carga.setText(e.pesoPrevisto);
        previstas.setText(e.repsPrevistas);
        segundos.setText(String.valueOf(e.segundos));

        AlertDialog dialogo = new MaterialAlertDialogBuilder(this).setTitle(e.nombre)
                .setView(vista).setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.aplicar, null).show();
        dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            try {
                e.configurar(Integer.parseInt(cantidad.getText().toString()),
                        carga.getText().toString(), previstas.getText().toString(),
                        Integer.parseInt(segundos.getText().toString()));
            } catch (IllegalArgumentException error) {
                Toast.makeText(this, R.string.error_config, Toast.LENGTH_LONG).show();
                return;
            }
            dialogo.dismiss();
            mostrarEjercicio();
            actualizarReloj();
        });
    }

    private long ahora() {
        return SystemClock.elapsedRealtime();
    }

    // Este contador mide la serie. Es independiente del descanso entre series.
    private final Runnable tickSerie = this::mostrarRelojSerie;

    private void mostrarRelojSerie() {
        Button boton = findViewById(R.id.relojSerie);
        boton.removeCallbacks(tickSerie);
        Entrenamiento.Ejercicio e = sesion.actual();
        boolean visible = e.tipo == TipoSerie.TIEMPO && !e.completo() && sesion.pendiente == null;
        boton.setVisibility(visible ? View.VISIBLE : View.GONE);
        if (!visible) return;
        long ms = e.restanteTrabajo(ahora());
        if (e.finTrabajo != 0 && ms == 0) {
            e.finTrabajo = 0;
            avisar();
            Toast.makeText(this, "Tiempo cumplido. Confirma los segundos realizados.", Toast.LENGTH_SHORT).show();
        }
        boolean marcha = e.finTrabajo != 0;
        reps.setEnabled(!marcha && ms == 0);
        guardar.setEnabled(!marcha && ms == 0);
        findViewById(R.id.btnConfigurar).setEnabled(!marcha && ms == 0);
        findViewById(R.id.usarAnterior).setEnabled(!marcha && ms == 0);
        boton.setText(ms == 0 ? "Iniciar cuenta atrás" :
                (marcha ? "Pausar · " : "Continuar · ") + ((ms + 999) / 1000) + " s");
        if (marcha) boton.postDelayed(tickSerie, 250);
        boton.setOnClickListener(v -> {
            long tiempo = e.restanteTrabajo(ahora());
            if (e.finTrabajo != 0) {
                e.pausaTrabajo = tiempo;
                e.finTrabajo = 0;
                new MaterialAlertDialogBuilder(this).setTitle("Serie en pausa")
                        .setMessage("Puedes continuar o detener el reloj y escribir el tiempo realizado.")
                        .setPositiveButton("Mantener pausa", null)
                        .setNegativeButton("Detener", (d, i) -> {
                            e.pausaTrabajo = 0;
                            reps.setText("");
                            mostrarRelojSerie();
                            persistir();
                        }).show();
            } else {
                if (tiempo == 0) {
                    try { tiempo = Integer.parseInt(reps.getText().toString()) * 1000L; }
                    catch (NumberFormatException ignorada) { tiempo = 0; }
                }
                if (tiempo <= 0) { reps.setError("Indica los segundos"); return; }
                e.finTrabajo = ahora() + tiempo;
                e.pausaTrabajo = 0;
            }
            mostrarRelojSerie();
            persistir();
        });
    }

    private void alternarDescanso() {
        long instante = ahora();
        Entrenamiento.Descanso descanso = sesion.descanso;
        if (descanso.activo()) {
            descanso.pausar(instante);
        } else {
            long tiempo = descanso.restante(instante);
            descanso.iniciar(tiempo > 0 ? tiempo : sesion.actual().segundos * 1000L, instante);
        }
        actualizarReloj();
    }

    private String formatoTiempo(long segundos) {
        return String.format(Locale.getDefault(), "%02d:%02d", segundos / 60, segundos % 60);
    }

    private void actualizarReloj() {
        if (contador != null) contador.cancel();
        persistir();
        if (sesion.fechaFin != 0) return;
        Entrenamiento.Descanso descanso = sesion.descanso;
        long restante = descanso.restante(ahora());
        boolean activo = descanso.activo();
        int segundos = sesion.actual().segundos;
        TextView estado = findViewById(R.id.estadoDescanso);
        if (activo) {
            estado.setText(R.string.rest);
            pausa.setText(R.string.pausar);
        } else if (restante > 0) {
            estado.setText(R.string.descanso_pausa);
            pausa.setText(R.string.reanudar);
        } else {
            estado.setText(segundos == 0 ? getString(R.string.descanso_desactivado)
                    : getString(R.string.descanso_configurado, formatoTiempo(segundos)));
            pausa.setText(R.string.iniciar);
        }
        pausa.setEnabled(restante > 0 || segundos > 0);
        findViewById(R.id.btnSaltar).setEnabled(restante > 0);
        reloj.setText(formatoTiempo((restante + 999) / 1000));
        if (!activo) return;
        contador = new CountDownTimer(restante, 250) {
            @Override
            public void onTick(long ms) {
                reloj.setText(formatoTiempo((ms + 999) / 1000));
            }

            @Override
            public void onFinish() {
                descanso.saltar();
                actualizarReloj();
                estado.setText(R.string.descanso_listo);
                Toast.makeText(EntrenamientoActivity.this, R.string.fin_descanso, Toast.LENGTH_LONG).show();
                avisar();
            }
        };
        contador.start();
    }

    private void avisar() {
        AudioManager audio = getSystemService(AudioManager.class);
        if (audio == null || audio.getRingerMode() != AudioManager.RINGER_MODE_NORMAL) return;
        try {
            ToneGenerator tono = new ToneGenerator(AudioManager.STREAM_NOTIFICATION, 65);
            tono.startTone(ToneGenerator.TONE_PROP_BEEP, 220);
            new android.os.Handler(getMainLooper()).postDelayed(tono::release, 300);
        } catch (RuntimeException error) {
            // El aviso visual sigue disponible si el dispositivo no admite el tono.
            android.util.Log.w("BeniMax", "No se pudo emitir el aviso", error);
        }
    }

    private void mostrarMarcasResumen() {
        if (historial == null || !historial.esTitular()) return;
        Integer estado = historial.mensaje.getValue();
        if (Integer.valueOf(R.string.historial_vacio).equals(estado)) {
            texto(R.id.marcasResumen, "Sin sesiones anteriores para comparar");
            return;
        }
        if (estado == null || estado != 0 || historial.hayMas) {
            texto(R.id.marcasResumen, "Récords pendientes de comprobar");
            if (Integer.valueOf(0).equals(estado) && historial.hayMas) historial.cargar();
            return;
        }
        java.util.Map<String,Double> nuevas = new java.util.TreeMap<>();
        for (Entrenamiento.Ejercicio e:sesion.ejercicios) for (Entrenamiento.Serie s:e.series)
            if (!s.calentamiento && s.tipo==TipoSerie.CARGA && s.peso>0)
                nuevas.merge(s.ejercicioReal==null?e.nombre:s.ejercicioReal,s.peso,Math::max);
        StringBuilder marcas=new StringBuilder();
        for (java.util.Map.Entry<String,Double> par:nuevas.entrySet()) {
            double anterior=0;
            Double ultima=null;
            for(SesionGuardada s:historial.sesiones) {
                if(s.id.equals(sesion.id)) continue;
                Double kg=s.cargas.get(par.getKey());
                if(kg!=null){ anterior=Math.max(anterior,kg); if(ultima==null) ultima=kg; }
            }
            if(anterior>0 && par.getValue()>anterior) marcas.append("★ Récord · ").append(par.getKey()).append(" +").append(NumberFormat.getInstance().format(par.getValue()-anterior)).append(" kg\n");
            else if(ultima!=null) marcas.append(par.getKey()).append(" · ").append(par.getValue()).append(" kg / anterior ").append(ultima).append(" kg\n");
        }
        texto(R.id.marcasResumen,marcas.length()==0 ? "Sin marcas comparables" : marcas.toString());
    }

    private void actualizarResumen() {
        texto(R.id.resumenRutina, nombreRutina);
        long duracion = sesion.fechaFin == 0 ? ahora() - sesion.inicio : sesion.fechaFin - sesion.fechaInicio;
        String mensaje = getString(R.string.resumen_datos, sesion.completados(),
                sesion.ejercicios.size(), sesion.realizadas(), sesion.totalSeries(),
                formatoTiempo(duracion / 1000));
        if (sesion.realizadas() > 0) {
            mensaje += getString(R.string.volumen, NumberFormat.getInstance().format(sesion.volumen()));
        }
        texto(R.id.resumenTotales, mensaje);
        TarjetasMetricas.pintar(findViewById(R.id.tarjetasResumen),
                "DURACIÓN", formatoTiempo(duracion/1000), "EJERCICIOS COMPLETOS", sesion.completados()+"/"+sesion.ejercicios.size(),
                "EFECTIVAS", sesion.realizadas()+"/"+sesion.totalSeries(), "CALENTAMIENTO", String.valueOf(sesion.registradas()-sesion.realizadas()),
                "VOLUMEN · KG", NumberFormat.getInstance().format(sesion.volumen()));
        mostrarMarcasResumen();
        if (sesion.fechaFin == 0) {
            findViewById(R.id.guardarSalida).setEnabled(sesion.pendiente == null);
            boolean pendiente = sesion.pendiente != null;
            findViewById(R.id.btnCerrarEntreno).setEnabled(!pendiente);
            findViewById(R.id.btnSalirSinHistorial).setVisibility(pendiente ? View.VISIBLE : View.GONE);
            String aviso = sesion.registradas() == 0 ? getString(R.string.sesion_vacia) : "";
            texto(R.id.avisoResumen, pendiente ? getString(R.string.pendiente_salida) : aviso);
        }

        android.widget.LinearLayout filas = findViewById(R.id.resumenEjercicios);
        filas.removeAllViews();
        for (Entrenamiento.Ejercicio e : sesion.ejercicios) {
            java.util.LinkedHashSet<String> movimientos = new java.util.LinkedHashSet<>();
            for (Entrenamiento.Serie serie:e.series) movimientos.add(serie.ejercicioReal == null ? e.nombre : serie.ejercicioReal);
            if (movimientos.isEmpty()) movimientos.add(e.nombre);
            new TarjetaRutina(filas,TextUtils.join(" / ",movimientos),e.efectivas()+"/"+e.objetivo+" series efectivas",null);
        }
    }

    private void mostrarCierre(RegistroSeries.Cierre estado) {
        if (estado == RegistroSeries.Cierre.GUARDADA) {
            Toast.makeText(this, R.string.sesion_guardada, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        actualizarReloj();
        actualizarResumen();
        boolean enviando = estado == RegistroSeries.Cierre.ENVIANDO;
        findViewById(R.id.guardarSalida).setEnabled(!enviando);
        int aviso = R.string.sesion_error;
        if (enviando) aviso = R.string.sesion_enviando;
        if (estado == RegistroSeries.Cierre.PERMISO) aviso = R.string.sesion_permiso;
        if (estado == RegistroSeries.Cierre.CONFLICTO) aviso = R.string.sesion_conflicto;
        texto(R.id.avisoResumen, getString(aviso));
        Button cerrar = findViewById(R.id.btnCerrarEntreno);
        cerrar.setEnabled(!enviando && estado != RegistroSeries.Cierre.CONFLICTO);
        cerrar.setText(enviando ? R.string.sesion_enviando : R.string.sesion_reintentar);
        findViewById(R.id.btnContinuarEntreno).setVisibility(View.GONE);
        findViewById(R.id.btnSalirSinHistorial).setVisibility(enviando ? View.GONE : View.VISIBLE);
    }

    private void confirmarSalida() {
        if (registro.cierre.getValue() == RegistroSeries.Cierre.ENVIANDO) return;
        new MaterialAlertDialogBuilder(this)
                .setMessage(R.string.sesion_confirmar_salida)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.sesion_salir, (dialogo, boton) -> { registro.retirar(); finish(); }).show();
    }

    private void resumen() {
        guardarBorrador();
        InputMethodManager teclado = getSystemService(InputMethodManager.class);
        if (teclado != null) teclado.hideSoftInputFromWindow(peso.getWindowToken(), 0);
        actualizarResumen();
        pantallas.setDisplayedChild(RESUMEN);
        findViewById(R.id.pantallaResumen).scrollTo(0, 0);
    }

    private void continuar() {
        pantallas.setDisplayedChild(DIRECTO);
        actualizarReloj();
    }

    @Override
    protected void onSaveInstanceState(Bundle estado) {
        if (peso != null) {
            guardarBorrador();
            estado.putSerializable(ESTADO, sesion);
            estado.putBoolean(EN_RESUMEN, pantallas.getDisplayedChild() == RESUMEN);
        }
        super.onSaveInstanceState(estado);
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (sesion == null || isFinishing()) return;
        if (!sesion.uid.equals(FirebaseAuth.getInstance().getUid())) {
            cerrarPorSesion();
            return;
        }
        actualizarReloj();
        mostrarRelojSerie();
    }

    @Override
    protected void onDestroy() {
        imagenes.cerrar();
        super.onDestroy();
    }

    @Override
    protected void onPause() {
        if (peso != null) {
            peso.removeCallbacks(guardarCambios);
            persistir();
        }
        super.onPause();
    }

    @Override
    protected void onStop() {
        if (reproductor != null) reproductor.cerrar();
        if (contador != null) contador.cancel();
        if (peso != null) findViewById(R.id.relojSerie).removeCallbacks(tickSerie);
        super.onStop();
    }
}