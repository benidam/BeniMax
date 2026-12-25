package com.abencar.benimax;

import org.junit.Test;

import java.util.Collections;

import static org.junit.Assert.*;

public class BorradoCuentaTest {
    @Test public void soloReconoceUnaConfirmacionExplicitaDelServidor() {
        assertTrue(BorradoCuenta.respuestaAceptada(Collections.singletonMap("aceptada", true)));
        assertFalse(BorradoCuenta.respuestaAceptada(Collections.singletonMap("aceptada", "true")));
        assertFalse(BorradoCuenta.respuestaAceptada(Collections.singletonMap("aceptada", false)));
        assertFalse(BorradoCuenta.respuestaAceptada(Collections.emptyMap()));
        assertFalse(BorradoCuenta.respuestaAceptada(null));
    }

    @Test public void noConfundeLasPreferenciasDeDosCuentasConUidsParecidos() {
        assertTrue(BorradoCuenta.clavePertenece("a/altura", "a"));
        assertTrue(BorradoCuenta.clavePertenece("a/nota/Sentadilla", "a"));
        assertFalse(BorradoCuenta.clavePertenece("ab/altura", "a"));
        assertFalse(BorradoCuenta.clavePertenece("preferencias", "a"));
    }

    @Test public void unaCuentaDistintaNoPuedeReautenticarElBorrado() {
        assertEquals(R.string.cuenta_borrado_misma_cuenta, ErroresCuenta.porCodigo(
                "ERROR_USER_MISMATCH", null, OperacionesCuenta.Accion.ELIMINAR));
    }
}
