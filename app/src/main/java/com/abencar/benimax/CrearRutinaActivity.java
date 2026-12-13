package com.abencar.benimax;

import android.content.Intent;
import android.util.Log;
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

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

public class CrearRutinaActivity extends AppCompatActivity {

    static final String EXTRA_ABRIR_CATALOGO = "com.abencar.benimax.ABRIR_CATALOGO";
    private static final String ESTADO_EJERCICIOS = "ejerciciosSeleccionados";
    private static final String TAG = "CatalogoEjercicios";
    private Button btnAnadirEjercicio;
    private TextView estadoCatalogo;
    private boolean abrirCatalogoAlCargar;

    ArrayList<String> listaEjSeleccionados = new ArrayList<>();

    // Declaramos el cajón vacío a nivel de clase para poder usarlo en cualquier parte
    LinearLayout contenedorEjercicios;
    private EditText etNombreRutina;

    private FirebaseFirestore db;

    private FirebaseAuth mAuth;
    private String userID;
    private String nombreRecogido;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_crear_rutina);
        contenedorEjercicios = findViewById(R.id.contenedorEjercicios);
        db =  FirebaseFirestore.getInstance();
        mAuth = FirebaseAuth.getInstance();
        if (mAuth.getCurrentUser() == null) {
            Toast.makeText(this, R.string.catalogo_sesion, Toast.LENGTH_LONG).show();
            startActivity(new Intent(this, LoginActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            finish();
            return;
        }
        userID = mAuth.getCurrentUser().getUid();

        etNombreRutina = findViewById(R.id.etNombreRutina);

        btnAnadirEjercicio = findViewById(R.id.btnAnadirEjercicio);
        estadoCatalogo = findViewById(R.id.estadoCatalogo);
        // El acceso Biblioteca espera a que la consulta habitual haya entregado los nombres.
        if (savedInstanceState == null) {
            abrirCatalogoAlCargar = getIntent().getBooleanExtra(EXTRA_ABRIR_CATALOGO, false);
        } else {
            abrirCatalogoAlCargar = savedInstanceState.getBoolean(EXTRA_ABRIR_CATALOGO);
            ArrayList<String> seleccion = savedInstanceState.getStringArrayList(ESTADO_EJERCICIOS);
            if (seleccion != null) {
                for (String nombre : seleccion) anadirEjercicio(nombre);
            }
        }
        configurarBotonGuardar();
        cargarCatalogo();
    }

    private void cargarCatalogo() {
        btnAnadirEjercicio.setEnabled(false);
        btnAnadirEjercicio.setText(R.string.add);
        estadoCatalogo.setText(R.string.catalogo_cargando);
        estadoCatalogo.setVisibility(View.VISIBLE);

        db.collection("catalogo_ejercicios").get().addOnCompleteListener(task -> {
            if (isFinishing() || isDestroyed()) return;

            if (!task.isSuccessful()) {
                Exception error = task.getException();
                int mensaje = R.string.catalogo_error;
                if (error instanceof FirebaseFirestoreException) {
                    FirebaseFirestoreException.Code codigo = ((FirebaseFirestoreException) error).getCode();
                    Log.w(TAG, "Lectura de catalogo_ejercicios: " + codigo, error);
                    switch (codigo) {
                        case PERMISSION_DENIED:
                            mensaje = R.string.catalogo_permiso;
                            break;
                        case UNAUTHENTICATED:
                            mensaje = R.string.catalogo_sesion;
                            break;
                        case UNAVAILABLE:
                        case DEADLINE_EXCEEDED:
                            mensaje = R.string.catalogo_sin_conexion;
                            break;
                        default:
                            break;
                    }
                } else {
                    Log.w(TAG, "Error al leer catalogo_ejercicios", error);
                }
                permitirReintento(mensaje);
                return;
            }

            QuerySnapshot resultado = task.getResult();
            String[] nombres = leerNombres(resultado);
            boolean desdeCache = resultado.getMetadata().isFromCache();
            if (nombres.length == 0) {
                int mensaje = R.string.catalogo_formato;
                if (resultado.isEmpty()) {
                    mensaje = desdeCache ? R.string.catalogo_sin_conexion : R.string.catalogo_vacio;
                }
                permitirReintento(mensaje);
                return;
            }

            if (desdeCache) {
                estadoCatalogo.setText(R.string.catalogo_cache);
            } else {
                estadoCatalogo.setVisibility(View.GONE);
            }
            btnAnadirEjercicio.setOnClickListener(v -> mostrarDialogoEjercicios(nombres));
            btnAnadirEjercicio.setEnabled(true);
            if (abrirCatalogoAlCargar) {
                mostrarDialogoEjercicios(nombres);
            }
        });
    }

    private String[] leerNombres(QuerySnapshot resultado) {
        ArrayList<String> nombres = new ArrayList<>();
        for (QueryDocumentSnapshot documento : resultado) {
            Object nombre = documento.get("nombre");
            if (nombre instanceof String && !((String) nombre).trim().isEmpty()) {
                nombres.add((String) nombre);
            }
        }
        if (nombres.size() != resultado.size()) {
            Log.w(TAG, "Documentos sin nombre de ejercicio válido: " + (resultado.size() - nombres.size()));
        }
        return nombres.toArray(new String[0]);
    }

    private void permitirReintento(int mensaje) {
        estadoCatalogo.setText(mensaje);
        btnAnadirEjercicio.setText(R.string.catalogo_reintentar);
        btnAnadirEjercicio.setOnClickListener(v -> cargarCatalogo());
        btnAnadirEjercicio.setEnabled(true);
    }

    private void configurarBotonGuardar() {
        Button btnGuardarEjercicio = findViewById(R.id.btnGuardarRutina);
        btnGuardarEjercicio.setOnClickListener(new View.OnClickListener(){
            @Override
            public void onClick(View v){

                nombreRecogido = etNombreRutina.getText().toString();
                //comprobamos si el nombre esta vacio o sai la lista tde ej seleccionados
                // esta vacio para y le pedimos al usuario que porfavor rellene todos los campos antes de continuar

                if (nombreRecogido.isEmpty() || listaEjSeleccionados.isEmpty()) {
                    Toast.makeText(CrearRutinaActivity.this, "Tienes que rellenar todos los campos antes de continuar", Toast.LENGTH_SHORT).show();
                    return;
                }
                Map<String,Object> rutina = new HashMap<>(); // contenedor para luego subirla a firebase
                //guardamos el nombre de la rutina
                rutina.put("nombre",nombreRecogido);
                //añado la lista de ej seleccionados por el usuario
                rutina.put("ejercicios",listaEjSeleccionados);
                //guardamos la fecha exacta del servidor
                rutina.put("fecha",com.google.firebase.firestore.FieldValue.serverTimestamp());


                //la ruta exacta donde se va almacenar la rutina que seria ( usuarios->UID->rutinas->rutina , esta última dejamos que firebase le genere un id aleatorio a cada rutina

                db.collection("usuarios").document(userID).collection("rutinas")
                                .add(rutina)
                                        .addOnSuccessListener(documentReference -> {
                                            //si sale bien avisamos y limpiamos la lista para poder añadir una nueva lista a posteriori
                                            Snackbar.make(contenedorEjercicios, R.string.routine_saved, Snackbar.LENGTH_SHORT)
                                                    .setBackgroundTint(getColor(R.color.emerald))
                                                    .setTextColor(getColor(R.color.canvas))
                                                    .show();

                                            listaEjSeleccionados.clear();
                                            contenedorEjercicios.removeAllViews();
                                            etNombreRutina.setText("");
                                        })
                                                .addOnFailureListener(e -> {
                                                    Toast.makeText(CrearRutinaActivity.this, " Error al guardar: " + e.getMessage(),Toast.LENGTH_SHORT).show();
                                                });

            }
        });
    }

    private void mostrarDialogoEjercicios(String[] nombres) {
        ArrayAdapter<String> adaptador = new ArrayAdapter<>(this,
                R.layout.item_ejercicio, R.id.nombreEjercicio, nombres);
        AlertDialog.Builder selector = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.catalogo_seleccionar)
                .setAdapter(adaptador, (dialog, posicion) -> {
                    abrirCatalogoAlCargar = false;
                    anadirEjercicio(nombres[posicion]);
                });
        if (abrirCatalogoAlCargar) {
            // Si solo venías a consultar la biblioteca, Atrás vuelve al Dashboard.
            selector.setOnCancelListener(dialog -> finish());
        }
        selector.show();
    }

    private void anadirEjercicio(String nombre) {
        listaEjSeleccionados.add(nombre);
        View fila = getLayoutInflater().inflate(R.layout.item_ejercicio, contenedorEjercicios, false);
        TextView titulo = fila.findViewById(R.id.nombreEjercicio);
        titulo.setText(nombre);
        contenedorEjercicios.addView(fila);
    }

    @Override
    protected void onSaveInstanceState(Bundle estado) {
        super.onSaveInstanceState(estado);
        estado.putStringArrayList(ESTADO_EJERCICIOS, new ArrayList<>(listaEjSeleccionados));
        estado.putBoolean(EXTRA_ABRIR_CATALOGO, abrirCatalogoAlCargar);
    }
}
