package com.abencar.benimax;

import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.GetCredentialException;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public class LoginActivity extends AppCompatActivity {
    private EditText correo, clave, confirmacion;
    private OperacionesCuenta operaciones;
    private VistaCuenta vista;
    private boolean registro, verificar;
    private CancellationSignal eleccionGoogle;
    private OnBackPressedCallback atras;

    @Override protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        operaciones = new ViewModelProvider(this).get(OperacionesCuenta.class);
        FirebaseUser usuario = usuario();
        verificar = usuario != null && (operaciones.mostrandoRegistro(usuario)
                || estado != null && estado.getBoolean("verificar"));
        if (usuario != null && !verificar && !operaciones.ocupado()) {
            entrar();
            return;
        }
        setContentView(R.layout.activity_login);
        vista = new VistaCuenta(this);
        correo = findViewById(R.id.etCorreo);
        clave = findViewById(R.id.etContra);
        confirmacion = findViewById(R.id.confirmarClaveRegistro);
        ((TextView) findViewById(R.id.requisitosClaveRegistro)).setText(vista.requisitosClave());
        registro = estado != null && estado.getBoolean("registro");
        findViewById(R.id.btnValidarlog).setOnClickListener(v -> enviarCredenciales());
        findViewById(R.id.btnRegistrarse).setOnClickListener(v -> alternarModo());
        findViewById(R.id.btnRecuperar).setOnClickListener(v -> recuperar());
        findViewById(R.id.btnGoogle).setOnClickListener(v -> google());
        findViewById(R.id.reenviarVerificacion).setOnClickListener(v -> vista.reenviar(operaciones, usuario()));
        findViewById(R.id.comprobarVerificacion).setOnClickListener(v -> operaciones.comprobar(usuario()));
        findViewById(R.id.continuarVerificacion).setOnClickListener(v -> entrar());
        atras = new OnBackPressedCallback(false) {
            @Override public void handleOnBackPressed() {
                if (operaciones.ocupado()) return;
                if (verificar) entrar();
                else if (registro) alternarModo();
            }
        };
        getOnBackPressedDispatcher().addCallback(this, atras);
        pintar();
        operaciones.estado().observe(this, this::pintarOperacion);
    }

    private FirebaseUser usuario() { return FirebaseAuth.getInstance().getCurrentUser(); }

    private void entrar() {
        if (isFinishing() || isDestroyed()) return;
        startActivity(new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        finish();
    }

    private void enviarCredenciales() {
        if (operaciones.ocupado()) return;
        String email = correo.getText().toString().trim();
        String password = clave.getText().toString();
        if (!vista.requerido(correo, ValidacionCuenta.correoValido(email) ? 0 : R.string.cuenta_correo_invalido)) return;
        if (!registro) {
            if (vista.requerido(clave, password.isEmpty() ? R.string.cuenta_clave_requerida : 0)) {
                operaciones.acceder(email, password);
            }
            return;
        }
        if (vista.requerido(clave, ValidacionCuenta.errorClaveNueva(password))
                && vista.requerido(confirmacion, ValidacionCuenta.errorConfirmacion(password, confirmacion.getText().toString()))) {
            operaciones.registrar(email, password);
        }
    }

    private void recuperar() {
        String email = correo.getText().toString().trim();
        if (vista.requerido(correo, ValidacionCuenta.correoValido(email) ? 0 : R.string.cuenta_correo_invalido)) {
            operaciones.recuperar(email);
        }
    }

    private void alternarModo() {
        registro = !registro;
        clave.setText("");
        confirmacion.setText("");
        clave.setError(null);
        confirmacion.setError(null);
        vista.mensaje(0);
        pintar();
    }

    private void pintar() {
        boolean ocupado = operaciones.ocupado();
        FirebaseUser usuario = usuario();
        verificar |= operaciones.mostrandoRegistro(usuario);
        findViewById(R.id.formularioAcceso).setVisibility(verificar ? View.GONE : View.VISIBLE);
        vista.verificacion(usuario, verificar, ocupado);
        View continuar = findViewById(R.id.continuarVerificacion);
        continuar.setVisibility(verificar ? View.VISIBLE : View.GONE);
        continuar.setEnabled(!ocupado);
        int registroVisible = registro ? View.VISIBLE : View.GONE;
        confirmacion.setVisibility(registroVisible);
        findViewById(R.id.requisitosClaveRegistro).setVisibility(registroVisible);
        findViewById(R.id.btnGoogle).setVisibility(registro ? View.GONE : View.VISIBLE);
        findViewById(R.id.btnRecuperar).setVisibility(registro ? View.GONE : View.VISIBLE);
        ((TextView) findViewById(R.id.textView)).setText(registro ? R.string.cuenta_crear : R.string.login);
        ((Button) findViewById(R.id.btnValidarlog)).setText(registro ? R.string.cuenta_crear : R.string.enter);
        ((Button) findViewById(R.id.btnRegistrarse)).setText(registro ? R.string.cuenta_volver_acceso : R.string.register);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) clave.setAutofillHints(registro ? "newPassword" : "password");
        for (int id : new int[]{R.id.etCorreo, R.id.etContra, R.id.confirmarClaveRegistro,
                R.id.btnValidarlog, R.id.btnRegistrarse, R.id.btnGoogle, R.id.btnRecuperar}) {
            findViewById(id).setEnabled(!ocupado);
        }
        atras.setEnabled(ocupado || verificar || registro);
    }

    private void pintarOperacion(OperacionesCuenta.Estado estado) {
        pintar();
        if (estado == null) { vista.mensaje(0); return; }
        if (estado.cargando) { vista.carga(estado.accion); return; }
        switch (estado.accion) {
            case ACCEDER:
            case GOOGLE:
                if (estado.error == null) { entrar(); return; }
                break;
            case REGISTRAR:
                if (operaciones.mostrandoRegistro(usuario())) {
                    if (estado.error == null) vista.mensaje(R.string.cuenta_correo_enviado);
                    else vista.mensaje(getString(R.string.cuenta_registro_sin_correo) + " "
                            + getString(ErroresCuenta.mensaje(estado.error, OperacionesCuenta.Accion.REENVIAR)), false);
                    return;
                }
                break;
            case RECUPERAR:
                if (estado.error == null) { vista.mensaje(R.string.cuenta_recuperar_confirmado); return; }
                break;
            case REENVIAR:
            case COMPROBAR:
                vista.resultadoVerificacion(estado, usuario());
                return;
            default:
                break;
        }
        vista.mensaje(ErroresCuenta.mensaje(estado.error, estado.accion));
    }

    private void google() {
        int id = getResources().getIdentifier("default_web_client_id", "string", getPackageName());
        if (id == 0) { vista.mensaje(R.string.cuenta_google_sin_configuracion); return; }
        if (!operaciones.elegirGoogle()) return;
        try {
            GetCredentialRequest solicitud = new GetCredentialRequest.Builder()
                    .addCredentialOption(new GetSignInWithGoogleOption.Builder(getString(id)).build()).build();
            eleccionGoogle = new CancellationSignal();
            CredentialManager.create(this).getCredentialAsync(this, solicitud, eleccionGoogle,
                    ContextCompat.getMainExecutor(this), new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                    @Override public void onResult(GetCredentialResponse respuesta) {
                        if (isDestroyed() || isFinishing()) return;
                        eleccionGoogle = null;
                        try {
                            Credential c = respuesta.getCredential();
                            if (!(c instanceof CustomCredential)
                                    || !GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(c.getType())) {
                                throw new IllegalArgumentException();
                            }
                            operaciones.aceptarGoogle(GoogleIdTokenCredential.createFrom(c.getData()).getIdToken());
                        } catch (Exception error) {
                            operaciones.terminarEleccionGoogle(error);
                        }
                    }

                    @Override public void onError(GetCredentialException error) {
                        if (isDestroyed() || isFinishing()) return;
                        eleccionGoogle = null;
                        operaciones.terminarEleccionGoogle(error);
                    }
                    });
        } catch (RuntimeException error) {
            eleccionGoogle = null;
            operaciones.terminarEleccionGoogle(error);
        }
    }

    @Override protected void onSaveInstanceState(Bundle estado) {
        super.onSaveInstanceState(estado);
        estado.putBoolean("registro", registro);
        estado.putBoolean("verificar", verificar);
    }

    @Override protected void onDestroy() {
        if (eleccionGoogle != null) {
            eleccionGoogle.cancel();
            operaciones.terminarEleccionGoogle(null);
        }
        super.onDestroy();
    }
}
