package com.abencar.benimax;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.gms.tasks.Task;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.FirebaseAuth;

import java.util.ArrayList;

public class CrearRutinaActivity extends AppCompatActivity {
    static final String EXTRA_EJERCICIO = "com.abencar.benimax.EJERCICIO";
    private Button btnAnadirEjercicio, guardar;
    private TextView estadoCatalogo;
    private LinearLayout contenedorEjercicios;
    private EditText etNombreRutina;
    private Rutina original, borrador;
    private RutinasUsuario datos;
    private Guardado guardado;

    // Si se gira la pantalla, esperamos la misma escritura en vez de enviar otra.
    public static class Guardado extends ViewModel {
        Task<Boolean> pendiente;
    }

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        String uid = FirebaseAuth.getInstance().getUid();
        original = (Rutina) getIntent().getSerializableExtra(Rutina.EXTRA);
        if (uid == null || (original != null && !uid.equals(original.uid))) {
            startActivity(new Intent(this, LoginActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            finish();
            return;
        }
        setContentView(R.layout.activity_crear_rutina);
        contenedorEjercicios = findViewById(R.id.contenedorEjercicios);
        etNombreRutina = findViewById(R.id.etNombreRutina);
        btnAnadirEjercicio = findViewById(R.id.btnAnadirEjercicio);
        estadoCatalogo = findViewById(R.id.estadoCatalogo);
        guardar = findViewById(R.id.btnGuardarRutina);
        datos = new RutinasUsuario(uid);
        guardado = new ViewModelProvider(this).get(Guardado.class);

        Rutina copia = original != null && original.id == null ? original : null;
        if (copia != null) {
            original = null;
            ((TextView) findViewById(R.id.tituloEditorRutina)).setText(R.string.duplicar);
        }
        if (original != null) {
            ((TextView) findViewById(R.id.tituloEditorRutina)).setText(R.string.rutina_editar);
            guardar.setText(R.string.rutina_guardar);
        }
        if (estado != null) {
            borrador = (Rutina) estado.getSerializable("borrador");
        } else {
            borrador = original == null ? new Rutina(uid, null, false) : original.borrador();
            if (copia != null) borrador = copia;
            // Al girar la pantalla se recupera el borrador completo, sin repetir el ejercicio.
            borrador.anadirEjercicio(getIntent().getStringExtra(EXTRA_EJERCICIO), descansoPredeterminado());
        }
        if (borrador == null || !uid.equals(borrador.uid) || borrador.archivada) {
            finish();
            return;
        }
        etNombreRutina.setText(borrador.nombre);
        mostrarEjercicios();
        guardar.setOnClickListener(v -> guardarRutina());
        cargarCatalogo();
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (guardado != null && guardado.pendiente != null) esperarConfirmacion();
    }

    private int descansoPredeterminado() {
        return Integer.parseInt(getSharedPreferences("perfil", MODE_PRIVATE)
                .getString(borrador.uid + "/descanso", "120"));
    }

    private void cargarCatalogo() {
        btnAnadirEjercicio.setEnabled(false);
        btnAnadirEjercicio.setText(R.string.add);
        estadoCatalogo.setText(R.string.catalogo_cargando);
        estadoCatalogo.setVisibility(View.VISIBLE);

        CatalogoEjercicios.cargarConPersonales((ejercicios, desdeCache, error) -> {
            if (isFinishing() || isDestroyed()) return;
            if (error != 0) {
                permitirReintento(error);
                return;
            }
            ArrayList<String> nombres = new ArrayList<>();
            for (EjercicioCatalogo ejercicio : ejercicios) nombres.add(ejercicio.nombre);
            estadoCatalogo.setText(R.string.catalogo_cache);
            estadoCatalogo.setVisibility(desdeCache ? View.VISIBLE : View.GONE);
            btnAnadirEjercicio.setOnClickListener(v -> mostrarDialogoEjercicios(nombres));
            btnAnadirEjercicio.setEnabled(guardado.pendiente == null);
        });
    }

    private void permitirReintento(int mensaje) {
        estadoCatalogo.setText(mensaje);
        btnAnadirEjercicio.setText(R.string.catalogo_reintentar);
        btnAnadirEjercicio.setOnClickListener(v -> cargarCatalogo());
        btnAnadirEjercicio.setEnabled(guardado.pendiente == null);
    }

    private void mostrarDialogoEjercicios(ArrayList<String> nombres) {
        ArrayAdapter<String> adaptador = new ArrayAdapter<>(this,
                R.layout.item_ejercicio, R.id.nombreEjercicio, nombres);
        new MaterialAlertDialogBuilder(this, R.style.DialogoRutina)
                .setTitle(R.string.catalogo_seleccionar)
                .setAdapter(adaptador, (dialog, posicion) -> {
                    borrador.anadirEjercicio(nombres.get(posicion), descansoPredeterminado());
                    mostrarEjercicios();
                }).show();
    }

    private void mostrarEjercicios() {
        contenedorEjercicios.removeAllViews();
        for (int i = 0; i < borrador.pasos.size(); i++) {
            int posicion = i;
            Rutina.Paso paso = borrador.pasos.get(i);
            String titulo = getString(R.string.rutina_numero, i + 1, paso.nombre);
            TarjetaRutina fila = new TarjetaRutina(contenedorEjercicios, titulo,
                    TarjetaRutina.objetivo(getResources(), paso), () -> configurar(posicion));
            if (guardado.pendiente != null) continue;
            fila.opcion(R.string.rutina_objetivos, () -> configurar(posicion));
            if (i > 0) fila.opcion(R.string.rutina_subir, () -> mover(posicion, -1));
            if (i + 1 < borrador.pasos.size()) fila.opcion(R.string.rutina_bajar, () -> mover(posicion, 1));
            fila.opcion(R.string.rutina_quitar, () -> {
                borrador.pasos.remove(posicion);
                mostrarEjercicios();
            });
        }
    }

    private void mover(int posicion, int paso) {
        borrador.mover(posicion, paso);
        mostrarEjercicios();
    }

    private void configurar(int posicion) {
        if (guardado.pendiente != null) return;
        Rutina.Paso paso = borrador.pasos.get(posicion);
        // Reutilizar el diálogo del directo. La carga se decide durante el entrenamiento.
        View vista = getLayoutInflater().inflate(R.layout.dialogo_objetivos, null);
        vista.findViewById(R.id.etiquetaCarga).setVisibility(View.GONE);
        vista.findViewById(R.id.carga).setVisibility(View.GONE);
        EditText descanso = vista.findViewById(R.id.segundos);
        descanso.setText(String.valueOf(paso.descanso));
        EditText cantidad = vista.findViewById(R.id.cantidad);
        EditText reps = vista.findViewById(R.id.previstas);
        cantidad.setText(String.valueOf(paso.series));
        reps.setText(paso.repeticiones);
        Button tipo = vista.findViewById(R.id.tipoSerie);
        tipo.setVisibility(View.VISIBLE);
        android.widget.TextView etiqueta = vista.findViewById(R.id.etiquetaPrevistas);
        int[] elegido = {paso.tipo};
        Runnable mostrarTipo = () -> {
            tipo.setText(TipoSerie.NOMBRES[elegido[0]] + " ▾");
            etiqueta.setText(elegido[0] == TipoSerie.TIEMPO ? "Segundos previstos" : "Repeticiones previstas");
        };
        mostrarTipo.run();
        tipo.setOnClickListener(v -> new MaterialAlertDialogBuilder(this).setTitle("Registro de la serie")
                .setItems(TipoSerie.NOMBRES, (d, i) -> {
                    if ((elegido[0] == TipoSerie.TIEMPO) != (i == TipoSerie.TIEMPO)) reps.setText("");
                    elegido[0] = i;
                    mostrarTipo.run();
                }).show());
        AlertDialog dialogo = new MaterialAlertDialogBuilder(this, R.style.DialogoRutina)
                .setTitle(paso.nombre).setView(vista)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.aplicar, null).show();
        dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            try {
                int series = Integer.parseInt(cantidad.getText().toString());
                borrador.pasos.set(posicion, new Rutina.Paso(paso.nombre, series, reps.getText().toString(),
                        Integer.parseInt(descanso.getText().toString()), elegido[0]));
                mostrarEjercicios();
                dialogo.dismiss();
            } catch (IllegalArgumentException error) {
                Toast.makeText(this, R.string.rutina_objetivo_error, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void guardarRutina() {
        if (guardado.pendiente != null) return;
        borrador.nombre = etNombreRutina.getText().toString().trim();
        if (borrador.nombre.isEmpty() || borrador.pasos.isEmpty()) {
            Toast.makeText(this, R.string.rutina_incompleta, Toast.LENGTH_SHORT).show();
            return;
        }
        if (!borrador.uid.equals(FirebaseAuth.getInstance().getUid())) {
            finish();
            return;
        }
        guardado.pendiente = datos.guardar(original, borrador);
        esperarConfirmacion();
    }

    private void esperarConfirmacion() {
        bloquearEditor(true);
        guardado.pendiente.addOnCompleteListener(this, tarea -> {
            guardado.pendiente = null;
            int error = RutinasUsuario.errorGuardado(tarea);
            if (error != 0) {
                Toast.makeText(this, error, Toast.LENGTH_LONG).show();
            } else if (original != null) {
                Toast.makeText(this, R.string.rutina_actualizada, Toast.LENGTH_SHORT).show();
                finish();
                return;
            } else {
                Snackbar.make(contenedorEjercicios, R.string.routine_saved, Snackbar.LENGTH_SHORT)
                        .setBackgroundTint(getColor(R.color.lima)).setTextColor(getColor(R.color.canvas)).show();
                borrador = new Rutina(borrador.uid, null, false);
                etNombreRutina.setText("");
            }
            bloquearEditor(false);
        });
    }

    private void bloquearEditor(boolean ocupado) {
        guardar.setEnabled(!ocupado);
        guardar.setText(ocupado ? R.string.guardando : original == null ? R.string.save : R.string.rutina_guardar);
        etNombreRutina.setEnabled(!ocupado);
        btnAnadirEjercicio.setEnabled(!ocupado && btnAnadirEjercicio.hasOnClickListeners());
        mostrarEjercicios();
    }

    @Override
    protected void onSaveInstanceState(Bundle estado) {
        super.onSaveInstanceState(estado);
        if (borrador != null) {
            borrador.nombre = etNombreRutina.getText().toString();
            estado.putSerializable("borrador", borrador);
        }
    }
}
