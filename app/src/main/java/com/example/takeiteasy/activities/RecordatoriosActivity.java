package com.example.takeiteasy.activities;

import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import com.example.takeiteasy.R;
import com.example.takeiteasy.model.Actividad.*;
import com.example.takeiteasy.model.InicioSesion.Usuario;
import com.example.takeiteasy.model.Materia.Materia;
import com.example.takeiteasy.model.Persona.Estudiante;
import com.example.takeiteasy.Servicio.ListaEnlazada.*;
import com.example.takeiteasy.storage.DataManager;
import com.example.takeiteasy.Servicio.StatusBarUtils;
import java.text.SimpleDateFormat;
import java.util.*;

public class RecordatoriosActivity extends AppCompatActivity {
    private LinearLayout containerRecordatorios, containerSeguimiento;
    private DataManager dataManager;
    private Estudiante estudiante;
    private String filtroActual = "todos";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_recordatorios);
        StatusBarUtils.applyStatusBarPadding(this, findViewById(R.id.headerBar));

        dataManager = new DataManager(this);
        containerRecordatorios = findViewById(R.id.containerRecordatorios);
        containerSeguimiento = findViewById(R.id.containerSeguimiento);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnCompletadas).setOnClickListener(v -> { filtroActual = "C"; loadSeguimiento(); });
        findViewById(R.id.btnPendientes).setOnClickListener(v -> { filtroActual = "P"; loadSeguimiento(); });
        findViewById(R.id.btnAtrasadas).setOnClickListener(v -> { filtroActual = "A"; loadSeguimiento(); });
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadData();
    }

    private void loadData() {
        Usuario u = dataManager.getLoggedUsuario();
        if (u == null) { finish(); return; }
        estudiante = (Estudiante) u.getPersona();
        loadRecordatorios();
        loadSeguimiento();
    }

    private void loadRecordatorios() {
        containerRecordatorios.removeAllViews();
        TextView header = new TextView(this);
        header.setText("🔔 Recordatorios");
        header.setTextColor(Color.WHITE);
        header.setTextSize(20);
        header.setTypeface(null, android.graphics.Typeface.BOLD);
        header.setPadding(0, 0, 0, 12);
        containerRecordatorios.addView(header);

        // Find activities due today or tomorrow
        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
        Calendar cal = Calendar.getInstance();
        String hoy = sdf.format(cal.getTime());
        cal.add(Calendar.DAY_OF_MONTH, 1);
        String manana = sdf.format(cal.getTime());

        boolean found = false;
        if (estudiante.getMateriasCursando() != null) {
            Nodo<Materia> nM = estudiante.getMateriasCursando().getCabeza();
            while (nM != null) {
                Materia m = nM.getDato();
                if (m.getActividades() != null) {
                    Nodo<Actividad> nA = m.getActividades().getCabeza();
                    while (nA != null) {
                        Actividad a = nA.getDato();
                        if (!"C".equals(a.getEstado())) {
                            String fecha = a.getFechaEntrega();
                            String tipo = (a instanceof Parcial) ? "Parcial" : (a instanceof Quiz) ? "Quiz" : "Taller";
                            String label = null;
                            if (hoy.equals(fecha)) label = "⚠️ " + tipo + " HOY - " + m.getNombre();
                            else if (manana.equals(fecha)) label = "⚠️ " + tipo + " mañana - " + m.getNombre();
                            if (label != null) {
                                addRecordatorioItem(label);
                                found = true;
                            }
                        }
                        nA = nA.getSiguiente();
                    }
                }
                nM = nM.getSiguiente();
            }
        }

        if (!found) {
            TextView tv = new TextView(this);
            tv.setText("Sin recordatorios urgentes 🎉");
            tv.setTextColor(0xFF4CAF50);
            tv.setTextSize(14);
            containerRecordatorios.addView(tv);
        }
    }

    private void addRecordatorioItem(String texto) {
        View item = getLayoutInflater().inflate(R.layout.item_recordatorio, containerRecordatorios, false);
        ((TextView) item.findViewById(R.id.tvIcono)).setText("⚠️");
        ((TextView) item.findViewById(R.id.tvRecordatorioTexto)).setText(
                texto.replace("⚠️ ", ""));
        containerRecordatorios.addView(item);
    }

    private void loadSeguimiento() {
        containerSeguimiento.removeAllViews();
        if (estudiante == null || estudiante.getMateriasCursando() == null) return;

        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
        String hoy = sdf.format(new Date());

        Nodo<Materia> nM = estudiante.getMateriasCursando().getCabeza();
        while (nM != null) {
            Materia m = nM.getDato();
            if (m.getActividades() != null) {
                Nodo<Actividad> nA = m.getActividades().getCabeza();
                while (nA != null) {
                    Actividad a = nA.getDato();
                    String estado = a.getEstado();
                    boolean esAtrasada = !"C".equals(estado) && isAtrasada(a.getFechaEntrega(), hoy);
                    if (esAtrasada && !"C".equals(estado)) estado = "A";

                    boolean mostrar = filtroActual.equals(estado) ||
                            (filtroActual.equals("todos"));

                    if (mostrar) {
                        View item = getLayoutInflater().inflate(R.layout.item_recordatorio, containerSeguimiento, false);
                        String tipo = (a instanceof Parcial) ? "Parcial" : (a instanceof Quiz) ? "Quiz" : "Taller";
                        String desc = (a instanceof Taller && ((Taller)a).getDescripcion() != null && !((Taller)a).getDescripcion().isEmpty())
                                ? ((Taller)a).getDescripcion() : tipo;
                        String icon = "C".equals(estado) ? "✅" : "A".equals(estado) ? "❌" : "⏳";
                        ((TextView) item.findViewById(R.id.tvIcono)).setText(icon);
                        ((TextView) item.findViewById(R.id.tvRecordatorioTexto)).setText(
                                desc + " · " + m.getNombre() + " (" + a.getFechaEntrega() + ")");
                        containerSeguimiento.addView(item);
                    }
                    nA = nA.getSiguiente();
                }
            }
            nM = nM.getSiguiente();
        }

        if (containerSeguimiento.getChildCount() == 0) {
            TextView tv = new TextView(this);
            tv.setText("Sin actividades en esta categoría");
            tv.setTextColor(0xFFAAAAAA);
            tv.setTextSize(14);
            containerSeguimiento.addView(tv);
        }
    }

    private boolean isAtrasada(String fechaStr, String hoy) {
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
            Date fechaAct = sdf.parse(fechaStr);
            Date hoyDate = sdf.parse(hoy);
            return fechaAct != null && fechaAct.before(hoyDate);
        } catch (Exception e) { return false; }
    }
}
