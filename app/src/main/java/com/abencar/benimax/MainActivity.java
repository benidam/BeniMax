package com.abencar.benimax;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        configurarAccesos();
    }

    @Override
    protected void onStart() {
        super.onStart();
        FirebaseUser usuario = FirebaseAuth.getInstance().getCurrentUser();
        if (usuario == null) {
            Intent login = new Intent(this, LoginActivity.class);
            login.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(login);
            finish();
            return;
        }

        TextView saludo = findViewById(R.id.tvSaludo);
        String nombre = usuario.getDisplayName();
        if (nombre == null || nombre.trim().isEmpty()) {
            saludo.setText(R.string.dashboard_saludo);
        } else {
            saludo.setText(getString(R.string.dashboard_saludo_nombre, nombre.trim()));
        }
    }

    private void configurarAccesos() {
        // El entrenamiento empieza eligiendo la rutina que contiene sus ejercicios.
        View.OnClickListener elegirRutina = v -> startActivity(new Intent(this, MisRutinasActivity.class));
        findViewById(R.id.btnComenzarEntreno).setOnClickListener(elegirRutina);
        findViewById(R.id.btnEntrenar).setOnClickListener(elegirRutina);
        findViewById(R.id.btnMisRutinas).setOnClickListener(elegirRutina);

        findViewById(R.id.btnCrearRutina).setOnClickListener(v ->
                startActivity(new Intent(this, CrearRutinaActivity.class)));

        findViewById(R.id.btnBiblioteca).setOnClickListener(v -> {
            Intent biblioteca = new Intent(this, CrearRutinaActivity.class);
            biblioteca.putExtra(CrearRutinaActivity.EXTRA_ABRIR_CATALOGO, true);
            startActivity(biblioteca);
        });
    }
}
