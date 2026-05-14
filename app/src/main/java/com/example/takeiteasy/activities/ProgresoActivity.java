package com.example.takeiteasy.activities;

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

public class ProgresoActivity extends AppCompatActivity {
    private TextView tvTotal, tvComp, tvPend, tvAtras, tvPct;
    private ProgressBar progressGeneral;
    private LinearLayout containerMateriaProgreso;
    private DataManager dataManager;
    private Estudiante estudiante;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_progreso);
        StatusBarUtils.applyStatusBarPadding(this, findViewById(R.id.headerBar));

        dataManager = new DataManager(this);
        tvTotal = findViewById(R.id.tvTotalActividades);
        tvComp = findViewById(R.id.tvCompletadas);
        tvPend = findViewById(R.id.tvPendientes);
        tvAtras = findViewById(R.id.tvAtrasadas);
        tvPct = findViewById(R.id.tvPorcentaje);
        progressGeneral = findViewById(R.id.progressGeneral);
        containerMateriaProgreso = findViewById(R.id.containerMateriaProgreso);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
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

        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
        String hoy = sdf.format(new Date());

        int total = 0, comp = 0, pend = 0, atras = 0;
        double sumaNotasGlobal = 0; int contNotasGlobal = 0;
        containerMateriaProgreso.removeAllViews();

        if (estudiante.getMateriasCursando() != null) {
            Nodo<Materia> nM = estudiante.getMateriasCursando().getCabeza();
            while (nM != null) {
                Materia m = nM.getDato();
                int mTotal = 0, mComp = 0;
                double sumaNota = 0; int contNota = 0;

                if (m.getActividades() != null) {
                    Nodo<Actividad> nA = m.getActividades().getCabeza();
                    while (nA != null) {
                        Actividad a = nA.getDato();
                        total++; mTotal++;
                        if ("C".equals(a.getEstado())) {
                            comp++; mComp++;
                        } else if (isAtrasada(a.getFechaEntrega(), hoy)) {
                            atras++;
                        } else {
                            pend++;
                        }
                        if (a.getCalificacion() > 0) {
                            sumaNota += a.getCalificacion();
                            contNota++;
                            sumaNotasGlobal += a.getCalificacion();
                            contNotasGlobal++;
                        }
                        nA = nA.getSiguiente();
                    }
                }

                // Per-materia card
                View card = getLayoutInflater().inflate(R.layout.item_materia_progreso, containerMateriaProgreso, false);
                ((TextView) card.findViewById(R.id.tvMateriaProgressNombre)).setText(m.getNombre());
                ProgressBar pb = card.findViewById(R.id.progressMateria);
                int pct = mTotal == 0 ? 0 : (mComp * 100) / mTotal;
                pb.setProgress(pct);

                String resumen = mComp + " / " + mTotal + " entregas (" + pct + "%)";
                if (contNota > 0) {
                    double prom = sumaNota / contNota;
                    resumen += "  ·  Promedio: " + String.format("%.1f", prom);
                }
                ((TextView) card.findViewById(R.id.tvMateriaProgressPct)).setText(resumen);

                // Agregar detalle de notas de esta materia
                if (m.getActividades() != null) {
                    LinearLayout detalle = card.findViewById(R.id.containerDetalleNotas);
                    if (detalle != null) {
                        Nodo<Actividad> nA = m.getActividades().getCabeza();
                        while (nA != null) {
                            Actividad a = nA.getDato();
                            if (a.getCalificacion() > 0 || "C".equals(a.getEstado())) {
                                TextView tvRow = new TextView(this);
                                String tipo = (a instanceof Parcial) ? "Parcial" :
                                              (a instanceof Quiz)    ? "Quiz"    : "Taller";
                                String notaStr = a.getCalificacion() > 0
                                        ? String.format("%.1f", a.getCalificacion())
                                        : "—";
                                String aprobado = a.getCalificacion() > 0
                                        ? (a.getCalificacion() >= 3.0 ? " ✅" : " ❌")
                                        : "";
                                tvRow.setText("  " + tipo + " · " + a.getFechaEntrega() + "  →  " + notaStr + aprobado);
                                tvRow.setTextColor(a.getCalificacion() >= 3.0 ? 0xFF4CAF50 : a.getCalificacion() > 0 ? 0xFFF44336 : 0xFFAAAAAA);
                                tvRow.setTextSize(12);
                                tvRow.setPadding(0, 3, 0, 3);
                                detalle.addView(tvRow);
                            }
                            nA = nA.getSiguiente();
                        }
                    }
                }

                containerMateriaProgreso.addView(card);
                nM = nM.getSiguiente();
            }
        }

        tvTotal.setText(String.valueOf(total));
        tvComp.setText(String.valueOf(comp));
        tvPend.setText(String.valueOf(pend));
        tvAtras.setText(String.valueOf(atras));
        int genPct = total == 0 ? 0 : (comp * 100) / total;
        progressGeneral.setProgress(genPct);

        // Promedio global
        if (contNotasGlobal > 0) {
            double promGlobal = sumaNotasGlobal / contNotasGlobal;
            tvPct.setText(genPct + "% completado  ·  Promedio: " + String.format("%.2f", promGlobal));
            tvPct.setTextColor(promGlobal >= 3.0 ? 0xFF4CAF50 : 0xFFF44336);
        } else {
            tvPct.setText(genPct + "% completado");
            tvPct.setTextColor(0xFF4CAF50);
        }
    }

    private boolean isAtrasada(String fechaStr, String hoy) {
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
            Date fa = sdf.parse(fechaStr);
            Date hd = sdf.parse(hoy);
            return fa != null && fa.before(hd);
        } catch (Exception e) { return false; }
    }
}
