package com.abencar.benimax;

import android.text.InputType;
import android.os.SystemClock;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import androidx.appcompat.app.AlertDialog;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class DialogoPesoTest {
    @Test
    public void tecladoVisibleSinDesplazarPantalla() {
        AtomicReference<AlertDialog> dialogo = new AtomicReference<>();
        AtomicInteger altoInicial = new AtomicInteger();
        AtomicInteger posicionInicial = new AtomicInteger();
        AtomicBoolean tecladoVisible = new AtomicBoolean(false);
        try (ActivityScenario<LoginActivity> escenario = ActivityScenario.launch(LoginActivity.class)) {
            escenario.onActivity(pantalla -> {
                pantalla.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING);
                // Mismo contenedor de navegación que Mi Progreso, sin consultar Firebase.
                Navegacion.mostrar(pantalla, R.layout.activity_mi_progreso, 3);
            });
            SystemClock.sleep(500);
            escenario.onActivity(pantalla -> {
                View fondo = pantalla.findViewById(R.id.contenidoSeccion);
                altoInicial.set(fondo.getHeight());
                int[] posicion = new int[2];
                fondo.getLocationOnScreen(posicion);
                posicionInicial.set(posicion[1]);
                dialogo.set(DialogoPeso.mostrar(pantalla, "", s -> {}, valor -> true));
            });
            for (int i = 0; i < 40 && !tecladoVisible.get(); i++) {
                SystemClock.sleep(250);
                escenario.onActivity(pantalla -> {
                    EditText entrada = dialogo.get().findViewById(R.id.pesoCorporal);
                    WindowInsetsCompat insets = ViewCompat.getRootWindowInsets(entrada);
                    tecladoVisible.set(insets != null && insets.isVisible(WindowInsetsCompat.Type.ime()));
                });
            }
            assertTrue("El teclado debe estar visible", tecladoVisible.get());
            escenario.onActivity(pantalla -> {
                View fondo = pantalla.findViewById(R.id.contenidoSeccion);
                int[] posicion = new int[2];
                fondo.getLocationOnScreen(posicion);
                assertEquals(altoInicial.get(), fondo.getHeight());
                assertEquals(posicionInicial.get(), posicion[1]);
                dialogo.get().dismiss();
            });
        }
    }

    @Test
    public void tecladoDecimalYValidacionSinEscrituras() {
        // La prueba abre el mismo formulario de Progreso, con un guardado simulado.
        // Se ejecuta en una instalación de prueba sin una sesión iniciada.
        AtomicInteger gramos = new AtomicInteger(0);
        try (ActivityScenario<LoginActivity> escenario = ActivityScenario.launch(LoginActivity.class)) {
            escenario.onActivity(pantalla -> {
                AlertDialog dialogo = DialogoPeso.mostrar(pantalla, "", s -> {}, valor -> {
                    gramos.set(valor);
                    return true;
                });
                EditText entrada = dialogo.findViewById(R.id.pesoCorporal);
                assertNotNull(entrada);
                EditorInfo info = new EditorInfo();
                assertNotNull(entrada.onCreateInputConnection(info));
                assertEquals(InputType.TYPE_CLASS_NUMBER, info.inputType & InputType.TYPE_MASK_CLASS);
                assertTrue((info.inputType & InputType.TYPE_NUMBER_FLAG_DECIMAL) != 0);

                entrada.setText("-72,5");
                dialogo.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
                assertTrue(dialogo.isShowing());
                assertEquals(0, gramos.get());

                entrada.setText("72,5");
                dialogo.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
                assertEquals(72500, gramos.get());
                assertFalse(dialogo.isShowing());

                AlertDialog otro = DialogoPeso.mostrar(pantalla, "", s -> {}, valor -> {
                    gramos.set(valor);
                    return true;
                });
                EditText punto = otro.findViewById(R.id.pesoCorporal);
                assertNotNull(punto);
                punto.setText("73.25");
                otro.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
                assertEquals(73250, gramos.get());
                assertFalse(otro.isShowing());
            });
        }
    }
}
