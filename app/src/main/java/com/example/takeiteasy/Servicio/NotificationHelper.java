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
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public class NotificationHelper {

    public static final String CHANNEL_ID   = "takeiteasy_entregas";
    public static final String CHANNEL_NAME = "Entregas próximas";
    public static final String CHANNEL_DESC = "Recordatorios de actividades con fecha próxima";

    private static final String PREFS_NOTIF  = "notif_prefs";
    private static final String KEY_INTERVAL = "intervalo_minutos";

    public static final int[] INTERVALOS       = {15, 30, 60, 120};
    public static final String[] INTERVALOS_LABEL = {"15 min", "30 min", "1 hora", "2 horas"};
    public static final int INTERVALO_DEFAULT  = 30;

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

    public static void guardarIntervalo(Context ctx, int minutos) {
        ctx.getSharedPreferences(PREFS_NOTIF, Context.MODE_PRIVATE)
                .edit().putInt(KEY_INTERVAL, minutos).apply();
    }

    public static int obtenerIntervalo(Context ctx) {
        return ctx.getSharedPreferences(PREFS_NOTIF, Context.MODE_PRIVATE)
                .getInt(KEY_INTERVAL, INTERVALO_DEFAULT);
    }

    private static String primerNombre(Estudiante estudiante) {
        if (estudiante == null) return "Hey";
        String nombres = estudiante.getNombres();
        if (nombres == null || nombres.trim().isEmpty()) return "Hey";
        return nombres.trim().split("\\s+")[0];
    }

    public static void programarAlarmas(Context ctx, Estudiante estudiante) {
        if (estudiante == null || estudiante.getMateriasCursando() == null) return;
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;

        int intervaloMinutos = obtenerIntervalo(ctx);
        long intervaloMs = intervaloMinutos * 60L * 1000L;

        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
        Calendar hoy = Calendar.getInstance();
        hoy.set(Calendar.HOUR_OF_DAY, 0);
        hoy.set(Calendar.MINUTE, 0);
        hoy.set(Calendar.SECOND, 0);
        hoy.set(Calendar.MILLISECOND, 0);

        SharedPreferences prefs = ctx.getSharedPreferences(PREFS_NOTIF, Context.MODE_PRIVATE);

        int notifId = 1000;
        Nodo<Materia> nM = estudiante.getMateriasCursando().getCabeza();
        while (nM != null) {
            Materia m = nM.getDato();
            if (m.getActividades() != null) {
                Nodo<Actividad> nA = m.getActividades().getCabeza();
                while (nA != null) {
                    Actividad a = nA.getDato();

                    if ("C".equals(a.getEstado())) {
                        cancelarAlarma(ctx, am, notifId);
                        prefs.edit().remove("last_notif_" + notifId).apply();
                        notifId++;
                        nA = nA.getSiguiente();
                        continue;
                    }

                    try {
                        Date fechaAct = sdf.parse(a.getFechaEntrega());
                        if (fechaAct == null) { notifId++; nA = nA.getSiguiente(); continue; }

                        Calendar calAct = Calendar.getInstance();
                        calAct.setTime(fechaAct);
                        calAct.set(Calendar.HOUR_OF_DAY, 0);
                        calAct.set(Calendar.MINUTE, 0);
                        calAct.set(Calendar.SECOND, 0);
                        calAct.set(Calendar.MILLISECOND, 0);

                        long diffMs = calAct.getTimeInMillis() - hoy.getTimeInMillis();
                        long diffDias = diffMs / (1000 * 60 * 60 * 24);

                        if (diffDias == 0 || diffDias == 1) {
                            String tipo = (a instanceof Parcial) ? "Parcial" :
                                          (a instanceof Quiz)   ? "Quiz" : "Taller";
                            String nombre = primerNombre(estudiante);
                            String titulo, cuerpo;
                            if (diffDias == 0) {
                                titulo = "⚠️ ¡" + nombre + ", es hoy!";
                                cuerpo = "Recuerda entregar tu " + tipo.toLowerCase()
                                        + " de " + m.getNombre() + " antes de que cierre. ¡Tú puedes!";
                            } else {
                                titulo = "📅 " + nombre + ", mañana tienes entrega";
                                cuerpo = "No olvides tu " + tipo.toLowerCase()
                                        + " de " + m.getNombre() + ". ¡Ya casi terminas!";
                            }

                            // Hora ideal: 8AM del día de entrega
                            Calendar trigger = Calendar.getInstance();
                            trigger.setTime(fechaAct);
                            trigger.set(Calendar.HOUR_OF_DAY, 8);
                            trigger.set(Calendar.MINUTE, 0);
                            trigger.set(Calendar.SECOND, 0);
                            trigger.set(Calendar.MILLISECOND, 0);

                            long ahora = System.currentTimeMillis();

                            if (trigger.getTimeInMillis() <= ahora) {
                                // Ya pasó la hora ideal → revisar si ya se notificó recientemente
                                long ultimaNotif = prefs.getLong("last_notif_" + notifId, 0);
                                long tiempoDesdeUltima = ahora - ultimaNotif;

                                if (tiempoDesdeUltima < intervaloMs) {
                                    // Dentro del intervalo → no spam, saltar
                                    notifId++;
                                    nA = nA.getSiguiente();
                                    continue;
                                }

                                // Fuera del intervalo → programar para ahora + intervalo
                                trigger = Calendar.getInstance();
                                trigger.add(Calendar.MINUTE, intervaloMinutos);
                            }

                            prefs.edit().putLong("last_notif_" + notifId, ahora).apply();

                            Intent intent = new Intent(ctx, NotificationReceiver.class);
                            intent.putExtra("titulo", titulo);
                            intent.putExtra("cuerpo", cuerpo);
                            intent.putExtra("notif_id", notifId);

                            PendingIntent pi = PendingIntent.getBroadcast(
                                    ctx, notifId, intent,
                                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && am.canScheduleExactAlarms()) {
                                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger.getTimeInMillis(), pi);
                            } else {
                                am.set(AlarmManager.RTC_WAKEUP, trigger.getTimeInMillis(), pi);
                            }
                        }
                    } catch (Exception ignored) {}

                    notifId++;
                    nA = nA.getSiguiente();
                }
            }
            nM = nM.getSiguiente();
        }
    }

    private static void cancelarAlarma(Context ctx, AlarmManager am, int notifId) {
        Intent intent = new Intent(ctx, NotificationReceiver.class);
        PendingIntent pi = PendingIntent.getBroadcast(
                ctx, notifId, intent,
                PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
        if (pi != null) am.cancel(pi);
    }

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
