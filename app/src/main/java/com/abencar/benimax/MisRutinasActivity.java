package com.abencar.benimax;

import android.content.Intent;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.List;

public class MisRutinasActivity extends AppCompatActivity {
    static final String EXTRA_ENTRENAR = "seleccionarParaEntrenar";
    private boolean entrenar, archivadas, comprobando;
    private LinearLayout contenedor;
    private TextView estado;
    private Button archivo;
    private RutinasUsuario datos;
    private ListenerRegistration escucha;
    private List<Rutina> rutinas = new ArrayList<>();
    private int aviso;
    private String uid, ejercicio;

    @Override
    protected void onCreate(Bundle guardado) {
        super.onCreate(guardado);
        Navegacion.mostrar(this, R.layout.activity_mis_rutinas, getIntent().getBooleanExtra(EXTRA_ENTRENAR, false) ? 1 : -1);
        contenedor = findViewById(R.id.contenedorRutinas);
        estado = findViewById(R.id.estadoRutinas);
        archivo = findViewById(R.id.btnArchivo);
        entrenar = getIntent().getBooleanExtra(EXTRA_ENTRENAR, false);
        if (!entrenar) ejercicio = getIntent().getStringExtra(CrearRutinaActivity.EXTRA_EJERCICIO);
        archivadas = !entrenar && ejercicio == null && guardado != null && guardado.getBoolean("archivadas");
        if (ejercicio != null) {
            archivo.setVisibility(View.VISIBLE);
            archivo.setText(R.string.nueva_desde_biblioteca);
            archivo.setOnClickListener(v -> editar(null));
        } else if (!entrenar) {
            archivo.setVisibility(View.VISIBLE);
            archivo.setOnClickListener(v -> {
                archivadas = !archivadas;
                mostrarLista();
            });
        }
        findViewById(R.id.explorarRutinas).setVisibility(ejercicio == null ? View.VISIBLE : View.GONE);
        findViewById(R.id.explorarRutinas).setOnClickListener(v -> startActivity(new Intent(this, ExplorarRutinasActivity.class)));
        uid = FirebaseAuth.getInstance().getUid();
        aviso = R.string.rutinas_cargando;
        mostrarLista();
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (uid == null || !uid.equals(FirebaseAuth.getInstance().getUid())) {
            startActivity(new Intent(this, LoginActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            finish();
            return;
        }
        datos = new RutinasUsuario(uid);
        escucha = datos.escuchar((lista, mensaje) -> {
            rutinas = lista;
            aviso = mensaje;
            mostrarLista();
        });
    }

    @Override
    protected void onStop() {
        if (escucha != null) escucha.remove();
        comprobando = false;
        super.onStop();
    }

    @Override
    protected void onSaveInstanceState(Bundle estado) {
        super.onSaveInstanceState(estado);
        estado.putBoolean("archivadas", archivadas);
    }

    private void mostrarLista() {
        TextView titulo = findViewById(R.id.tituloRutinas);
        TextView descripcion = findViewById(R.id.descripcionRutinas);
        if (ejercicio != null) {
            titulo.setText(R.string.anadir_a_rutina);
            descripcion.setText(getString(R.string.elegir_rutina, ejercicio));
        } else if (entrenar) {
            titulo.setText(R.string.dashboard_entrenar);
            descripcion.setText(R.string.rutinas_entrenar_desc);
        } else {
            titulo.setText(archivadas ? R.string.rutinas_archivadas : R.string.routines);
            descripcion.setText(archivadas ? R.string.rutinas_archivo_desc : R.string.routines_desc);
            archivo.setText(archivadas ? R.string.rutinas_volver : R.string.rutinas_archivadas);
        }

        contenedor.removeAllViews();
        for (Rutina rutina : rutinas) {
            if (rutina.archivada == archivadas) mostrarTarjeta(rutina);
        }
        int mensaje = aviso;
        if (contenedor.getChildCount() == 0) {
            if (mensaje == R.string.rutinas_cache) mensaje = R.string.rutinas_sin_conexion;
            if (mensaje == 0) mensaje = archivadas ? R.string.rutinas_archivo_vacio : R.string.rutinas_vacio;
        }
        estado.setVisibility(mensaje == 0 ? View.GONE : View.VISIBLE);
        if (mensaje != 0) estado.setText(mensaje);
    }

    private String titulo(Rutina rutina) {
        return rutina.nombre.trim().isEmpty() ? getString(R.string.rutina_sin_nombre) : rutina.nombre;
    }

    private String cantidad(Rutina rutina) {
        int n = rutina.pasos.size();
        return getResources().getQuantityString(R.plurals.numero_ejercicios, n, n);
    }

    private void mostrarTarjeta(Rutina rutina) {
        String detalle = cantidad(rutina);
        if (rutina.fecha != null) {
            String dia = DateFormat.getDateFormat(this).format(rutina.fecha);
            detalle += " · " + getString(R.string.rutina_creada, dia);
        }
        TarjetaRutina tarjeta = new TarjetaRutina(contenedor, titulo(rutina), detalle, () -> consultar(rutina));
        if (entrenar || ejercicio != null) return;
        tarjeta.opcion(R.string.duplicar, () -> editar(rutina.duplicar()));
        if (rutina.archivada) {
            tarjeta.opcion(R.string.rutina_recuperar, () -> cambiarArchivo(rutina));
        } else {
            tarjeta.opcion(R.string.rutina_editar, () -> editar(rutina));
            tarjeta.opcion(R.string.rutina_archivar, () -> confirmarArchivo(rutina));
        }
    }

    private void consultar(Rutina rutina) {
        if (ejercicio != null) {
            editar(rutina);
            return;
        }
        int series = rutina.totalSeries();
        StringBuilder resumen = new StringBuilder(cantidad(rutina)).append(" · ")
                .append(getResources().getQuantityString(R.plurals.rutina_series, series, series));
        for (int i = 0; i < rutina.pasos.size(); i++) {
            Rutina.Paso paso = rutina.pasos.get(i);
            resumen.append("\n\n").append(getString(R.string.rutina_numero, i + 1, paso.nombre))
                    .append("\n").append(TarjetaRutina.objetivo(getResources(), paso));
        }
        MaterialAlertDialogBuilder dialogo = new MaterialAlertDialogBuilder(this, R.style.DialogoRutina)
                .setTitle(titulo(rutina))
                .setMessage(rutina.pasos.isEmpty() ? getString(R.string.rutina_vacia) : resumen.toString())
                .setNegativeButton(android.R.string.cancel, null);
        if (entrenar) {
            if (rutina.sePuedeEntrenar()) {
                dialogo.setPositiveButton(R.string.rutina_iniciar, (d, i) -> iniciar(rutina));
            }
        } else if (rutina.archivada) {
            dialogo.setPositiveButton(R.string.rutina_recuperar, (d, i) -> cambiarArchivo(rutina));
        } else {
            dialogo.setPositiveButton(R.string.rutina_editar, (d, i) -> editar(rutina));
        }
        dialogo.show();
    }

    private void iniciar(Rutina vista) {
        if (comprobando) return;
        comprobando = true;
        estado.setVisibility(View.VISIBLE);
        estado.setText(R.string.rutinas_cargando);
        datos.paraEntrenar(vista.id).addOnCompleteListener(this, tarea -> {
            comprobando = false;
            mostrarLista();
            if (!tarea.isSuccessful()) {
                Toast.makeText(this, R.string.rutina_comprobar_error, Toast.LENGTH_LONG).show();
                return;
            }
            Rutina actual = tarea.getResult();
            if (!vista.mismaVersion(actual) || !actual.sePuedeEntrenar()) {
                Toast.makeText(this, R.string.rutina_conflicto, Toast.LENGTH_LONG).show();
                return;
            }
            startActivity(new Intent(this, EntrenamientoActivity.class).putExtra(Rutina.EXTRA, actual));
        });
    }

    private void editar(Rutina rutina) {
        Intent editor = new Intent(this, CrearRutinaActivity.class);
        if (rutina != null) editor.putExtra(Rutina.EXTRA, rutina);
        if (ejercicio != null) editor.putExtra(CrearRutinaActivity.EXTRA_EJERCICIO, ejercicio);
        startActivity(editor);
        if (ejercicio != null) finish();
    }

    private void confirmarArchivo(Rutina rutina) {
        new MaterialAlertDialogBuilder(this, R.style.DialogoRutina)
                .setTitle(getString(R.string.rutina_archivar_titulo, titulo(rutina)))
                .setMessage(R.string.rutina_archivar_info)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.rutina_archivar, (d, i) -> cambiarArchivo(rutina))
                .show();
    }

    private void cambiarArchivo(Rutina rutina) {
        datos.cambiarArchivo(rutina).addOnCompleteListener(this, tarea -> {
            int mensaje = RutinasUsuario.errorGuardado(tarea);
            if (mensaje == 0) mensaje = rutina.archivada ? R.string.rutina_restaurada : R.string.rutina_archivada;
            Toast.makeText(this, mensaje, Toast.LENGTH_LONG).show();
        });
    }
}