package com.abencar.benimax;

import org.junit.Test;

import static com.abencar.benimax.OperacionesCuenta.Accion.*;
import static org.junit.Assert.assertEquals;

public class ErroresCuentaTest {
    @Test public void recuperacionNoDistingueSiLaCuentaExiste() {
        for (String codigo : new String[]{"ERROR_USER_NOT_FOUND", "ERROR_USER_DISABLED", "ERROR_INVALID_CREDENTIAL"}) {
            assertEquals(R.string.cuenta_recuperar_confirmado, ErroresCuenta.porCodigo(codigo, null, RECUPERAR));
        }
    }

    @Test public void diferenciaRedYLimiteDeIntentos() {
        assertEquals(R.string.cuenta_error_red, ErroresCuenta.porCodigo("ERROR_WEB_NETWORK_REQUEST_FAILED", null, REGISTRAR));
        assertEquals(R.string.cuenta_error_red, ErroresCuenta.porCodigo("ERROR_NETWORK_REQUEST_FAILED", null, RECUPERAR));
        assertEquals(R.string.cuenta_error_intentos, ErroresCuenta.porCodigo("ERROR_TOO_MANY_REQUESTS", null, REENVIAR));
    }

    @Test public void reconoceFallosDeTransporteEnvueltosEnErrorInterno() {
        assertEquals(R.string.cuenta_error_red, ErroresCuenta.porCodigo(
                "ERROR_INTERNAL_ERROR", "An internal error has occurred. [ Failed to connect to /127.0.0.1 ]", RECUPERAR));
        assertEquals(R.string.cuenta_error_recuperar, ErroresCuenta.porCodigo(
                "ERROR_INTERNAL_ERROR", "An internal error has occurred.", RECUPERAR));
    }

    @Test public void adaptaElErrorDeCredencialesAlContexto() {
        String codigo = "ERROR_INVALID_LOGIN_CREDENTIALS";
        assertEquals(R.string.cuenta_acceso_incorrecto, ErroresCuenta.porCodigo(codigo, null, ACCEDER));
        assertEquals(R.string.cuenta_clave_actual_incorrecta, ErroresCuenta.porCodigo(codigo, null, CAMBIAR));
        assertEquals(R.string.cuenta_google_otro_metodo,
                ErroresCuenta.porCodigo("ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL", null, GOOGLE));
        assertEquals(R.string.cuenta_clave_rechazada, ErroresCuenta.porCodigo("ERROR_WEAK_PASSWORD", null, CAMBIAR));
        assertEquals(R.string.cuenta_sesion_caducada,
                ErroresCuenta.porCodigo("ERROR_REQUIRES_RECENT_LOGIN", null, CAMBIAR));
    }
}
