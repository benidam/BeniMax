package com.abencar.benimax;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.ViewFlipper;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseAuth;

import java.text.Collator;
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
    private ViewFlipper pantallas;
    private EditText buscar;
    private Button filtroGrupo, filtroEquipo, accion;
    private TextView aviso, total;
    private ListView lista;
    private ArrayAdapter<EjercicioCatalogo> adaptador;

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            Toast.makeText(this, R.string.catalogo_sesion, Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        setContentView(R.layout.activity_biblioteca);
        pantallas = findViewById(R.id.pantallasBiblioteca);
        buscar = findViewById(R.id.buscarEjercicio);
        filtroGrupo = findViewById(R.id.filtrarGrupo);
        filtroEquipo = findViewById(R.id.filtrarEquipo);
        accion = findViewById(R.id.accionBiblioteca);
        aviso = findViewById(R.id.avisoBiblioteca);
        total = findViewById(R.id.totalBiblioteca);
        lista = findViewById(R.id.listaBiblioteca);
        if (estado != null) {
            grupo = estado.getString("grupo", "");
            equipo = estado.getString("equipo", "");
            idFicha = estado.getString("ficha", "");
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
                mostrarTexto(fila.findViewById(R.id.detalleLista), detalle);
                imagenes.mostrar(fila.findViewById(R.id.imagenLista), e.imagen);
                return fila;
            }
        };
        lista.setAdapter(adaptador);
        lista.setOnItemClickListener((padre, vista, posicion, id) -> abrirFicha(visibles.get(posicion)));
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

    private void configurarBotones() {
        findViewById(R.id.volverInicio).setOnClickListener(v -> finish());
        findViewById(R.id.volverBiblioteca).setOnClickListener(v -> volver());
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
        CatalogoEjercicios.cargar((ejercicios, cache, error) -> {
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
            mostrarCatalogo(ejercicios);
        });
    }

    private void mostrarCatalogo(List<EjercicioCatalogo> ejercicios) {
        catalogo.addAll(ejercicios);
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
            if (e.coincide(consulta, grupo, equipo)) visibles.add(e);
        }
        adaptador.notifyDataSetChanged();
        lista.setSelection(0);
        int n = visibles.size();
        total.setVisibility(View.VISIBLE);
        total.setText(n == 0 ? getString(R.string.sin_resultados)
                : getResources().getQuantityString(R.plurals.numero_ejercicios, n, n));
        accion.setVisibility(n == 0 ? View.VISIBLE : View.GONE);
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
        imagenes.mostrar(findViewById(R.id.imagenFicha), e.imagen);
        mostrarTexto(findViewById(R.id.nombreFicha), e.nombre);
        mostrarTexto(findViewById(R.id.grupoFicha), e.grupo);
        mostrarDato(R.id.musculosFicha, R.string.musculos_ficha, e.musculos);
        mostrarDato(R.id.equipoFicha, R.string.filtro_equipo, e.equipo);
        mostrarDato(R.id.ejecucionFicha, R.string.ejecucion_ficha, e.ejecucion);
        findViewById(R.id.sinDescripcion).setVisibility(e.ejecucion.isEmpty() ? View.VISIBLE : View.GONE);
        configurarVideo(R.id.videoPropio, e.video);
        configurarVideo(R.id.videoYoutube, e.youtube);
        findViewById(R.id.crearConEjercicio).setOnClickListener(v ->
                startActivity(new Intent(this, CrearRutinaActivity.class)
                        .putExtra(CrearRutinaActivity.EXTRA_EJERCICIO, e.nombre)));
        pantallas.setDisplayedChild(1);
        findViewById(R.id.fichaEjercicio).scrollTo(0, 0);
    }

    private void mostrarDato(int vista, int titulo, String contenido) {
        mostrarTexto(findViewById(vista), contenido.isEmpty() ? "" : getString(titulo) + "\n" + contenido);
    }

    private void mostrarTexto(TextView vista, String texto) {
        vista.setText(texto);
        vista.setVisibility(texto.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void configurarVideo(int id, String enlace) {
        View boton = findViewById(id);
        boton.setVisibility(enlace.isEmpty() ? View.GONE : View.VISIBLE);
        boton.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(enlace)));
            } catch (ActivityNotFoundException | SecurityException error) {
                Toast.makeText(this, R.string.video_error, Toast.LENGTH_LONG).show();
            }
        });
    }

    @Override
    protected void onSaveInstanceState(Bundle estado) {
        super.onSaveInstanceState(estado);
        estado.putString("grupo", grupo);
        estado.putString("equipo", equipo);
        estado.putString("ficha", idFicha);
    }

    @Override
    protected void onDestroy() {
        imagenes.cerrar();
        super.onDestroy();
    }
}
