package com.abencar.benimax;

import androidx.credentials.exceptions.GetCredentialCancellationException;
import androidx.credentials.exceptions.NoCredentialException;

import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.FirebaseTooManyRequestsException;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseAuthWeakPasswordException;

import java.io.IOException;
import java.util.Locale;

final class ErroresCuenta {
    static int mensaje(Exception error, OperacionesCuenta.Accion accion) {
        if (error instanceof FirebaseNetworkException) return R.string.cuenta_error_red;
        if (error instanceof FirebaseTooManyRequestsException) return R.string.cuenta_error_intentos;
        if (error instanceof GetCredentialCancellationException) return R.string.cuenta_google_cancelado;
        if (error instanceof NoCredentialException) return R.string.cuenta_google_sin_cuenta;
        if (error instanceof FirebaseAuthWeakPasswordException) return R.string.cuenta_clave_rechazada;
        String codigo = error instanceof FirebaseAuthException
                ? ((FirebaseAuthException) error).getErrorCode() : "";
        if (error != null && error.getCause() instanceof IOException) return R.string.cuenta_error_red;
        return porCodigo(codigo, error == null ? null : error.getMessage(), accion);
    }

    static int porCodigo(String codigo, String detalle, OperacionesCuenta.Accion accion) {
        switch (codigo) {
            case "ERROR_NETWORK_REQUEST_FAILED":
            case "ERROR_WEB_NETWORK_REQUEST_FAILED":
                return R.string.cuenta_error_red;
            case "ERROR_TOO_MANY_REQUESTS":
                return R.string.cuenta_error_intentos;
            case "ERROR_INTERNAL_ERROR":
                // El SDK puede envolver fallos del transporte HTTP en este código genérico.
                String mensaje = detalle == null ? "" : detalle.toLowerCase(Locale.ROOT);
                if (mensaje.contains("failed to connect") || mensaje.contains("unable to resolve host")
                        || mensaje.contains("connection refused") || mensaje.contains("connection reset")
                        || mensaje.contains("network is unreachable") || mensaje.contains("timed out")) {
                    return R.string.cuenta_error_red;
                }
                break;
            case "ERROR_WEAK_PASSWORD":
            case "ERROR_PASSWORD_DOES_NOT_MEET_REQUIREMENTS":
                return R.string.cuenta_clave_rechazada;
            case "ERROR_OPERATION_NOT_ALLOWED":
                return R.string.cuenta_metodo_no_disponible;
            case "ERROR_REQUIRES_RECENT_LOGIN":
            case "ERROR_USER_TOKEN_EXPIRED":
            case "ERROR_INVALID_USER_TOKEN":
                return R.string.cuenta_sesion_caducada;
            case "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL":
                if (accion == OperacionesCuenta.Accion.GOOGLE) return R.string.cuenta_google_otro_metodo;
                break;
            case "ERROR_USER_MISMATCH":
                if (accion == OperacionesCuenta.Accion.ELIMINAR) return R.string.cuenta_borrado_misma_cuenta;
                break;
            case "ERROR_USER_NOT_FOUND":
            case "ERROR_USER_DISABLED":
            case "ERROR_WRONG_PASSWORD":
            case "ERROR_INVALID_CREDENTIAL":
            case "ERROR_INVALID_LOGIN_CREDENTIALS":
                if (accion == OperacionesCuenta.Accion.RECUPERAR) return R.string.cuenta_recuperar_confirmado;
                if (accion == OperacionesCuenta.Accion.CAMBIAR || accion == OperacionesCuenta.Accion.ELIMINAR)
                    return R.string.cuenta_clave_actual_incorrecta;
                if (accion == OperacionesCuenta.Accion.ACCEDER) return R.string.cuenta_acceso_incorrecto;
                break;
            default:
                break;
        }
        switch (accion) {
            case REGISTRAR: return R.string.cuenta_error_registro;
            case ACCEDER: return R.string.cuenta_error_acceso;
            case GOOGLE:
            case ELEGIR_GOOGLE: return R.string.cuenta_google_error;
            case RECUPERAR: return R.string.cuenta_error_recuperar;
            case REENVIAR: return R.string.cuenta_error_envio_verificacion;
            case COMPROBAR: return R.string.cuenta_error_comprobar;
            case CAMBIAR: return R.string.cuenta_error_cambiar;
            case ELIMINAR: return R.string.cuenta_borrado_error;
            default: return R.string.cuenta_error_general;
        }
    }

    private ErroresCuenta() {}
}
