package com.abencar.benimax;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;

public class PerfilActivity extends AppCompatActivity {
    private final int[] campos = {R.id.edad, R.id.altura, R.id.nivel, R.id.preferencia, R.id.descansoPerfil};
    private final String[] claves = {"edad", "altura", "nivel", "preferencia", "descanso"};
    private FirebaseUser usuario;
    private SharedPreferences datos;
    private String prefijo;
    private HistorialPeso pesos;

    @Override protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        usuario = FirebaseAuth.getInstance().getCurrentUser();
        if (usuario == null) { finish(); return; }
        Navegacion.mostrar(this, R.layout.activity_perfil, 4);
        prefijo = usuario.getUid() + "/";
        datos = getSharedPreferences("perfil", MODE_PRIVATE);
        campo(R.id.nombrePerfil).setText(usuario.getDisplayName());
        for (int i = 0; i < campos.length; i++) {
            campo(campos[i]).setText(datos.getString(prefijo + claves[i], campos[i] == R.id.descansoPerfil ? "120" : ""));
        }
        identidad();
        configurarPeso();
        findViewById(R.id.guardarPerfil).setOnClickListener(v -> guardar());
        findViewById(R.id.cambiarCorreo).setOnClickListener(v -> correo());
        findViewById(R.id.verMetas).setOnClickListener(v -> startActivity(new Intent(this, MiProgresoActivity.class)));
        findViewById(R.id.modoEntrenador).setOnClickListener(v -> startActivity(new Intent(this,EntrenadorActivity.class).putExtra("entrenador",true)));
        findViewById(R.id.miEntrenador).setOnClickListener(v -> startActivity(new Intent(this,EntrenadorActivity.class).putExtra("entrenador",false)));
        findViewById(R.id.abrirConfiguracion).setOnClickListener(v -> startActivity(new Intent(this,ConfiguracionActivity.class)));
    }

    private boolean titular() {
        return usuario != null && usuario.getUid().equals(FirebaseAuth.getInstance().getUid());
    }

    @Override protected void onStart() {
        super.onStart();
        if (!titular()) { finish(); return; }
        pesos.actualizar();
        usuario.reload().addOnSuccessListener(this, unused -> { if (titular()) identidad(); });
    }

    private void configurarPeso() {
        pesos = new androidx.lifecycle.ViewModelProvider(this).get(HistorialPeso.class);
        EditText entrada = campo(R.id.pesoPerfilEntrada);
        entrada.setRawInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        android.widget.Button guardar = findViewById(R.id.pesoPerfilGuardar);
        TextView actual = findViewById(R.id.pesoPerfilActual);
        TextView fecha = findViewById(R.id.pesoPerfilFecha);
        entrada.setText(pesos.borrador);
        guardar.setOnClickListener(v -> {
            try {
                pesos.borrador = entrada.getText().toString();
                pesos.guardar(RegistroPeso.leerGramos(pesos.borrador));
            } catch (IllegalArgumentException error) { entrada.setError("Introduce un peso válido en kg"); }
        });
        findViewById(R.id.pesoPerfilReintentar).setOnClickListener(v -> pesos.actualizar());
        pesos.estado.observe(this, estado -> {
            if (!titular()) { finish(); return; }
            guardar.setEnabled(pesos.puedeGuardar());
            entrada.setEnabled(pesos.puedeGuardar());
            if (pesos.guardado) { entrada.setText(""); pesos.guardado = false; aviso("Medición guardada"); }
            boolean error = estado == HistorialPeso.Estado.ERROR_LECTURA || estado == HistorialPeso.Estado.SIN_PERMISO || estado == HistorialPeso.Estado.PENDIENTE;
            findViewById(R.id.pesoPerfilReintentar).setVisibility(error ? android.view.View.VISIBLE : android.view.View.GONE);
            actual.setText(pesos.registros.isEmpty() ? (estado == HistorialPeso.Estado.LISTO ? "Sin mediciones" : "Peso no disponible")
                    : RegistroPeso.kilos(pesos.registros.get(0).gramos) + " kg");
            fecha.setText(estado == HistorialPeso.Estado.GUARDANDO ? "Guardando…" : error ? "No se pudo confirmar la lectura" :
                    estado == HistorialPeso.Estado.ERROR_ENVIO ? "No se pudo guardar. Reintenta." : pesos.registros.isEmpty() ? "" :
                    android.text.format.DateFormat.format("dd/MM/yyyy HH:mm", pesos.registros.get(0).fechaMillis));
        });
    }

    private void identidad() {
        String nombre = usuario.getDisplayName();
        if (nombre == null || nombre.trim().isEmpty()) nombre = usuario.getEmail();
        String iniciales = "";
        if (nombre != null) {
            for (String parte : nombre.trim().split("\\s+")) {
                if (!parte.isEmpty()) iniciales += parte.substring(0, parte.offsetByCodePoints(0, 1));
                if (iniciales.length() >= 2) break;
            }
        }
        ((TextView) findViewById(R.id.avatar)).setText(iniciales.toUpperCase(java.util.Locale.ROOT));
        ((TextView) findViewById(R.id.correo)).setText(usuario.getEmail());
    }

    private EditText campo(int id) { return findViewById(id); }
    private String valor(int id) { return campo(id).getText().toString().trim(); }
    private void aviso(String mensaje) { Toast.makeText(this, mensaje, Toast.LENGTH_LONG).show(); }

    private boolean valido(int id, int minimo, int maximo) {
        if (valor(id).isEmpty() && id != R.id.descansoPerfil) return true;
        try {
            int n = Integer.parseInt(valor(id));
            if (n >= minimo && n <= maximo) return true;
        } catch (NumberFormatException ignorada) { }
        campo(id).setError("Introduce un valor entre " + minimo + " y " + maximo);
        campo(id).requestFocus();
        return false;
    }

    private void guardar() {
        if (!titular() || !valido(R.id.edad, 1, 125) || !valido(R.id.altura, 1, 300)
                || !valido(R.id.descansoPerfil, 0, 3600)) return;
        SharedPreferences.Editor editor = datos.edit();
        for (int i = 0; i < campos.length; i++) editor.putString(prefijo + claves[i], valor(campos[i]));
        editor.apply();
        String nombre = valor(R.id.nombrePerfil);
        if (nombre.equals(usuario.getDisplayName()) || (nombre.isEmpty() && usuario.getDisplayName() == null)) {
            aviso("Preferencias guardadas");
            return;
        }
        usuario.updateProfile(new UserProfileChangeRequest.Builder().setDisplayName(nombre.isEmpty() ? null : nombre).build())
                .addOnCompleteListener(this, t -> {
                    if (!titular()) return;
                    identidad();
                    aviso(t.isSuccessful() ? "Perfil guardado" : "Preferencias guardadas. No se pudo actualizar el nombre.");
                });
    }

    private void correo() {
        EditText entrada = new EditText(this);
        entrada.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        new AlertDialog.Builder(this).setTitle("Verificar nuevo correo").setView(entrada)
                .setNegativeButton(android.R.string.cancel, null).setPositiveButton("Enviar enlace", (d, i) -> {
                    String nuevo = entrada.getText().toString().trim();
                    if (!titular() || !android.util.Patterns.EMAIL_ADDRESS.matcher(nuevo).matches()) {
                        aviso("Revisa el correo"); return;
                    }
                    usuario.verifyBeforeUpdateEmail(nuevo).addOnCompleteListener(this, t -> aviso(t.isSuccessful()
                            ? "Abre el enlace del nuevo correo para confirmar el cambio."
                            : "No se pudo enviar el enlace. Vuelve a iniciar sesión y revisa el correo."));
                }).show();
    }
}
