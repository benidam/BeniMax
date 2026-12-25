package com.abencar.benimax;

import android.content.Context;
import android.os.SystemClock;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;

import java.util.function.Supplier;

public class OperacionesCuenta extends ViewModel {
    enum Accion { ACCEDER, REGISTRAR, RECUPERAR, ELEGIR_GOOGLE, GOOGLE, REENVIAR, COMPROBAR, CAMBIAR, ELIMINAR }

    static final class Estado {
        final Accion accion;
        final boolean cargando;
        final Exception error;

        Estado(Accion accion, boolean cargando, Exception error) {
            this.accion = accion;
            this.cargando = cargando;
            this.error = error;
        }
    }

    private static final long ESPERA_REENVIO_MS = 60_000L;
    private final MutableLiveData<Estado> estado = new MutableLiveData<>();
    private final FirebaseAuth auth = FirebaseAuth.getInstance();
    private String uidRegistro;
    private long proximoEnvio;
    private boolean limpiezaConfirmada;

    LiveData<Estado> estado() { return estado; }
    boolean ocupado() { return estado.getValue() != null && estado.getValue().cargando; }

    boolean mostrandoRegistro(FirebaseUser usuario) {
        return usuario != null && usuario.getUid().equals(uidRegistro);
    }

    void acceder(String correo, String clave) {
        ejecutar(Accion.ACCEDER, () -> auth.signInWithEmailAndPassword(correo, clave));
    }

    void registrar(String correo, String clave) {
        ejecutar(Accion.REGISTRAR, () -> auth.createUserWithEmailAndPassword(correo, clave).onSuccessTask(r -> {
            FirebaseUser nuevo = r.getUser();
            if (nuevo == null || !nuevo.getUid().equals(auth.getUid())) {
                return Tasks.forException(new IllegalStateException());
            }
            uidRegistro = nuevo.getUid();
            return enviarVerificacion(nuevo);
        }));
    }

    void recuperar(String correo) {
        ejecutar(Accion.RECUPERAR, () -> {
            auth.useAppLanguage();
            return auth.sendPasswordResetEmail(correo);
        });
    }

    static boolean conClave(FirebaseUser usuario) {
        return usuario != null && usuario.getEmail() != null
                && usuario.getProviderData().stream().anyMatch(
                        proveedor -> EmailAuthProvider.PROVIDER_ID.equals(proveedor.getProviderId()));
    }

    boolean reenviar(FirebaseUser usuario) {
        if (esperaReenvio() > 0) return false;
        if (conClave(usuario) && !usuario.isEmailVerified() && usuario.getUid().equals(auth.getUid())) {
            ejecutar(Accion.REENVIAR, () -> enviarVerificacion(usuario));
        }
        return true;
    }

    long esperaReenvio() {
        return Math.max(0, (proximoEnvio - SystemClock.elapsedRealtime() + 999) / 1000);
    }

    private Task<Void> enviarVerificacion(FirebaseUser usuario) {
        auth.useAppLanguage();
        return usuario.sendEmailVerification().addOnSuccessListener(
                ignorado -> proximoEnvio = SystemClock.elapsedRealtime() + ESPERA_REENVIO_MS);
    }

    void comprobar(FirebaseUser usuario) {
        if (usuario != null && usuario.getUid().equals(auth.getUid())) {
            ejecutar(Accion.COMPROBAR, usuario::reload);
        }
    }

    void cambiar(FirebaseUser usuario, String actual, String nueva) {
        if (!conClave(usuario) || !usuario.getUid().equals(auth.getUid())) return;
        ejecutar(Accion.CAMBIAR, () -> usuario
                .reauthenticate(EmailAuthProvider.getCredential(usuario.getEmail(), actual))
                .onSuccessTask(ignorado -> usuario.getUid().equals(auth.getUid())
                        ? usuario.updatePassword(nueva) : Tasks.forException(new IllegalStateException())));
    }

    void eliminar(Context contexto, FirebaseUser usuario, AuthCredential credencial) {
        String uid = usuario.getUid();
        if (!uid.equals(auth.getUid())) return;
        ejecutar(Accion.ELIMINAR, () -> usuario.reauthenticate(credencial)
                .onSuccessTask(ignorado -> uid.equals(auth.getUid())
                        ? usuario.getIdToken(true) : Tasks.forException(new IllegalStateException()))
                .onSuccessTask(ignorado -> BorradoCuenta.solicitar(uid))
                .onSuccessTask(ignorado -> limpiarBorrado(contexto, uid)));
    }

    void continuarBorrado(Context contexto, String uid) {
        if (uid.equals(auth.getUid())) ejecutar(Accion.ELIMINAR, () -> limpiarBorrado(contexto, uid));
    }

    private Task<Boolean> limpiarBorrado(Context contexto, String uid) {
        return BorradoCuenta.cerrarSesion(contexto, uid).continueWith(tarea -> {
            limpiezaConfirmada = tarea.isSuccessful() && Boolean.TRUE.equals(tarea.getResult());
            return limpiezaConfirmada;
        });
    }

    boolean limpiezaConfirmada() { return limpiezaConfirmada; }

    boolean elegirGoogle() {
        if (ocupado()) return false;
        estado.setValue(new Estado(Accion.ELEGIR_GOOGLE, true, null));
        return true;
    }

    void aceptarGoogle(String token) {
        if (!eligiendoGoogle()) return;
        iniciar(Accion.GOOGLE, () -> auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)));
    }

    void terminarEleccionGoogle(Exception error) {
        if (eligiendoGoogle()) estado.setValue(error == null ? null : new Estado(Accion.ELEGIR_GOOGLE, false, error));
    }

    private boolean eligiendoGoogle() {
        return ocupado() && estado.getValue().accion == Accion.ELEGIR_GOOGLE;
    }

    private void ejecutar(Accion accion, Supplier<Task<?>> tarea) {
        if (!ocupado()) iniciar(accion, tarea);
    }

    private void iniciar(Accion accion, Supplier<Task<?>> tarea) {
        estado.setValue(new Estado(accion, true, null));
        try {
            tarea.get().addOnCompleteListener(t -> estado.setValue(new Estado(accion, false,
                    t.isSuccessful() ? null : t.getException() != null ? t.getException() : new IllegalStateException())));
        } catch (RuntimeException error) {
            estado.setValue(new Estado(accion, false, error));
        }
    }
}
