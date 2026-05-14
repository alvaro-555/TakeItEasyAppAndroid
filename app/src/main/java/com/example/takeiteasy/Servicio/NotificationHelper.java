package com.example.takeiteasy.Servicio;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import com.example.takeiteasy.model.Actividad.Actividad;
import com.example.takeiteasy.model.Actividad.Parcial;
import com.example.takeiteasy.model.Actividad.Quiz;
import com.example.takeiteasy.model.Materia.Materia;
import com.example.takeiteasy.model.Persona.Estudiante;
import com.example.takeiteasy.Servicio.ListaEnlazada.Nodo;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class NotificationHelper {

    public static final String CHANNEL_ID   = "takeiteasy_entregas";
    public static final String CHANNEL_NAME = "Entregas próximas";
    public static final String CHANNEL_DESC = "Recordatorios de actividades con fecha próxima";

    private static final String PREFS_NOTIF = "notif_prefs";

    // Claves para los tres intervalos independientes
    public static final String KEY_INTERVALO_LEJANO  = "intervalo_lejano";   // días >= 2
    public static final String KEY_INTERVALO_MANANA  = "intervalo_manana";   // día = 1
    public static final String KEY_INTERVALO_HOY     = "intervalo_hoy";      // día = 0

    // Opciones para "días antes" (en minutos): cada 2h, 3h, 4h, 6h, 12h
    public static final int[]    INTERVALOS_LEJANO       = {120, 180, 240, 360, 720};
    public static final String[] INTERVALOS_LEJANO_LABEL = {"Cada 2 horas", "Cada 3 horas", "Cada 4 horas", "Cada 6 horas", "Cada 12 horas"};
    public static final int      LEJANO_DEFAULT          = 720; // 12h → 1 aviso diario

    // Opciones para "día anterior" (en minutos): 15, 30, 45, 60, 120
    public static final int[]    INTERVALOS_MANANA       = {15, 30, 45, 60, 120};
    public static final String[] INTERVALOS_MANANA_LABEL = {"Cada 15 min", "Cada 30 min", "Cada 45 min", "Cada hora", "Cada 2 horas"};
    public static final int      MANANA_DEFAULT          = 120;

    // Opciones para "mismo día" (en minutos): 15, 30, 45, 60, 120
    public static final int[]    INTERVALOS_HOY       = {15, 30, 45, 60, 120};
    public static final String[] INTERVALOS_HOY_LABEL = {"Cada 15 min", "Cada 30 min", "Cada 45 min", "Cada hora", "Cada 2 horas"};
    public static final int      HOY_DEFAULT          = 60;

    // Ventana horaria en que se generan notificaciones: 8AM – 10PM
    private static final int HORA_INICIO = 8;
    private static final int HORA_FIN    = 22;

    // Cada actividad ocupa un bloque de IDs para acomodar todas sus alarmas del día.
    // Con intervalo mínimo de 15 min en ventana de 14h → máx 56 alarmas/día.
    // Usamos bloque de 60 por seguridad.
    private static final int BLOQUE_IDS = 60;

    // ─── Persistencia ────────────────────────────────────────────────────────

    public static void guardarIntervalo(Context ctx, String clave, int minutos) {
        ctx.getSharedPreferences(PREFS_NOTIF, Context.MODE_PRIVATE)
                .edit().putInt(clave, minutos).apply();
    }

    public static int obtenerIntervalo(Context ctx, String clave, int defecto) {
        return ctx.getSharedPreferences(PREFS_NOTIF, Context.MODE_PRIVATE)
                .getInt(clave, defecto);
    }

    // ─── Canal ───────────────────────────────────────────────────────────────

    public static void crearCanal(Context ctx) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel canal = new NotificationChannel(
                    CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_HIGH);
            canal.setDescription(CHANNEL_DESC);
            canal.enableVibration(true);
            NotificationManager nm = ctx.getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(canal);
        }
    }

    // ─── Helpers ─────────────────────────────────────────────────────────────

    private static String primerNombre(Estudiante estudiante) {
        if (estudiante == null) return "Hey";
        String nombres = estudiante.getNombres();
        if (nombres == null || nombres.trim().isEmpty()) return "Hey";
        return nombres.trim().split("\\s+")[0];
    }

    private static String[] buildTexto(String nombre, String tipo, String materia, long diffDias) {
        String titulo, cuerpo;
        if (diffDias == 0) {
            titulo = "🚨 ¡" + nombre + ", es HOY!";
            cuerpo = "Tu " + tipo + " de " + materia + " vence hoy. ¡No lo dejes para después!";
        } else if (diffDias == 1) {
            titulo = "⚠️ " + nombre + ", ¡mañana es la entrega!";
            cuerpo = "Tu " + tipo + " de " + materia + " vence mañana. ¡Última oportunidad de revisar!";
        } else {
            titulo = "📅 " + nombre + ", entrega en " + diffDias + " días";
            cuerpo = "Recuerda tu " + tipo + " de " + materia + ". Te quedan " + diffDias + " días.";
        }
        return new String[]{titulo, cuerpo};
    }

    /**
     * Genera la lista de momentos (en millis) dentro de la ventana 8AM-10PM
     * del día indicado, separados por intervaloMinutos.
     * Omite los que ya pasaron.
     */
    private static List<Long> generarMomentos(Date fechaDia, int intervaloMinutos) {
        List<Long> momentos = new ArrayList<>();
        long ahora = System.currentTimeMillis();

        Calendar cur = Calendar.getInstance();
        cur.setTime(fechaDia);
        cur.set(Calendar.HOUR_OF_DAY, HORA_INICIO);
        cur.set(Calendar.MINUTE, 0);
        cur.set(Calendar.SECOND, 0);
        cur.set(Calendar.MILLISECOND, 0);

        Calendar fin = Calendar.getInstance();
        fin.setTime(fechaDia);
        fin.set(Calendar.HOUR_OF_DAY, HORA_FIN);
        fin.set(Calendar.MINUTE, 0);
        fin.set(Calendar.SECOND, 0);
        fin.set(Calendar.MILLISECOND, 0);

        while (!cur.after(fin)) {
            if (cur.getTimeInMillis() > ahora) {
                momentos.add(cur.getTimeInMillis());
            }
            cur.add(Calendar.MINUTE, intervaloMinutos);
        }
        return momentos;
    }

    private static void programarAlarma(Context ctx, AlarmManager am,
                                         int notifId, long triggerMs,
                                         String titulo, String cuerpo) {
        Intent intent = new Intent(ctx, NotificationReceiver.class);
        intent.putExtra("titulo", titulo);
        intent.putExtra("cuerpo", cuerpo);
        intent.putExtra("notif_id", notifId);

        PendingIntent pi = PendingIntent.getBroadcast(
                ctx, notifId, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && am.canScheduleExactAlarms()) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi);
        } else {
            am.set(AlarmManager.RTC_WAKEUP, triggerMs, pi);
        }
    }

    private static void cancelarBloque(Context ctx, AlarmManager am, int baseId, int cantidad) {
        for (int i = 0; i < cantidad; i++) {
            Intent intent = new Intent(ctx, NotificationReceiver.class);
            PendingIntent pi = PendingIntent.getBroadcast(
                    ctx, baseId + i, intent,
                    PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
            if (pi != null) am.cancel(pi);
        }
    }

    // ─── Programación principal ───────────────────────────────────────────────

    public static void programarAlarmas(Context ctx, Estudiante estudiante) {
        if (estudiante == null || estudiante.getMateriasCursando() == null) return;
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;

        int intervaloLejano = obtenerIntervalo(ctx, KEY_INTERVALO_LEJANO, LEJANO_DEFAULT);
        int intervaloManana = obtenerIntervalo(ctx, KEY_INTERVALO_MANANA, MANANA_DEFAULT);
        int intervaloHoy    = obtenerIntervalo(ctx, KEY_INTERVALO_HOY,    HOY_DEFAULT);

        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
        Calendar hoy = Calendar.getInstance();
        hoy.set(Calendar.HOUR_OF_DAY, 0);
        hoy.set(Calendar.MINUTE, 0);
        hoy.set(Calendar.SECOND, 0);
        hoy.set(Calendar.MILLISECOND, 0);

        int actividadIdx = 0;
        Nodo<Materia> nM = estudiante.getMateriasCursando().getCabeza();
        while (nM != null) {
            Materia m = nM.getDato();
            if (m.getActividades() != null) {
                Nodo<Actividad> nA = m.getActividades().getCabeza();
                while (nA != null) {
                    Actividad a  = nA.getDato();
                    int baseId   = 1000 + actividadIdx * BLOQUE_IDS;

                    if ("C".equals(a.getEstado())) {
                        cancelarBloque(ctx, am, baseId, BLOQUE_IDS);
                        actividadIdx++;
                        nA = nA.getSiguiente();
                        continue;
                    }

                    try {
                        Date fechaAct = sdf.parse(a.getFechaEntrega());
                        if (fechaAct == null) { actividadIdx++; nA = nA.getSiguiente(); continue; }

                        Calendar calAct = Calendar.getInstance();
                        calAct.setTime(fechaAct);
                        calAct.set(Calendar.HOUR_OF_DAY, 0);
                        calAct.set(Calendar.MINUTE, 0);
                        calAct.set(Calendar.SECOND, 0);
                        calAct.set(Calendar.MILLISECOND, 0);

                        long diffDias = (calAct.getTimeInMillis() - hoy.getTimeInMillis())
                                        / (1000L * 60 * 60 * 24);

                        if (diffDias < 0) { actividadIdx++; nA = nA.getSiguiente(); continue; }

                        String tipo    = (a instanceof Parcial) ? "parcial" :
                                         (a instanceof Quiz)    ? "quiz"    : "taller";
                        String nombre  = primerNombre(estudiante);
                        String[] texto = buildTexto(nombre, tipo, m.getNombre(), diffDias);

                        int intervalo;
                        if      (diffDias == 0) intervalo = intervaloHoy;
                        else if (diffDias == 1) intervalo = intervaloManana;
                        else                    intervalo = intervaloLejano;

                        List<Long> momentos = generarMomentos(fechaAct, intervalo);

                        // Cancelar alarmas sobrantes del bloque anterior
                        cancelarBloque(ctx, am, baseId, BLOQUE_IDS);

                        // Programar las nuevas (hasta BLOQUE_IDS)
                        int slot = 0;
                        for (Long ms : momentos) {
                            if (slot >= BLOQUE_IDS) break;
                            programarAlarma(ctx, am, baseId + slot, ms, texto[0], texto[1]);
                            slot++;
                        }

                    } catch (Exception ignored) {}

                    actividadIdx++;
                    nA = nA.getSiguiente();
                }
            }
            nM = nM.getSiguiente();
        }
    }

    // ─── Notificación de prueba ───────────────────────────────────────────────

    public static void dispararNotificacionPrueba(Context ctx, Estudiante estudiante) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;

        int testId = 9999;
        String nombre = primerNombre(estudiante);

        Intent intent = new Intent(ctx, NotificationReceiver.class);
        intent.putExtra("titulo", "🔔 " + nombre + ", esto es una prueba");
        intent.putExtra("cuerpo", "Así te avisaremos cuando tengas una entrega próxima. ¡Todo listo! ✅");
        intent.putExtra("notif_id", testId);

        PendingIntent pi = PendingIntent.getBroadcast(
                ctx, testId, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        long triggerMs = System.currentTimeMillis() + 2000;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && am.canScheduleExactAlarms()) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi);
        } else {
            am.set(AlarmManager.RTC_WAKEUP, triggerMs, pi);
        }
    }
}
