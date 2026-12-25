package com.abencar.benimax;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ValidacionCuentaTest {
    @Test public void compruebaFormatoDeCorreoSinCambiarLaDireccion() {
        assertTrue(ValidacionCuenta.correoValido("  usuario+rutina@example.com  "));
        assertFalse(ValidacionCuenta.correoValido("usuario@example"));
        assertFalse(ValidacionCuenta.correoValido("usuario@ejemplo..com"));
        assertFalse(ValidacionCuenta.correoValido("usuario con espacio@example.com"));
        assertFalse(ValidacionCuenta.correoValido(null));
    }

    @Test public void aplicaLimitesPorCaracterYPermiteFrases() {
        assertEquals(R.string.cuenta_clave_requerida, ValidacionCuenta.errorClaveNueva("   "));
        assertEquals(R.string.cuenta_longitud_clave, ValidacionCuenta.errorClaveNueva(repetir("a", 11)));
        assertEquals(R.string.cuenta_longitud_clave, ValidacionCuenta.errorClaveNueva(repetir("💪", 11)));
        assertEquals(0, ValidacionCuenta.errorClaveNueva(repetir("💪", 12)));
        assertEquals(0, ValidacionCuenta.errorClaveNueva("tres palabras de prueba"));
        assertEquals(0, ValidacionCuenta.errorClaveNueva(repetir("x", 128)));
        assertEquals(R.string.cuenta_longitud_clave, ValidacionCuenta.errorClaveNueva(repetir("x", 129)));
    }

    @Test public void confirmaExactamenteYRechazaReutilizarLaClaveActual() {
        String nueva = " una frase larga ";
        assertEquals(0, ValidacionCuenta.errorConfirmacion(nueva, nueva));
        assertEquals(R.string.cuenta_claves_distintas, ValidacionCuenta.errorConfirmacion(nueva, nueva.trim()));
        assertEquals(R.string.cuenta_clave_repetida, ValidacionCuenta.errorCambio(nueva, nueva));
        assertEquals(0, ValidacionCuenta.errorCambio("antigua", nueva));
    }

    private String repetir(String texto, int veces) {
        return String.join("", java.util.Collections.nCopies(veces, texto));
    }
}
