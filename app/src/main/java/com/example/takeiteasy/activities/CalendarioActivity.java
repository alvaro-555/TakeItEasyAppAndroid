package com.example.takeiteasy.activities;

import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.*;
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

public class CalendarioActivity extends AppCompatActivity {
    private GridLayout gridCalendar;
    private TextView tvMonthYear, tvSelectedDay;
    private LinearLayout containerEventos;
    private DataManager dataManager;
    private Estudiante estudiante;
    private Calendar currentCal = Calendar.getInstance();
    private int selectedDay = -1;

    private static final String[] MESES = {"Enero","Febrero","Marzo","Abril","Mayo","Junio",
            "Julio","Agosto","Septiembre","Octubre","Noviembre","Diciembre"};

    // Estado de un evento en una fecha
    private static final int ESTADO_PENDIENTE   = 1; // al menos una pendiente
    private static final int ESTADO_ENTREGADA   = 2; // todas entregadas/calificadas pero sin nota
    private static final int ESTADO_CALIFICADA  = 3; // todas con calificación

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_calendario);
        StatusBarUtils.applyStatusBarPadding(this, findViewById(R.id.headerBar));

        dataManager = new DataManager(this);
        gridCalendar = findViewById(R.id.gridCalendar);
        tvMonthYear = findViewById(R.id.tvMonthYear);
        tvSelectedDay = findViewById(R.id.tvSelectedDay);
        containerEventos = findViewById(R.id.containerEventos);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnPrevMonth).setOnClickListener(v -> {
            currentCal.add(Calendar.MONTH, -1);
            renderCalendar();
        });
        findViewById(R.id.btnNextMonth).setOnClickListener(v -> {
            currentCal.add(Calendar.MONTH, 1);
            renderCalendar();
        });

        Usuario u = dataManager.getLoggedUsuario();
        if (u == null) { finish(); return; }
        estudiante = (Estudiante) u.getPersona();

        selectedDay = Calendar.getInstance().get(Calendar.DAY_OF_MONTH);
        renderCalendar();
    }

    /**
     * Construye un mapa fecha -> lista de textos descriptivos con estado.
     * Cada entrada es un String[]{texto, estado} donde estado es "P", "E" o "C+nota"
     */
    private Map<String, List<String[]>> buildEventMap() {
        Map<String, List<String[]>> map = new HashMap<>();
        if (estudiante == null || estudiante.getMateriasCursando() == null) return map;
        Nodo<Materia> nM = estudiante.getMateriasCursando().getCabeza();
        while (nM != null) {
            Materia m = nM.getDato();
            if (m.getActividades() != null) {
                Nodo<Actividad> nA = m.getActividades().getCabeza();
                while (nA != null) {
                    Actividad a = nA.getDato();
                    String fecha = a.getFechaEntrega();
                    if (fecha != null && !fecha.isEmpty()) {
                        if (!map.containsKey(fecha)) map.put(fecha, new ArrayList<>());
                        String tipo = (a instanceof Parcial) ? "📝 Parcial" :
                                (a instanceof Quiz) ? "✏️ Quiz" : "📋 Taller";
                        String estado = a.getEstado(); // "P" o "C"
                        double nota = a.getCalificacion();

                        String etiqueta;
                        if ("C".equals(estado) && nota > 0) {
                            etiqueta = "CAL"; // calificada con nota
                        } else if ("C".equals(estado)) {
                            etiqueta = "ENT"; // entregada, sin nota
                        } else {
                            etiqueta = "PEN"; // pendiente
                        }

                        String texto = tipo + " · " + m.getNombre();
                        if ("CAL".equals(etiqueta)) {
                            String notaStr = nota == (int) nota
                                    ? String.valueOf((int) nota)
                                    : String.valueOf(nota);
                            texto += "  ⭐ " + notaStr + "/5.0";
                        }
                        map.get(fecha).add(new String[]{texto, etiqueta});
                    }
                    nA = nA.getSiguiente();
                }
            }
            nM = nM.getSiguiente();
        }
        return map;
    }

    /**
     * Determina el estado general de una fecha (para el color del punto en el calendario).
     * Si hay al menos una pendiente → PENDIENTE (naranja)
     * Si todas están calificadas con nota → CALIFICADA (verde)
     * Si todas entregadas pero sin nota → ENTREGADA (azul)
     */
    private int estadoFecha(List<String[]> eventos) {
        boolean hayPendiente = false;
        boolean hayEntregada = false;
        boolean todasCalificadas = true;
        for (String[] e : eventos) {
            if ("PEN".equals(e[1])) { hayPendiente = true; todasCalificadas = false; }
            else if ("ENT".equals(e[1])) { hayEntregada = true; todasCalificadas = false; }
            // "CAL" → contribuye a todasCalificadas
        }
        if (hayPendiente) return ESTADO_PENDIENTE;
        if (todasCalificadas && !hayEntregada) return ESTADO_CALIFICADA;
        return ESTADO_ENTREGADA;
    }

    private void renderCalendar() {
        int year = currentCal.get(Calendar.YEAR);
        int month = currentCal.get(Calendar.MONTH);
        tvMonthYear.setText(MESES[month] + " " + year);
        gridCalendar.removeAllViews();

        Map<String, List<String[]>> eventMap = buildEventMap();

        Calendar cal = Calendar.getInstance();
        cal.set(year, month, 1);
        int firstDow = cal.get(Calendar.DAY_OF_WEEK) - 1;
        int daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH);

        int todayYear = Calendar.getInstance().get(Calendar.YEAR);
        int todayMonth = Calendar.getInstance().get(Calendar.MONTH);
        int todayDay = Calendar.getInstance().get(Calendar.DAY_OF_MONTH);

        for (int i = 0; i < firstDow; i++) {
            TextView empty = new TextView(this);
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = 0;
            lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            lp.rowSpec = GridLayout.spec(GridLayout.UNDEFINED);
            lp.setMargins(2, 2, 2, 2);
            empty.setLayoutParams(lp);
            gridCalendar.addView(empty);
        }

        for (int day = 1; day <= daysInMonth; day++) {
            final int d = day;
            boolean isToday = (year == todayYear && month == todayMonth && day == todayDay);
            boolean isSelected = (day == selectedDay);
            String dateKey = String.format("%02d/%02d/%04d", day, month + 1, year);
            List<String[]> eventos = eventMap.get(dateKey);
            boolean hasEvent = eventos != null && !eventos.isEmpty();

            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER);
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = 0;
            lp.height = dpToPx(52);
            lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            lp.rowSpec = GridLayout.spec(GridLayout.UNDEFINED);
            lp.setMargins(2, 2, 2, 2);
            cell.setLayoutParams(lp);

            TextView tvDay = new TextView(this);
            tvDay.setText(String.valueOf(day));
            tvDay.setGravity(Gravity.CENTER);
            tvDay.setTextSize(14);

            if (isSelected || isToday) {
                cell.setBackgroundResource(R.drawable.cal_day_selected);
                tvDay.setTextColor(Color.WHITE);
                tvDay.setTypeface(null, Typeface.BOLD);
            } else {
                tvDay.setTextColor(Color.WHITE);
            }

            cell.addView(tvDay);

            if (hasEvent) {
                int estado = estadoFecha(eventos);
                // Mostrar hasta 3 puntitos (uno por evento, con color según estado individual)
                LinearLayout dotsRow = new LinearLayout(this);
                dotsRow.setOrientation(LinearLayout.HORIZONTAL);
                dotsRow.setGravity(Gravity.CENTER_HORIZONTAL);
                LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT);
                rowLp.topMargin = dpToPx(2);
                dotsRow.setLayoutParams(rowLp);

                int shown = Math.min(eventos.size(), 3);
                for (int i = 0; i < shown; i++) {
                    String[] ev = eventos.get(i);
                    View dot = new View(this);
                    int dotColor;
                    if ("PEN".equals(ev[1])) {
                        dotColor = 0xFFFF9800; // naranja = pendiente
                    } else if ("CAL".equals(ev[1])) {
                        dotColor = 0xFF4CAF50; // verde = calificada
                    } else {
                        dotColor = 0xFF00BCD4; // azul = entregada sin nota
                    }
                    dot.setBackgroundColor(dotColor);
                    LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dpToPx(6), dpToPx(6));
                    dlp.setMargins(dpToPx(2), 0, dpToPx(2), 0);
                    dot.setLayoutParams(dlp);
                    // Esquinas redondeadas via clip sencillo
                    dot.post(() -> {
                        dot.setPivotX(dot.getWidth() / 2f);
                        dot.setPivotY(dot.getHeight() / 2f);
                    });
                    dotsRow.addView(dot);
                }
                cell.addView(dotsRow);
            }

            cell.setOnClickListener(v -> {
                selectedDay = d;
                renderCalendar();
                showEventsForDay(dateKey, eventMap);
            });

            gridCalendar.addView(cell);
        }

        if (selectedDay > 0) {
            String selKey = String.format("%02d/%02d/%04d", selectedDay, month + 1, year);
            showEventsForDay(selKey, eventMap);
        }
    }

    private void showEventsForDay(String dateKey, Map<String, List<String[]>> eventMap) {
        containerEventos.removeAllViews();
        tvSelectedDay.setText("Eventos: " + dateKey);

        List<String[]> events = eventMap.get(dateKey);
        if (events == null || events.isEmpty()) {
            TextView tv = new TextView(this);
            tv.setText("Sin eventos este día");
            tv.setTextColor(0xFFAAAAAA);
            tv.setTextSize(14);
            containerEventos.addView(tv);
            return;
        }

        // Leyenda de colores (solo si hay eventos)
        addLegend();

        for (String[] ev : events) {
            View item = getLayoutInflater().inflate(R.layout.item_recordatorio, containerEventos, false);

            String etiqueta = ev[1];
            String icono;
            int badgeColor;
            String badgeText;
            if ("PEN".equals(etiqueta)) {
                icono = "📌";
                badgeColor = 0xFFFF9800;
                badgeText = "Pendiente";
            } else if ("CAL".equals(etiqueta)) {
                icono = "✅";
                badgeColor = 0xFF4CAF50;
                badgeText = "Calificada";
            } else {
                icono = "📬";
                badgeColor = 0xFF00BCD4;
                badgeText = "Entregada";
            }

            ((TextView) item.findViewById(R.id.tvIcono)).setText(icono);
            ((TextView) item.findViewById(R.id.tvRecordatorioTexto)).setText(ev[0]);

            // Agregar badge de estado debajo del texto
            TextView badge = new TextView(this);
            badge.setText(badgeText);
            badge.setTextColor(Color.WHITE);
            badge.setTextSize(10);
            badge.setBackgroundColor(badgeColor);
            badge.setPadding(dpToPx(6), dpToPx(2), dpToPx(6), dpToPx(2));
            badge.setTypeface(null, Typeface.BOLD);

            // Insertar badge en el item (asumiendo que item es LinearLayout)
            if (item instanceof LinearLayout) {
                ((LinearLayout) item).addView(badge);
            }

            containerEventos.addView(item);
        }
    }

    private void addLegend() {
        LinearLayout legend = new LinearLayout(this);
        legend.setOrientation(LinearLayout.HORIZONTAL);
        legend.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        llp.setMargins(0, 0, 0, dpToPx(8));
        legend.setLayoutParams(llp);
        legend.setPadding(dpToPx(4), dpToPx(4), dpToPx(4), dpToPx(4));

        legend.addView(makeLegendItem(0xFFFF9800, "Pendiente"));
        legend.addView(makeLegendItem(0xFF00BCD4, "Entregada"));
        legend.addView(makeLegendItem(0xFF4CAF50, "Calificada"));

        containerEventos.addView(legend);
    }

    private LinearLayout makeLegendItem(int color, String label) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(dpToPx(4), 0, dpToPx(4), 0);
        row.setLayoutParams(lp);

        View dot = new View(this);
        dot.setBackgroundColor(color);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dpToPx(10), dpToPx(10));
        dlp.setMargins(0, 0, dpToPx(4), 0);
        dot.setLayoutParams(dlp);

        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(0xFFCCCCCC);
        tv.setTextSize(11);

        row.addView(dot);
        row.addView(tv);
        return row;
    }

    private int dpToPx(int dp) {
        return (int) (dp * getResources().getDisplayMetrics().density);
    }
}
