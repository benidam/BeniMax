package com.abencar.benimax;

import android.content.Intent;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.widget.EditText;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;

public class PrivacidadActivity extends AppCompatActivity {
    private String uid;
    private VistaCuenta vista;
    private OperacionesCuenta operaciones;
    private CancellationSignal eleccion;

    @Override protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        uid = estado == null ? FirebaseAuth.getInstance().getUid() : estado.getString("uid");
        if (uid == null) { finish(); return; }
        operaciones = new ViewModelProvider(this).get(OperacionesCuenta.class);
        if (usuario() == null && operaciones.estado().getValue() == null) { finish(); return; }
        setContentView(R.layout.activity_privacidad);
        vista = new VistaCuenta(this);
        findViewById(R.id.volverPrivacidad).setOnClickListener(v -> finish());
        findViewById(R.id.eliminarCuenta).setOnClickListener(v -> confirmar());
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                if (!operaciones.ocupado() && eleccion == null) finish();
            }
        });
        operaciones.estado().observe(this, this::mostrarOperacion);
        if (estado == null && usuario() != null) {
            BorradoCuenta.solicitudExistente(uid).addOnSuccessListener(this, existe -> {
                if (existe && usuario() != null) operaciones.continuarBorrado(getApplicationContext(), uid);
            });
        }
    }

    private FirebaseUser usuario() {
        FirebaseUser actual = FirebaseAuth.getInstance().getCurrentUser();
        return actual != null && actual.getUid().equals(uid) ? actual : null;
    }

    private void confirmar() {
        if (operaciones.ocupado() || eleccion != null || usuario() == null) return;
        new MaterialAlertDialogBuilder(this).setTitle(R.string.cuenta_borrado_titulo)
                .setMessage(R.string.cuenta_borrado_confirmacion)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.cuenta_borrado_confirmar, (d, i) -> reautenticar()).show();
    }

    private void reautenticar() {
        FirebaseUser usuario = usuario();
        if (usuario == null) return;
        boolean clave = OperacionesCuenta.conClave(usuario);
        boolean google = usuario.getProviderData().stream().anyMatch(
                proveedor -> GoogleAuthProvider.PROVIDER_ID.equals(proveedor.getProviderId()));
        if (clave && google && CredencialGoogle.cliente(this) != 0) {
            new MaterialAlertDialogBuilder(this).setTitle(R.string.cuenta_borrado_identidad)
                    .setItems(new String[]{getString(R.string.password), getString(R.string.cuenta_google)},
                            (dialogo, i) -> { if (i == 0) conClave(usuario); else conGoogle(usuario); })
                    .setNegativeButton(android.R.string.cancel, null).show();
        } else if (clave) conClave(usuario);
        else if (google) conGoogle(usuario);
        else vista.mensaje(R.string.cuenta_metodo_no_disponible);
    }

    private void conClave(FirebaseUser usuario) {
        android.view.View formulario = getLayoutInflater().inflate(R.layout.dialogo_reautenticar_cuenta, null);
        EditText clave = formulario.findViewById(R.id.claveReautenticar);
        AlertDialog dialogo = new MaterialAlertDialogBuilder(this).setTitle(R.string.cuenta_borrado_identidad)
                .setView(formulario).setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.cuenta_borrado_confirmar, null).show();
        dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String actual = clave.getText().toString();
            if (!vista.requerido(clave, actual.isEmpty() ? R.string.cuenta_clave_requerida : 0)) return;
            dialogo.dismiss();
            operaciones.eliminar(getApplicationContext(), usuario, EmailAuthProvider.getCredential(usuario.getEmail(), actual));
        });
    }

    private void conGoogle(FirebaseUser usuario) {
        int cliente = CredencialGoogle.cliente(this);
        if (cliente == 0) { vista.mensaje(R.string.cuenta_google_sin_configuracion); return; }
        eleccion = new CancellationSignal();
        controles(false);
        vista.mensaje(getString(R.string.cuenta_borrado_identidad), true);
        CredencialGoogle.solicitar(this, cliente, eleccion, token -> {
            eleccion = null;
            if (usuario() != null) {
                operaciones.eliminar(getApplicationContext(), usuario, GoogleAuthProvider.getCredential(token, null));
            } else finish();
        }, error -> {
            eleccion = null;
            controles(true);
            vista.mensaje(ErroresCuenta.mensaje(error, OperacionesCuenta.Accion.GOOGLE));
        });
    }

    private void controles(boolean libre) {
        findViewById(R.id.eliminarCuenta).setEnabled(libre);
        findViewById(R.id.volverPrivacidad).setEnabled(libre);
    }

    private void mostrarOperacion(OperacionesCuenta.Estado estado) {
        if (estado == null) return;
        controles(!estado.cargando);
        if (estado.cargando) { vista.carga(estado.accion); return; }
        if (estado.error != null) {
            vista.mensaje(BorradoCuenta.mensaje(estado.error));
            return;
        }
        Toast.makeText(this, operaciones.limpiezaConfirmada()
                ? R.string.cuenta_borrado_aceptado : R.string.cuenta_borrado_aceptado_cache, Toast.LENGTH_LONG).show();
        startActivity(new Intent(this, LoginActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        finish();
    }

    @Override protected void onSaveInstanceState(Bundle estado) {
        super.onSaveInstanceState(estado);
        estado.putString("uid", uid);
    }

    @Override protected void onDestroy() {
        if (eleccion != null) eleccion.cancel();
        super.onDestroy();
    }
}
