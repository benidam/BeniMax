package com.abencar.benimax;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ListView;
import android.text.SpannableString;
import android.text.style.StyleSpan;
import android.graphics.Typeface;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.ViewFlipper;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseAuth;

import com.google.firebase.firestore.ListenerRegistration;

import java.text.Collator;
import java.util.Collections;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

public class BibliotecaActivity extends AppCompatActivity {
    private final ImagenesEjercicio imagenes = new ImagenesEjercicio();
    private final List<EjercicioCatalogo> catalogo = new ArrayList<>();
    private final List<EjercicioCatalogo> visibles = new ArrayList<>();
    private final Set<String> grupos = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
    private final Set<String> equipos = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
    private String grupo = "", equipo = "", idFicha = "";
    private String idDesplegado = "";
    private String uid;
    private FavoritosEjercicios favoritos;
    private Set<String> marcas = Collections.emptySet();
    private ListenerRegistration escucha;
    private int estadoFavoritos = R.string.favoritos_espera;
    private boolean soloFavoritos;
    private Button verFavoritos;
    private VideoEjercicio reproductor;
    private ViewFlipper pantallas;
    private EditText buscar;
    private Button filtroGrupo, filtroEquipo, accion;
    private TextView aviso, total;
    private ListView lista;
    private ArrayAdapter<EjercicioCatalogo> adaptador;

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) {
            Toast.makeText(this, R.string.catalogo_sesion, Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        Navegacion.mostrar(this, R.layout.activity_biblioteca, 2);
        favoritos = new FavoritosEjercicios(uid);
        verFavoritos = findViewById(R.id.verFavoritos);
        pantallas = findViewById(R.id.pantallasBiblioteca);
        buscar = findViewById(R.id.buscarEjercicio);
        filtroGrupo = findViewById(R.id.filtrarGrupo);
        filtroEquipo = findViewById(R.id.filtrarEquipo);
        accion = findViewById(R.id.accionBiblioteca);
        aviso = findViewById(R.id.avisoBiblioteca);
        total = findViewById(R.id.totalBiblioteca);
        lista = findViewById(R.id.listaBiblioteca);
        if (estado != null) {
            soloFavoritos = estado.getBoolean("favoritos");
            grupo = estado.getString("grupo", "");
            equipo = estado.getString("equipo", "");
            idFicha = estado.getString("ficha", "");
            idDesplegado = estado.getString("desplegado", "");
        }
        configurarLista();
        configurarBotones();
        cargar();
    }

    private void configurarLista() {
        adaptador = new ArrayAdapter<EjercicioCatalogo>(this, R.layout.item_biblioteca, visibles) {
            @Override
            public View getView(int posicion, View fila, ViewGroup padre) {
                if (fila == null) fila = getLayoutInflater().inflate(R.layout.item_biblioteca, padre, false);
                EjercicioCatalogo e = getItem(posicion);
                TextView titulo = fila.findViewById(R.id.tituloLista);
                titulo.setText(e.nombre);
                String detalle = e.grupo;
                if (!e.equipo.isEmpty()) detalle += detalle.isEmpty() ? e.equipo : " · " + e.equipo;
                if (e.id.startsWith("per_")) detalle += detalle.isEmpty() ? "Personal" : " · Personal";
                mostrarTexto(fila.findViewById(R.id.detalleLista), detalle);
                boolean desplegado = e.id.equals(idDesplegado);
                View cabecera = fila.findViewById(R.id.cabeceraEjercicioBiblioteca);
                cabecera.setContentDescription((desplegado ? "Contraer " : "Desplegar ") + e.nombre);
                cabecera.setOnClickListener(v -> alternarEjercicio(e));
                cabecera.setFocusable(false);
                fila.findViewById(R.id.flechaEjercicioBiblioteca).setRotation(desplegado ? -90 : 90);
                fila.findViewById(R.id.desplegableEjercicioBiblioteca).setVisibility(desplegado ? View.VISIBLE : View.GONE);
                String guia = e.ejecucion.isEmpty() ? e.descripcion : e.ejecucion;
                mostrarTexto(fila.findViewById(R.id.guiaEjercicioBiblioteca), guia);
                Button demo = fila.findViewById(R.id.videoDesdeBiblioteca);
                demo.setVisibility(e.tieneVideo() ? View.VISIBLE : View.GONE);
                demo.setOnClickListener(v -> reproductor = new VideoEjercicio(BibliotecaActivity.this, e));
                View ficha = fila.findViewById(R.id.abrirFichaLista);
                ficha.setContentDescription(getString(R.string.abrir_ficha_nombre, e.nombre));
                ficha.setOnClickListener(v -> abrirFicha(e));
                ficha.setFocusable(false);
                configurarCorazon(fila.findViewById(R.id.favoritoLista), e);
                imagenes.mostrar(fila.findViewById(R.id.imagenLista), e);
                fila.findViewById(R.id.playLista).setVisibility(e.tieneVideo() ? View.VISIBLE : View.GONE);
                return fila;
            }
        };
        lista.setAdapter(adaptador);
        lista.setOnItemClickListener((padre, vista, posicion, id) -> alternarEjercicio(visibles.get(posicion)));
        buscar.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) { filtrar(); }
        });
        buscar.setOnEditorActionListener((vista, accion, evento) -> {
            ocultarTeclado();
            return true;
        });
    }

    private void alternarEjercicio(EjercicioCatalogo ejercicio) {
        ocultarTeclado();
        idDesplegado = ejercicio.id.equals(idDesplegado) ? "" : ejercicio.id;
        adaptador.notifyDataSetChanged();
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (uid == null || !uid.equals(FirebaseAuth.getInstance().getUid())) {
            finish();
            return;
        }
        escucha = favoritos.escuchar((ids, aviso) -> {
            marcas = ids;
            estadoFavoritos = aviso;
            if (soloFavoritos) filtrar();
            else adaptador.notifyDataSetChanged();
            for (EjercicioCatalogo e : catalogo) {
                if (e.id.equals(idFicha)) configurarCorazon(findViewById(R.id.favoritoFicha), e);
            }
        });
    }

    @Override
    protected void onStop() {
        if (escucha != null) escucha.remove();
        if (reproductor != null) reproductor.cerrar();
        super.onStop();
    }

    private void configurarCorazon(ImageButton boton, EjercicioCatalogo ejercicio) {
        boolean marcado = marcas.contains(ejercicio.id);
        boton.setImageResource(marcado ? R.drawable.ic_favorito : R.drawable.ic_favorito_vacio);
        boton.setContentDescription(getString(marcado ? R.string.quitar_favorito
                : R.string.guardar_favorito, ejercicio.nombre));
        boton.setOnClickListener(v -> {
            if (!uid.equals(FirebaseAuth.getInstance().getUid())) {
                finish();
                return;
            }
            if (estadoFavoritos != 0) {
                Toast.makeText(this, estadoFavoritos, Toast.LENGTH_LONG).show();
                return;
            }
            estadoFavoritos = R.string.favoritos_pendientes;
            favoritos.cambiar(ejercicio.id, marcado).addOnFailureListener(this, error -> {
                Toast.makeText(this, R.string.favoritos_fallo, Toast.LENGTH_LONG).show();
            });
        });
    }

    private void configurarBotones() {
        verFavoritos.setOnClickListener(v -> {
            soloFavoritos = !soloFavoritos;
            ocultarTeclado();
            filtrar();
        });
        findViewById(R.id.volverInicio).setOnClickListener(v -> finish());
        findViewById(R.id.volverBiblioteca).setOnClickListener(v -> volver());
        findViewById(R.id.crearEjercicioPersonal).setOnClickListener(v ->
                EjercicioPersonal.crear(this, uid, catalogo, nombre -> {
                    soloFavoritos = false;
                    grupo = equipo = "";
                    buscar.setText(nombre);
                    cargar();
                }));
        filtroGrupo.setOnClickListener(v -> elegirFiltro(true));
        filtroEquipo.setOnClickListener(v -> elegirFiltro(false));
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() { volver(); }
        });
    }

    private void volver() {
        if (pantallas.getDisplayedChild() == 0) {
            finish();
            return;
        }
        idFicha = "";
        pantallas.setDisplayedChild(0);
    }

    private void cargar() {
        aviso.setText(R.string.catalogo_cargando);
        accion.setVisibility(View.GONE);
        aviso.setVisibility(View.VISIBLE);
        CatalogoEjercicios.cargarConPersonales((ejercicios, cache, error) -> {
            if (isFinishing() || isDestroyed()) return;
            if (error != 0) {
                aviso.setText(error);
                accion.setText(R.string.catalogo_reintentar);
                accion.setOnClickListener(v -> cargar());
                accion.setVisibility(View.VISIBLE);
                return;
            }
            aviso.setText(R.string.catalogo_cache);
            aviso.setVisibility(cache ? View.VISIBLE : View.GONE);
            if (!cache) mostrarRecursos(ejercicios);
            mostrarCatalogo(ejercicios);
        });
    }

    private void mostrarCatalogo(List<EjercicioCatalogo> ejercicios) {
        catalogo.clear();
        grupos.clear();
        equipos.clear();
        catalogo.addAll(ejercicios);
        if (idFicha == null || idFicha.isEmpty()) idFicha = getIntent().getStringExtra("fichaPlantilla");
        Collator orden = Collator.getInstance(new Locale("es", "ES"));
        catalogo.sort((a, b) -> orden.compare(a.nombre, b.nombre));
        for (EjercicioCatalogo e : catalogo) {
            if (!e.grupo.isEmpty()) grupos.add(e.grupo);
            if (!e.equipo.isEmpty()) equipos.add(e.equipo);
            if (e.id.equals(idFicha)) abrirFicha(e);
        }
        if (!grupos.contains(grupo)) grupo = "";
        if (!equipos.contains(equipo)) equipo = "";
        filtroGrupo.setVisibility(grupos.isEmpty() ? View.GONE : View.VISIBLE);
        filtroEquipo.setVisibility(equipos.isEmpty() ? View.GONE : View.VISIBLE);
        findViewById(R.id.filtrosBiblioteca).setVisibility(
                grupos.isEmpty() && equipos.isEmpty() ? View.GONE : View.VISIBLE);
        filtrar();
    }

    // Cuenta las referencias válidas, sin descargar el contenido del catálogo entero.
    private void mostrarRecursos(List<EjercicioCatalogo> ejercicios) {
        int fotos = 0, videos = 0, ambos = 0;
        for (EjercicioCatalogo e : ejercicios) {
            if (!e.imagen.isEmpty() || !e.youtube.isEmpty()) fotos++;
            if (e.tieneVideo()) videos++;
            if ((!e.imagen.isEmpty() || !e.youtube.isEmpty()) && e.tieneVideo()) ambos++;
        }
        if (fotos + videos > 0) {
            mostrarTexto(findViewById(R.id.recursosBiblioteca),
                    getString(R.string.recursos_biblioteca, fotos, videos, ambos));
        }
    }

    private void elegirFiltro(boolean porGrupo) {
        ocultarTeclado();
        List<String> opciones = new ArrayList<>();
        opciones.add(getString(R.string.sin_filtro));
        opciones.addAll(porGrupo ? grupos : equipos);
        String actual = porGrupo ? grupo : equipo;
        new MaterialAlertDialogBuilder(this)
                .setTitle(porGrupo ? R.string.filtro_grupo : R.string.filtro_equipo)
                .setSingleChoiceItems(opciones.toArray(new String[0]),
                        actual.isEmpty() ? 0 : opciones.indexOf(actual), (dialogo, posicion) -> {
                            String valor = posicion == 0 ? "" : opciones.get(posicion);
                            if (porGrupo) grupo = valor;
                            else equipo = valor;
                            dialogo.dismiss();
                            filtrar();
                        })
                .show();
    }

    // Filtrar en memoria evita nuevas lecturas de Firestore al escribir.
    private void filtrar() {
        if (catalogo.isEmpty()) return;
        filtroGrupo.setText(grupo.isEmpty() ? getString(R.string.filtro_grupo) : grupo);
        filtroEquipo.setText(equipo.isEmpty() ? getString(R.string.filtro_equipo) : equipo);
        String consulta = EjercicioCatalogo.normalizar(buscar.getText().toString());
        visibles.clear();
        for (EjercicioCatalogo e : catalogo) {
            if (soloFavoritos && !marcas.contains(e.id)) continue;
            if (e.coincide(consulta, grupo, equipo)) visibles.add(e);
        }
        adaptador.notifyDataSetChanged();
        lista.setSelection(0);
        int n = visibles.size();
        total.setVisibility(View.VISIBLE);
        verFavoritos.setText(soloFavoritos ? R.string.biblioteca_todos : R.string.biblioteca_favoritos);
        boolean hayFiltros = !consulta.isEmpty() || !grupo.isEmpty() || !equipo.isEmpty();
        TextView recursos = findViewById(R.id.recursosBiblioteca);
        recursos.setVisibility(!soloFavoritos && !hayFiltros && recursos.length() > 0
                ? View.VISIBLE : View.GONE);
        if (soloFavoritos && estadoFavoritos != 0) total.setText(estadoFavoritos);
        else if (soloFavoritos && !hayFiltros && n == 0) total.setText(R.string.favoritos_vacios);
        else if (n == 0) total.setText(R.string.sin_resultados);
        else total.setText(getResources().getQuantityString(R.plurals.numero_ejercicios, n, n));
        accion.setVisibility(n == 0 && hayFiltros ? View.VISIBLE : View.GONE);
        accion.setText(R.string.limpiar_filtros);
        accion.setOnClickListener(v -> {
            grupo = equipo = "";
            buscar.setText("");
            ocultarTeclado();
        });
    }

    private void ocultarTeclado() {
        InputMethodManager teclado = getSystemService(InputMethodManager.class);
        if (teclado != null) teclado.hideSoftInputFromWindow(buscar.getWindowToken(), 0);
        buscar.clearFocus();
    }

    private void abrirFicha(EjercicioCatalogo e) {
        ocultarTeclado();
        idFicha = e.id;
        imagenes.mostrar(findViewById(R.id.imagenFicha), e);
        mostrarTexto(findViewById(R.id.nombreFicha), e.nombre);
        mostrarTexto(findViewById(R.id.grupoFicha), e.grupo);
        configurarCorazon(findViewById(R.id.favoritoFicha), e);
        mostrarTexto(findViewById(R.id.descripcionFicha), e.descripcion);
        mostrarDato(R.id.secundariosFicha, R.string.ficha_secundarios, e.secundarios);
        mostrarDato(R.id.musculosFicha, R.string.musculos_ficha, e.musculos);
        mostrarDato(R.id.equipoFicha, R.string.filtro_equipo, e.equipo);
        mostrarDato(R.id.ejecucionFicha, R.string.ejecucion_ficha, e.ejecucion);
        mostrarDato(R.id.consejosFicha, R.string.ficha_consejos, e.consejos);
        mostrarDato(R.id.erroresFicha, R.string.ficha_errores, e.errores);
        boolean sinDatos = e.descripcion.isEmpty() && e.ejecucion.isEmpty()
                && e.consejos.isEmpty() && e.errores.isEmpty();
        findViewById(R.id.sinDescripcion).setVisibility(sinDatos ? View.VISIBLE : View.GONE);
        configurarVideos(e);
        findViewById(R.id.crearConEjercicio).setOnClickListener(v ->
                startActivity(new Intent(this, MisRutinasActivity.class)
                        .putExtra(CrearRutinaActivity.EXTRA_EJERCICIO, e.nombre)));
        pantallas.setDisplayedChild(1);
        findViewById(R.id.fichaEjercicio).scrollTo(0, 0);
    }

    private void mostrarDato(int vista, int titulo, String contenido) {
        TextView campo = findViewById(vista);
        campo.setVisibility(contenido.isEmpty() ? View.GONE : View.VISIBLE);
        if (contenido.isEmpty()) return;
        String etiqueta = getString(titulo);
        SpannableString texto = new SpannableString(etiqueta + "\n" + contenido);
        texto.setSpan(new StyleSpan(Typeface.BOLD), 0, etiqueta.length(), 0);
        campo.setText(texto);
    }

    private void mostrarTexto(TextView vista, String texto) {
        vista.setText(texto);
        vista.setVisibility(texto.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void configurarVideos(EjercicioCatalogo e) {
        findViewById(R.id.sinVideo).setVisibility(e.tieneVideo() ? View.GONE : View.VISIBLE);
        Button propio = findViewById(R.id.videoPropio);
        propio.setVisibility(e.video.isEmpty() ? View.GONE : View.VISIBLE);
        propio.setOnClickListener(v -> reproductor = new VideoEjercicio(this, e));
        Button youtube = findViewById(R.id.videoYoutube);
        youtube.setText(e.video.isEmpty() ? R.string.ver_youtube : R.string.ficha_alternativa);
        youtube.setVisibility(e.youtube.isEmpty() ? View.GONE : View.VISIBLE);
        youtube.setOnClickListener(v -> reproductor = new VideoEjercicio(this, e, true));
        View portada = findViewById(R.id.imagenFicha);
        portada.setOnClickListener(e.tieneVideo() ? v -> {
            if (e.video.isEmpty()) youtube.performClick();
            else propio.performClick();
        } : null);
        portada.setClickable(e.tieneVideo());
    }

    @Override
    protected void onSaveInstanceState(Bundle estado) {
        super.onSaveInstanceState(estado);
        estado.putBoolean("favoritos", soloFavoritos);
        estado.putString("grupo", grupo);
        estado.putString("equipo", equipo);
        estado.putString("ficha", idFicha);
        estado.putString("desplegado", idDesplegado);
    }

    @Override
    protected void onDestroy() {
        imagenes.cerrar();
        super.onDestroy();
    }
}
