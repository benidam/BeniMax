package com.abencar.benimax;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.ArrayList;
import java.util.List;

public class MisRutinasActivity extends AppCompatActivity {

    private LinearLayout contenedorRutinas;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_mis_rutinas);
        contenedorRutinas = findViewById(R.id.contenedorRutinas);
        TextView estado = findViewById(R.id.estadoRutinas);

        FirebaseUser usuario = FirebaseAuth.getInstance().getCurrentUser();
        if (usuario == null) {
            startActivity(new Intent(this, LoginActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            finish();
            return;
        }

        FirebaseFirestore.getInstance().collection("usuarios").document(usuario.getUid())
                .collection("rutinas").get().addOnCompleteListener(task -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (!task.isSuccessful()) {
                        estado.setText(R.string.rutinas_error);
                        return;
                    }
                    QuerySnapshot rutinas = task.getResult();
                    boolean desdeCache = rutinas.getMetadata().isFromCache();
                    if (rutinas.isEmpty()) {
                        estado.setText(desdeCache ? R.string.rutinas_sin_conexion : R.string.rutinas_vacio);
                        return;
                    }
                    if (desdeCache) {
                        estado.setText(R.string.rutinas_cache);
                    } else {
                        estado.setVisibility(View.GONE);
                    }
                    for (QueryDocumentSnapshot documento : rutinas) {
                        mostrarRutina(documento);
                    }
                });
    }

    private void mostrarRutina(QueryDocumentSnapshot documento) {
        View tarjeta = getLayoutInflater().inflate(R.layout.item_rutina, contenedorRutinas, false);
        TextView titulo = tarjeta.findViewById(R.id.nombreRutina);
        TextView subtitulo = tarjeta.findViewById(R.id.detalleRutina);

        Object nombre = documento.get("nombre");
        if (nombre instanceof String && !((String) nombre).trim().isEmpty()) {
            titulo.setText((String) nombre);
        } else {
            titulo.setText(R.string.rutina_sin_nombre);
        }

        ArrayList<String> ejercicios = new ArrayList<>();
        Object campo = documento.get("ejercicios");
        if (campo instanceof List<?>) {
            for (Object valor : (List<?>) campo) {
                if (valor instanceof String && !((String) valor).trim().isEmpty()) {
                    ejercicios.add((String) valor);
                }
            }
        }
        ArrayList<String> detalles = new ArrayList<>();
        if (campo instanceof List<?> && ejercicios.size() == ((List<?>) campo).size()) {
            int cantidad = ejercicios.size();
            detalles.add(getResources().getQuantityString(R.plurals.numero_ejercicios, cantidad, cantidad));
        }
        Object fecha = documento.get("fecha");
        if (fecha instanceof Timestamp) {
            String dia = DateFormat.getDateFormat(this).format(((Timestamp) fecha).toDate());
            detalles.add(getString(R.string.rutina_creada, dia));
        }
        subtitulo.setText(TextUtils.join(" · ", detalles));
        subtitulo.setVisibility(detalles.isEmpty() ? View.GONE : View.VISIBLE);

        tarjeta.setOnClickListener(v -> {
            if (ejercicios.isEmpty()) {
                Toast.makeText(this, R.string.rutina_vacia, Toast.LENGTH_SHORT).show();
                return;
            }
            Intent intent = new Intent(this, EntrenamientoActivity.class);
            intent.putExtra("CLAVE_ID_RUTINA", documento.getId());
            intent.putExtra("CLAVE_NOMBRE_RUTINA", titulo.getText().toString());
            intent.putStringArrayListExtra("CLAVE_LISTA_EJ", ejercicios);
            startActivity(intent);
        });
        contenedorRutinas.addView(tarjeta);
    }
}
