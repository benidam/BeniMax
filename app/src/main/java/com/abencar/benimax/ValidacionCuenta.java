package com.abencar.benimax;

import java.util.regex.Pattern;

final class ValidacionCuenta {
    static final int MINIMO_CLAVE = 12;
    static final int MAXIMO_CLAVE = 128;
    private static final Pattern CORREO = Pattern.compile(
            "[^\\s\\p{Z}@,;<>]+@[^\\s\\p{Z}@,;<>.]+(?:\\.[^\\s\\p{Z}@,;<>.]+)+");

    static boolean correoValido(String correo) {
        return correo != null && CORREO.matcher(correo.trim()).matches();
    }

    static int errorClaveNueva(String clave) {
        if (clave == null || clave.codePoints().allMatch(c -> Character.isWhitespace(c) || Character.isSpaceChar(c))) {
            return R.string.cuenta_clave_requerida;
        }
        int longitud = clave.codePointCount(0, clave.length());
        return longitud < MINIMO_CLAVE || longitud > MAXIMO_CLAVE ? R.string.cuenta_longitud_clave : 0;
    }

    static int errorConfirmacion(String clave, String confirmacion) {
        return clave.equals(confirmacion) ? 0 : R.string.cuenta_claves_distintas;
    }

    static int errorCambio(String actual, String nueva) {
        return actual.equals(nueva) ? R.string.cuenta_clave_repetida : errorClaveNueva(nueva);
    }

    private ValidacionCuenta() {}
}
