package com.abencar.benimax;

import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.google.firebase.auth.FirebaseAuth;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MiProgresoActivity extends AppCompatActivity {
    private final SimpleDateFormat fecha = new SimpleDateFormat("dd/MM/yyyy · HH:mm:ss", Locale.ROOT);
    private CentroProgreso centro;
    private final List<RegistroPeso> visibles = new java.util.ArrayList<>();
    private HistorialPeso historial;
    private ListView lista;
    private View cabecera;
    private EditText peso;
    private Button guardar, reintentar, anteriores;
    private TextView aviso;
    private ArrayAdapter<RegistroPeso> filas;
    private final FirebaseAuth.AuthStateListener cambioSesion = auth -> comprobarSesion();

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        historial = new ViewModelProvider(this).get(HistorialPeso.class);
        if (!comprobarSesion()) return;
        Navegacion.mostrar(this, R.layout.activity_mi_progreso, 3);
        findViewById(R.id.volverProgreso).setOnClickListener(v -> finish());
        configurarLista();
        centro = new CentroProgreso(this, cabecera, estado == null ? 1 : estado.getInt("periodo", 1));
        peso = cabecera.findViewById(R.id.pesoCorporal);
        // El teclado es decimal, pero al pegar se valida el texto completo, incluido el signo.
        peso.setRawInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        guardar = cabecera.findViewById(R.id.registrarPeso);
        aviso = cabecera.findViewById(R.id.estadoPeso);
        reintentar = cabecera.findViewById(R.id.reintentarPeso);
        peso.setText(historial.borrador);
        guardar.setOnClickListener(v -> registrar());
        reintentar.setOnClickListener(v -> historial.actualizar());
        anteriores.setOnClickListener(v -> historial.cargar());
        historial.estado.observe(this, this::mostrarEstado);
        if (historial.estado.getValue() == null) historial.cargar();
    }

    private void configurarLista() {
        lista = findViewById(R.id.listaPesos);
        lista.setItemsCanFocus(true);
        cabecera = getLayoutInflater().inflate(R.layout.cabecera_progreso, lista, false);
        anteriores = (Button) getLayoutInflater().inflate(R.layout.pie_progreso, lista, false);
        lista.addHeaderView(cabecera, null, false);
        lista.addFooterView(anteriores, null, false);
        filas = new ArrayAdapter<RegistroPeso>(this, R.layout.item_peso, visibles) {
            @Override
            public View getView(int posicion, View fila, ViewGroup padre) {
                if (fila == null) fila = getLayoutInflater().inflate(R.layout.item_peso, padre, false);
                RegistroPeso registro = getItem(posicion);
                TextView dia = fila.findViewById(R.id.fechaMedicion);
                TextView valor = fila.findViewById(R.id.valorMedicion);
                int indice = historial.registros.indexOf(registro);
                String diferencia = indice >= 0 && indice + 1 < historial.registros.size()
                        ? "\n" + registro.diferencia(historial.registros.get(indice+1)) + " kg respecto a la anterior" : "";
                dia.setText(fecha.format(new Date(registro.fechaMillis))+diferencia);
                valor.setText(getString(R.string.peso_en_kg, RegistroPeso.kilos(registro.gramos)));
                return fila;
            }
        };
        lista.setAdapter(filas);
    }

    private void registrar() {
        if (!comprobarSesion() || !historial.puedeGuardar()) return;
        int gramos;
        try {
            gramos = RegistroPeso.leerGramos(peso.getText().toString());
        } catch (IllegalArgumentException error) {
            peso.setError(getString(R.string.peso_invalido));
            peso.requestFocus();
            return;
        }
        peso.setError(null);
        peso.clearFocus();
        InputMethodManager teclado = getSystemService(InputMethodManager.class);
        if (teclado != null) teclado.hideSoftInputFromWindow(peso.getWindowToken(), 0);
        historial.borrador = peso.getText().toString();
        historial.guardar(gramos);
    }

    private void mostrarEstado(HistorialPeso.Estado estado) {
        if (!comprobarSesion()) return;
        if (estado == HistorialPeso.Estado.SESION) {
            cerrar();
            return;
        }
        if (historial.guardado) {
            historial.guardado = false;
            peso.setText("");
            lista.setSelection(0);
            Toast.makeText(this, R.string.peso_guardado, Toast.LENGTH_SHORT).show();
        }

        boolean disponible = historial.puedeGuardar();
        guardar.setEnabled(disponible);
        guardar.setAlpha(disponible ? 1f : 0.45f);
        peso.setEnabled(disponible);
        boolean repetir = estado == HistorialPeso.Estado.ERROR_LECTURA
                || estado == HistorialPeso.Estado.SIN_PERMISO || estado == HistorialPeso.Estado.PENDIENTE;
        reintentar.setVisibility(repetir ? View.VISIBLE : View.GONE);
        if (repetir) lista.setSelection(0);
        anteriores.setVisibility(historial.hayMas ? View.VISIBLE : View.GONE);
        anteriores.setEnabled(disponible);
        anteriores.setText(estado == HistorialPeso.Estado.CARGANDO
                ? R.string.peso_cargando : R.string.peso_anteriores);

        int mensaje = 0;
        switch (estado) {
            case CARGANDO: mensaje = R.string.peso_cargando; break;
            case GUARDANDO: mensaje = R.string.peso_guardando; break;
            case SIN_PERMISO: mensaje = R.string.peso_sin_permiso; break;
            case ERROR_LECTURA: mensaje = R.string.peso_error_lectura; break;
            case ERROR_ENVIO: mensaje = R.string.peso_error_envio; break;
            case PENDIENTE: mensaje = R.string.peso_pendiente; break;
            case LISTO:
                if (historial.registros.isEmpty()) mensaje = R.string.peso_vacio;
                break;
        }
        if (mensaje != 0) aviso.setText(mensaje);
        aviso.setVisibility(mensaje == 0 ? View.GONE : View.VISIBLE);
        filtrarPeso();
    }

    @Override protected void onSaveInstanceState(Bundle estado) {
        if (centro != null) estado.putInt("periodo", centro.filtro());
        super.onSaveInstanceState(estado);
    }

    void filtrarPeso() {
        long desde = centro.desde();
        visibles.clear();
        for (RegistroPeso r : historial.registros) if (r.fechaMillis >= desde) visibles.add(r);
        boolean mas = historial.hayMas && visibles.size() == historial.registros.size();
        anteriores.setVisibility(mas ? View.VISIBLE : View.GONE);
        if (mas && historial.estado.getValue() == HistorialPeso.Estado.LISTO) historial.cargar();
        mostrarResumen(historial.registros);
        filas.notifyDataSetChanged();
    }

    private void mostrarResumen(List<RegistroPeso> registros) {
        int cantidad = registros.size();
        cabecera.findViewById(R.id.resumenPeso).setVisibility(cantidad > 0 ? View.VISIBLE : View.GONE);
        cabecera.findViewById(R.id.tituloHistorial).setVisibility(!visibles.isEmpty() ? View.VISIBLE : View.GONE);
        cabecera.findViewById(R.id.panelGrafica).setVisibility(visibles.size() > 1 ? View.VISIBLE : View.GONE);
        if (cantidad == 0) return;

        RegistroPeso ultimo = registros.get(0);
        TextView valor = cabecera.findViewById(R.id.ultimoPeso);
        TextView dia = cabecera.findViewById(R.id.fechaPeso);
        TextView cambio = cabecera.findViewById(R.id.diferenciaPeso);
        valor.setText(getString(R.string.peso_en_kg, RegistroPeso.kilos(ultimo.gramos)));
        dia.setText(fecha.format(new Date(ultimo.fechaMillis)));
        if (cantidad == 1) {
            cambio.setText(R.string.peso_falta_otro);
            return;
        }
        RegistroPeso anterior = registros.get(1);
        cambio.setText(ultimo.gramos == anterior.gramos ? getString(R.string.peso_sin_cambios)
                : getString(R.string.peso_diferencia, ultimo.diferencia(anterior)));
        int limite = visibles.size();
        TextView periodo = cabecera.findViewById(R.id.periodoGrafica);
        periodo.setText(getString(R.string.peso_periodo, limite));
        GraficaPeso grafica = cabecera.findViewById(R.id.graficaPeso);
        if (limite > 1) grafica.mostrar(visibles);
    }

    // Al cambiar de cuenta nunca se reutiliza el historial de la anterior.
    private boolean comprobarSesion() {
        if (historial.esTitular()) return true;
        cerrar();
        return false;
    }

    private void cerrar() {
        if (lista != null) lista.setVisibility(View.GONE);
        if (!isFinishing()) {
            Toast.makeText(this, R.string.peso_sesion, Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (comprobarSesion()) {
            FirebaseAuth.getInstance().addAuthStateListener(cambioSesion);
            historial.actualizar();
        }
    }

    @Override
    protected void onStop() {
        FirebaseAuth.getInstance().removeAuthStateListener(cambioSesion);
        if (peso != null && !historial.guardado) historial.borrador = peso.getText().toString();
        super.onStop();
    }
}