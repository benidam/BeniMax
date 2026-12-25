package com.abencar.benimax;

import android.view.View;
import android.graphics.Rect;
import android.widget.EditText;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseUser;

final class VistaCuenta {
    private final AppCompatActivity pantalla;

    VistaCuenta(AppCompatActivity pantalla) {
        this.pantalla = pantalla;
    }

    void verificacion(FirebaseUser usuario, boolean mostrar, boolean ocupado) {
        pantalla.findViewById(R.id.panelVerificacion).setVisibility(mostrar ? View.VISIBLE : View.GONE);
        if (!mostrar || usuario == null) return;
        TextView estado = pantalla.findViewById(R.id.estadoVerificacion);
        estado.setText(usuario.isEmailVerified() ? R.string.cuenta_correo_verificado : R.string.cuenta_correo_pendiente);
        int visibilidad = usuario.isEmailVerified() ? View.GONE : View.VISIBLE;
        for (int id : new int[]{R.id.comprobarVerificacion, R.id.reenviarVerificacion}) {
            View boton = pantalla.findViewById(id);
            boton.setVisibility(visibilidad);
            boton.setEnabled(!ocupado);
        }
    }

    void mensaje(int texto) {
        mensaje(texto == 0 ? "" : pantalla.getString(texto), false);
    }

    void mensaje(String texto, boolean cargando) {
        View estado = pantalla.findViewById(R.id.estadoOperacionCuenta);
        estado.setVisibility(texto.isEmpty() ? View.GONE : View.VISIBLE);
        pantalla.findViewById(R.id.cargaCuenta).setVisibility(cargando ? View.VISIBLE : View.GONE);
        ((TextView) pantalla.findViewById(R.id.mensajeCuenta)).setText(texto);
        if (!texto.isEmpty()) estado.post(() ->
                estado.requestRectangleOnScreen(new Rect(0, 0, estado.getWidth(), estado.getHeight())));
    }

    void carga(OperacionesCuenta.Accion accion) {
        int texto;
        switch (accion) {
            case REGISTRAR: texto = R.string.cuenta_registrando; break;
            case RECUPERAR:
            case REENVIAR: texto = R.string.cuenta_enviando; break;
            case COMPROBAR: texto = R.string.cuenta_comprobando; break;
            case CAMBIAR: texto = R.string.cuenta_cambiando; break;
            case ELIMINAR: texto = R.string.cuenta_borrado_enviando; break;
            default: texto = R.string.cuenta_accediendo; break;
        }
        mensaje(pantalla.getString(texto), true);
    }

    void reenviar(OperacionesCuenta operaciones, FirebaseUser usuario) {
        if (!operaciones.reenviar(usuario)) {
            mensaje(pantalla.getString(R.string.cuenta_esperar_reenvio, operaciones.esperaReenvio()), false);
        }
    }

    void resultadoVerificacion(OperacionesCuenta.Estado estado, FirebaseUser usuario) {
        if (estado.error != null) {
            mensaje(ErroresCuenta.mensaje(estado.error, estado.accion));
        } else if (estado.accion == OperacionesCuenta.Accion.REENVIAR) {
            mensaje(R.string.cuenta_correo_enviado);
        } else if (usuario != null) {
            mensaje(usuario.isEmailVerified() ? R.string.cuenta_correo_verificado : R.string.cuenta_correo_aun_pendiente);
        }
    }

    String requisitosClave() {
        return pantalla.getString(R.string.cuenta_longitud_clave,
                ValidacionCuenta.MINIMO_CLAVE, ValidacionCuenta.MAXIMO_CLAVE);
    }

    boolean requerido(EditText campo, int error) {
        if (error == 0) return true;
        campo.setError(error == R.string.cuenta_longitud_clave ? requisitosClave() : pantalla.getString(error));
        campo.requestFocus();
        return false;
    }
}
