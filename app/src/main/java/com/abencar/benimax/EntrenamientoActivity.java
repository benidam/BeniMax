package com.abencar.benimax;

import android.content.Intent;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.SystemClock;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextUtils;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.Chronometer;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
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
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class EntrenamientoActivity extends AppCompatActivity {
    private static final String ID_ESTADO = "idEntrenamiento";
    private static final String EN_RESUMEN = "enResumen";
    private static final String EN_OPCIONES = "enOpciones";
    private static final int DIRECTO = 0;
    private static final int OPCIONES = 1;
    private static final int RESUMEN = 2;
    private final ImagenesEjercicio imagenes = new ImagenesEjercicio();
    private final ArrayList<EjercicioCatalogo> catalogo = new ArrayList<>();
    private VideoEjercicio reproductor;
    private HistorialSesiones historial;
    private Entrenamiento sesion;
    private RegistroSeries registro;
    private EditText peso, reps, rir;
    private TextView reloj;
    private Chronometer tiempoEntrenando;
    private Button guardar, pausa;
    private CountDownTimer contador;
    private boolean visible;
    private String nombreRutina;
    private ViewFlipper pantallas;
    private ListaEjerciciosEntreno listaEntreno;

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        String uid = FirebaseAuth.getInstance().getUid();
        Rutina plan = (Rutina) getIntent().getSerializableExtra(Rutina.EXTRA);
        String cuentaAviso = getIntent().getStringExtra(AvisosDescanso.CUENTA);
        if (cuentaAviso != null && cuentaAviso.equals(uid)) {
            Entrenamiento borrador = new BorradorEntreno(this, uid).leer();
            if (borrador != null && borrador.id.equals(getIntent().getStringExtra(AvisosDescanso.RETOMAR))) {
                plan = borrador.plan;
            }
        }
        if (uid == null || plan == null || !uid.equals(plan.uid) || !plan.sePuedeEntrenar()) {
            cerrarPorSesion();
            return;
        }

        registro = new ViewModelProvider(this).get(RegistroSeries.class);
        registro.archivo = new BorradorEntreno(this, uid);
        boolean recuperarSerie = false;
        if (registro.entrenamiento == null) {
            Entrenamiento anterior = registro.archivo.leer();
            String solicitado = getIntent().getStringExtra(AvisosDescanso.RETOMAR);
            if (estado != null && estado.getString(ID_ESTADO) != null) solicitado = estado.getString(ID_ESTADO);
            if (anterior != null && new ColaSesiones(this, uid).contiene(anterior.id)) {
                registro.archivo.retirar(anterior.id);
                anterior = null;
            }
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
        new AvisoSincronizacion(this, findViewById(R.id.sincronizacionEntreno), uid);
        pantallas = findViewById(R.id.pantallasEntreno);
        nombreRutina = plan.nombre;
        if (nombreRutina.trim().isEmpty()) nombreRutina = getString(R.string.rutina_sin_nombre);
        texto(R.id.tvRutina, nombreRutina);
        peso = findViewById(R.id.etPeso);
        reps = findViewById(R.id.etReps);
        rir = findViewById(R.id.etRir);
        guardar = findViewById(R.id.btnGuardarSerie);
        reloj = findViewById(R.id.tvTemporizador);
        tiempoEntrenando = findViewById(R.id.tiempoEntrenando);
        pausa = findViewById(R.id.btnPausa);
        historial = new ViewModelProvider(this).get(HistorialSesiones.class);
        listaEntreno = new ListaEjerciciosEntreno(findViewById(R.id.pantallaListaEntreno), sesion,
                nombreRutina, imagenes, new ListaEjerciciosEntreno.Acciones() {
            public void opciones(int ejercicio) { mostrarOpciones(ejercicio); }
            public void editar(int ejercicio, int fila, boolean marcar) {
                editarFila(sesion.ejercicios.get(ejercicio), fila, marcar);
            }
            public void marcar(int ejercicio, int fila, boolean marcada) {
                marcarFila(sesion.ejercicios.get(ejercicio), fila, marcada);
            }
            public void anadir(int ejercicio) { anadirFila(sesion.ejercicios.get(ejercicio)); }
        });
        historial.mensaje.observe(this, mensaje -> {
            mostrarAnterior();
            mostrarLista();
            if (pantallas.getDisplayedChild() == RESUMEN) mostrarMarcasResumen();
        });
        if (historial.mensaje.getValue() == null) historial.cargar();
        configurarBotones();
        CatalogoEjercicios.cargarConPersonales((lista, cache, error) -> {
            if (isFinishing() || isDestroyed() || error != 0) return;
            catalogo.addAll(lista);
            // La respuesta tardía nunca debe volver a rellenar los campos de la serie.
            mostrarDemo(sesion.actual().nombre);
            mostrarLista();
        });
        mostrarEjercicio();
        if (recuperarSerie) registro.comprobarSerie();
        persistir();
        observarEntradas();
        if (sesion.fechaFin != 0 || (estado != null && estado.getBoolean(EN_RESUMEN))) resumen();
        else if (estado != null && estado.getBoolean(EN_OPCIONES)) mostrarPantalla(OPCIONES);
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

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (sesion != null && sesion.uid.equals(intent.getStringExtra(AvisosDescanso.CUENTA))
                && sesion.id.equals(intent.getStringExtra(AvisosDescanso.RETOMAR))
                && sesion.uid.equals(FirebaseAuth.getInstance().getUid())) actualizarReloj();
    }

    private void configurarBotones() {
        guardar.setOnClickListener(v -> guardarSerie());
        findViewById(R.id.volverListaEntreno).setOnClickListener(v -> continuar());
        findViewById(R.id.finalizarDesdeLista).setOnClickListener(v -> resumen());
        findViewById(R.id.descansoDesdeLista).setOnClickListener(v -> {
            if (!sesion.seleccionEditable()) return;
            mostrarOpciones(sesion.indice);
            ScrollView detalles = findViewById(R.id.pantallaEntreno);
            View descanso = findViewById(R.id.estadoDescanso);
            detalles.post(() -> detalles.smoothScrollTo(0,
                    ((View) descanso.getParent()).getTop()));
        });
        findViewById(R.id.btnAnterior).setOnClickListener(v -> mover(-1));
        findViewById(R.id.btnSiguienteEjercicio).setOnClickListener(v -> mover(1));
        findViewById(R.id.notasEjercicio).setOnClickListener(v -> NotasEjercicio.editar(this, sesion.uid, sesion.actual().nombre));
        findViewById(R.id.cambiarEjercicio).setOnClickListener(v -> cambiarEjercicio());
        findViewById(R.id.btnConfigurar).setOnClickListener(v -> configurarEjercicio());
        findViewById(R.id.btnFinalizar).setOnClickListener(v -> resumen());
        findViewById(R.id.btnContinuarEntreno).setOnClickListener(v -> continuar());
        findViewById(R.id.btnCerrarEntreno).setOnClickListener(v -> {
            if (sesion.pendiente == null && sesion.registradas() > 0) registro.finalizar(this, nombreRutina);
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
        findViewById(R.id.btnMenosTiempo).setOnClickListener(v -> {
            sesion.descanso.reducir(ahora());
            actualizarReloj();
        });
        findViewById(R.id.habilitarAvisosDescanso).setOnClickListener(v ->
                startActivity(new Intent(this, ConfiguracionActivity.class)
                        .putExtra(ConfiguracionActivity.AVISOS_DESCANSO, true)));
        findViewById(R.id.btnSaltar).setOnClickListener(v -> {
            sesion.descanso.saltar();
            actualizarReloj();
        });
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (sesion.fechaFin != 0) confirmarSalida();
                else if (pantallas.getDisplayedChild() != DIRECTO) continuar();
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
        mostrarLista();

        boolean libre = sesion.seleccionEditable();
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
        int accion = e.segundos == 0 ? R.string.marcar_serie : R.string.marcar_serie_descanso;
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

    private EjercicioCatalogo buscarEnCatalogo(String nombre) {
        // Las rutinas guardan nombres. Si hay homónimos evitamos mostrar un vídeo equivocado.
        EjercicioCatalogo encontrado = null;
        for (EjercicioCatalogo ejercicio : catalogo) {
            if (!ejercicio.nombre.equals(nombre)) continue;
            if (encontrado != null) return null;
            encontrado = ejercicio;
        }
        return encontrado;
    }

    private void mostrarDemo(String nombre) {
        EjercicioCatalogo actual = buscarEnCatalogo(nombre);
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
    }

    private List<SesionGuardada> historialDisponible() {
        return historial.esTitular() ? historial.sesiones : Collections.emptyList();
    }

    private void mostrarLista() {
        listaEntreno.mostrar(historialDisponible(), this::buscarEnCatalogo);
    }

    private void mostrarOpciones(int indice) {
        guardarBorrador();
        if (!sesion.seleccionar(indice)) return;
        mostrarEjercicio();
        mostrarPantalla(OPCIONES);
        actualizarReloj();
        findViewById(R.id.pantallaEntreno).scrollTo(0, 0);
    }

    private void anadirFila(Entrenamiento.Ejercicio ejercicio) {
        int objetivo = ejercicio.objetivo;
        int siguiente = Math.max(objetivo, ejercicio.filasEfectivasGuardadas()) + 1;
        if (!sesion.seleccionEditable() || siguiente > 99) return;
        ejercicio.objetivo = siguiente;
        if (!persistir()) ejercicio.objetivo = objetivo;
        else mostrarLista();
    }

    private void marcarFila(Entrenamiento.Ejercicio ejercicio, int posicion, boolean marcada) {
        Entrenamiento.Serie serie = ejercicio.fila(posicion);
        if (!sesion.seleccionEditable() || serie == null || !puedeMarcar(ejercicio, serie, marcada)) return;
        if (!sesion.marcar(ejercicio, serie, marcada)) return;
        Entrenamiento.Descanso descansoAnterior = sesion.descanso;
        if (marcada) iniciarDescanso(ejercicio);
        if (!persistir()) {
            serie.desmarcada = marcada;
            sesion.descanso = descansoAnterior;
            return;
        }
        mostrarEjercicio();
        actualizarReloj();
    }

    private boolean puedeMarcar(Entrenamiento.Ejercicio ejercicio, Entrenamiento.Serie serie, boolean marcada) {
        if (!marcada) return true;
        if (!serie.calentamiento && ejercicio.completo()) {
            Toast.makeText(this, R.string.limite_series_marcadas, Toast.LENGTH_SHORT).show();
            return false;
        }
        if (ejercicio.restanteTrabajo(ahora()) > 0) {
            Toast.makeText(this, R.string.serie_con_reloj_activo, Toast.LENGTH_SHORT).show();
            return false;
        }
        return true;
    }

    private void iniciarDescanso(Entrenamiento.Ejercicio ejercicio) {
        sesion.descanso = new Entrenamiento.Descanso();
        sesion.descanso.iniciar(ejercicio.segundos * 1000L, ahora());
    }

    private void editarFila(Entrenamiento.Ejercicio ejercicio, int posicion, boolean marcar) {
        if (!sesion.seleccionEditable()) return;
        Entrenamiento.Serie original = ejercicio.fila(posicion);
        boolean existente = original != null && !original.vacia();
        Entrenamiento.Ejercicio valores = new Entrenamiento.Ejercicio(
                existente && original.ejercicioReal != null ? original.ejercicioReal : ejercicio.nombre);
        valores.tipo = existente ? original.tipo : ejercicio.tipo;
        valores.calentamiento = existente && original.calentamiento;
        boolean porTiempo = valores.tipo == TipoSerie.TIEMPO;

        int numero = 1;
        for (int i = 0; i < Math.min(posicion, ejercicio.series.size()); i++) {
            if (!ejercicio.series.get(i).calentamiento) numero++;
        }
        List<SesionGuardada.Serie> anteriores = SesionGuardada.anteriores(
                historialDisponible(), valores.nombre, sesion.id, valores.tipo);
        SesionGuardada.Serie anterior = numero <= anteriores.size() ? anteriores.get(numero - 1) : null;
        if (existente) {
            valores.peso = pesoSinFormato(original.peso);
            valores.reps = String.valueOf(porTiempo ? original.segundos : original.reps);
            valores.rir = String.valueOf(original.rir);
        } else {
            valores.peso = ejercicio.peso;
            valores.reps = ejercicio.reps;
            valores.rir = ejercicio.rir;
            if (anterior != null) {
                if (valores.peso.isEmpty()) valores.peso = pesoSinFormato(anterior.peso);
                if (valores.reps.isEmpty()) valores.reps = String.valueOf(porTiempo ? anterior.segundos : anterior.reps);
                if (valores.rir.isEmpty()) valores.rir = String.valueOf(anterior.rir);
            }
            if (valores.rir.isEmpty()) valores.rir = "0";
        }

        if (marcar) {
            try {
                Entrenamiento.Serie lista = new Entrenamiento.Serie(valores);
                aplicarFila(ejercicio, posicion, lista, true);
                return;
            } catch (IllegalArgumentException ignorada) {
                // Pedir los valores que falten antes de marcar.
            }
        }

        LinearLayout campos = new LinearLayout(this);
        campos.setOrientation(LinearLayout.VERTICAL);
        int margen = (int) (24 * getResources().getDisplayMetrics().density);
        campos.setPadding(margen, 0, margen, 0);
        ScrollView contenido = new ScrollView(this);
        contenido.addView(campos);
        EditText carga = valores.tipo == TipoSerie.CARGA
                ? campoEdicion(campos, getString(R.string.weight), valores.peso, true) : null;
        EditText cantidad = campoEdicion(campos, porTiempo ? "Segundos" : "Repeticiones", valores.reps, false);
        EditText reserva = porTiempo ? null : campoEdicion(campos, "RIR", valores.rir, false);
        AlertDialog dialogo = new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.editar_serie_numero, numero, valores.nombre))
                .setView(contenido)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(marcar ? R.string.marcar_serie : R.string.aplicar, null).show();
        dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            valores.peso = carga == null ? "" : carga.getText().toString().trim();
            valores.reps = cantidad.getText().toString().trim();
            valores.rir = reserva == null ? "" : reserva.getText().toString().trim();
            Entrenamiento.Serie corregida;
            try {
                corregida = existente ? original.corregir(valores.peso, valores.reps, valores.rir)
                        : new Entrenamiento.Serie(valores);
            } catch (IllegalArgumentException error) {
                Toast.makeText(this, porTiempo ? "Indica los segundos realizados" :
                        "Revisa los valores de la serie", Toast.LENGTH_SHORT).show();
                return;
            }
            if (aplicarFila(ejercicio, posicion, corregida, marcar)) dialogo.dismiss();
        });
    }

    private String pesoSinFormato(double valor) {
        return java.math.BigDecimal.valueOf(valor).stripTrailingZeros().toPlainString();
    }

    private boolean aplicarFila(Entrenamiento.Ejercicio ejercicio, int posicion,
                                Entrenamiento.Serie nueva, boolean marcar) {
        if (!sesion.seleccionEditable() || !puedeMarcar(ejercicio, nueva, marcar)) return false;
        Entrenamiento.Serie anterior = ejercicio.fila(posicion);
        nueva.desmarcada = !marcar && (anterior == null || anterior.desmarcada);
        int tamanoAnterior = ejercicio.series.size();
        Entrenamiento.Descanso descansoAnterior = sesion.descanso;
        ejercicio.escribirFila(posicion, nueva);
        if (marcar) iniciarDescanso(ejercicio);
        if (!persistir()) {
            while (ejercicio.series.size() > tamanoAnterior) ejercicio.series.remove(ejercicio.series.size() - 1);
            if (anterior != null) ejercicio.series.set(posicion, anterior);
            sesion.descanso = descansoAnterior;
            return false;
        }
        mostrarEjercicio();
        if (marcar) actualizarReloj();
        return true;
    }


    private EditText campoEdicion(LinearLayout campos, String etiqueta, String valor, boolean decimal) {
        EditText campo = new EditText(this);
        campo.setId(View.generateViewId());
        campo.setInputType(InputType.TYPE_CLASS_NUMBER | (decimal ? InputType.TYPE_NUMBER_FLAG_DECIMAL : 0));
        campo.setFilters(new InputFilter[]{new InputFilter.LengthFilter(Math.max(valor.length(), decimal ? 9 : 5))});
        campo.setText(valor);
        TextView titulo = new TextView(this);
        titulo.setText(etiqueta);
        titulo.setLabelFor(campo.getId());
        campos.addView(titulo);
        campos.addView(campo);
        return campo;
    }

    private boolean persistir() {
        if (peso == null || registro.terminado) return false;
        guardarBorrador();
        if (registro.persistir()) return true;
        Toast.makeText(this, R.string.error_borrador_entreno, Toast.LENGTH_LONG).show();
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
        if (!registro.guardarEnBorrador()) {
            Toast.makeText(this, R.string.error_borrador_entreno, Toast.LENGTH_LONG).show();
            return;
        }
        mostrarEjercicio();
        actualizarReloj();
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
        boolean visible = e.tipo == TipoSerie.TIEMPO && !e.completo() && sesion.seleccionEditable();
        boton.setVisibility(visible ? View.VISIBLE : View.GONE);
        if (!visible) return;
        long ms = e.restanteTrabajo(ahora());
        if (e.finTrabajo != 0 && ms == 0) {
            e.finTrabajo = 0;
            avisarFinSerie();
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
        if (descanso.activo() && descanso.restante(instante) > 0) {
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
        if (persistir()) AvisosDescanso.actualizar(this, sesion);
        if (sesion.fechaFin != 0) return;
        Entrenamiento.Descanso descanso = sesion.descanso;
        long restante = descanso.restante(ahora());
        boolean activo = descanso.activo() && restante > 0;
        int segundos = sesion.actual().segundos;
        TextView estado = findViewById(R.id.estadoDescanso);
        if (activo) {
            estado.setText(R.string.rest);
            pausa.setText(R.string.pausar);
        } else if (restante > 0) {
            estado.setText(R.string.descanso_pausa);
            pausa.setText(R.string.reanudar);
        } else if (descanso.activo()) {
            estado.setText(R.string.descanso_listo);
            pausa.setText(R.string.iniciar);
        } else {
            estado.setText(segundos == 0 ? getString(R.string.descanso_desactivado)
                    : getString(R.string.descanso_configurado, formatoTiempo(segundos)));
            pausa.setText(R.string.iniciar);
        }
        pausa.setEnabled(restante > 0 || segundos > 0);
        findViewById(R.id.btnSaltar).setEnabled(restante > 0);
        findViewById(R.id.btnMenosTiempo).setEnabled(restante > 0);
        findViewById(R.id.habilitarAvisosDescanso).setVisibility(
                AvisosDescanso.permitido(this) ? View.GONE : View.VISIBLE);
        pintarDescanso(restante);
        if (!activo || !visible) return;
        contador = new CountDownTimer(restante, 250) {
            @Override
            public void onTick(long ms) {
                pintarDescanso(descanso.restante(ahora()));
            }

            @Override
            public void onFinish() {
                actualizarReloj();
                Toast.makeText(EntrenamientoActivity.this, R.string.fin_descanso, Toast.LENGTH_LONG).show();
            }
        };
        contador.start();
    }

    private void pintarDescanso(long restante) {
        String tiempo = formatoTiempo((restante + 999) / 1000);
        reloj.setText(tiempo);
        Button acceso = findViewById(R.id.descansoDesdeLista);
        acceso.setText(getString(R.string.descanso_desde_lista, tiempo));
        acceso.setVisibility(restante > 0 && pantallas.getDisplayedChild() == DIRECTO ? View.VISIBLE : View.GONE);
    }

    private void avisarFinSerie() {
        AudioManager audio = getSystemService(AudioManager.class);
        if (audio == null || audio.getRingerMode() != AudioManager.RINGER_MODE_NORMAL) return;
        try {
            ToneGenerator tono = new ToneGenerator(AudioManager.STREAM_NOTIFICATION, 65);
            tono.startTone(ToneGenerator.TONE_PROP_BEEP, 220);
            new android.os.Handler(getMainLooper()).postDelayed(tono::release, 300);
        } catch (RuntimeException error) {
            android.util.Log.w("BeniMax", "No se pudo emitir el aviso de la serie", error);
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
            if (!s.desmarcada && !s.calentamiento && s.tipo==TipoSerie.CARGA && s.peso>0)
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
        long duracion = sesion.duracion(ahora());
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
            View guardarHistorial = findViewById(R.id.btnCerrarEntreno);
            guardarHistorial.setEnabled(!pendiente);
            guardarHistorial.setVisibility(sesion.registradas() > 0 ? View.VISIBLE : View.GONE);
            String aviso = sesion.registradas() == 0 ? getString(R.string.sesion_vacia) : "";
            texto(R.id.avisoResumen, pendiente ? getString(R.string.pendiente_salida) : aviso);
        }

        android.widget.LinearLayout filas = findViewById(R.id.resumenEjercicios);
        filas.removeAllViews();
        for (Entrenamiento.Ejercicio e : sesion.ejercicios) {
            java.util.LinkedHashSet<String> movimientos = new java.util.LinkedHashSet<>();
            for (Entrenamiento.Serie serie : e.series) {
                if (!serie.desmarcada) movimientos.add(serie.ejercicioReal == null ? e.nombre : serie.ejercicioReal);
            }
            if (movimientos.isEmpty()) movimientos.add(e.nombre);
            new TarjetaRutina(filas,TextUtils.join(" / ",movimientos),e.efectivas()+"/"+e.objetivo+" series efectivas",null);
        }
    }

    private void mostrarCierre(RegistroSeries.Cierre estado) {
        actualizarTiempoEntrenando();
        if (estado == RegistroSeries.Cierre.GUARDADA_LOCAL) {
            Toast.makeText(this, R.string.sesion_guardada_local, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        actualizarReloj();
        actualizarResumen();
        texto(R.id.avisoResumen, getString(R.string.sesion_error_local));
    }

    private void confirmarSalida() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.sesion_salir)
                .setMessage(sesion.registradas() == 0 && sesion.pendiente == null
                        ? R.string.sesion_confirmar_vacia : R.string.sesion_confirmar_salida)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.sesion_salir, (dialogo, boton) -> {
                    registro.retirar();
                    AvisosDescanso.cancelar(this, sesion.uid);
                    finish();
                }).show();
    }

    private void resumen() {
        guardarBorrador();
        InputMethodManager teclado = getSystemService(InputMethodManager.class);
        if (teclado != null) teclado.hideSoftInputFromWindow(peso.getWindowToken(), 0);
        actualizarResumen();
        mostrarPantalla(RESUMEN);
        findViewById(R.id.pantallaResumen).scrollTo(0, 0);
    }

    private void continuar() {
        guardarBorrador();
        mostrarLista();
        mostrarPantalla(DIRECTO);
        actualizarReloj();
    }

    private void mostrarPantalla(int pantalla) {
        pantallas.setDisplayedChild(pantalla);
        findViewById(R.id.volverListaEntreno).setVisibility(pantalla == OPCIONES ? View.VISIBLE : View.GONE);
        findViewById(R.id.finalizarDesdeLista).setVisibility(pantalla == DIRECTO ? View.VISIBLE : View.GONE);
        if (pantalla != DIRECTO) findViewById(R.id.descansoDesdeLista).setVisibility(View.GONE);
    }

    private void actualizarTiempoEntrenando() {
        long instante = ahora();
        tiempoEntrenando.setBase(instante - sesion.duracion(instante));
        if (sesion.fechaFin == 0) tiempoEntrenando.start();
        else tiempoEntrenando.stop();
    }

    @Override
    protected void onSaveInstanceState(Bundle estado) {
        if (peso != null) {
            persistir();
            estado.putString(ID_ESTADO, sesion.id);
            estado.putBoolean(EN_RESUMEN, pantallas.getDisplayedChild() == RESUMEN);
            estado.putBoolean(EN_OPCIONES, pantallas.getDisplayedChild() == OPCIONES);
        }
        super.onSaveInstanceState(estado);
    }

    @Override
    protected void onStart() {
        super.onStart();
        visible = true;
        if (sesion == null || isFinishing()) return;
        if (!sesion.uid.equals(FirebaseAuth.getInstance().getUid())) {
            cerrarPorSesion();
            return;
        }
        actualizarReloj();
        actualizarTiempoEntrenando();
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
        visible = false;
        if (reproductor != null) reproductor.cerrar();
        if (contador != null) contador.cancel();
        if (tiempoEntrenando != null) tiempoEntrenando.stop();
        if (peso != null) findViewById(R.id.relojSerie).removeCallbacks(tickSerie);
        super.onStop();
    }
}
