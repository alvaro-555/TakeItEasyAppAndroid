package com.example.takeiteasy.storage;

import android.content.Context;
import android.content.SharedPreferences;
import com.example.takeiteasy.model.Actividad.*;
import com.example.takeiteasy.model.InicioSesion.Usuario;
import com.example.takeiteasy.model.Materia.Materia;
import com.example.takeiteasy.model.Persona.*;
import com.example.takeiteasy.Servicio.ListaEnlazada.*;
import org.json.*;
import java.util.ArrayList;
import java.util.List;

public class DataManager {
    private static final String PREFS_NAME = "TakeItEasyPrefs";
    private static final String KEY_USERS = "users";
    private static final String KEY_LOGGED_USER = "logged_user";
    private Context context;
    private SharedPreferences prefs;

    public DataManager(Context context) {
        this.context = context;
        this.prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    // ---- USERS ----
    public List<Usuario> getUsuarios() {
        List<Usuario> list = new ArrayList<>();
        try {
            String json = prefs.getString(KEY_USERS, "[]");
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                Estudiante est = new Estudiante();
                est.setNombres(o.optString("nombres"));
                est.setApellidos(o.optString("apellidos"));
                est.setCorreoElectronico(o.optString("correo"));
                est.setCarrera(o.optString("carrera"));
                est.setSemestre(o.optInt("semestre"));
                est.setEdad(o.optInt("edad"));

                ListaEnlazada<Materia> materias = parseMaterias(o.optJSONArray("materias"));
                est.setMateriasCursando(materias);

                Usuario u = new Usuario(o.getString("username"), o.getString("password"), est);
                list.add(u);
            }
        } catch (Exception e) { e.printStackTrace(); }
        return list;
    }

    public void saveUsuarios(List<Usuario> usuarios) {
        try {
            JSONArray arr = new JSONArray();
            for (Usuario u : usuarios) {
                JSONObject o = new JSONObject();
                o.put("username", u.getUsername());
                o.put("password", u.getPassword());
                Estudiante est = (Estudiante) u.getPersona();
                o.put("nombres", est.getNombres());
                o.put("apellidos", est.getApellidos());
                o.put("correo", est.getCorreoElectronico());
                o.put("carrera", est.getCarrera());
                o.put("semestre", est.getSemestre());
                o.put("edad", est.getEdad());
                o.put("materias", serializeMaterias(est.getMateriasCursando()));
                arr.put(o);
            }
            prefs.edit().putString(KEY_USERS, arr.toString()).apply();
        } catch (Exception e) { e.printStackTrace(); }
    }

    public void saveLoggedUsername(String username) {
        prefs.edit().putString(KEY_LOGGED_USER, username).apply();
    }

    public String getLoggedUsername() {
        return prefs.getString(KEY_LOGGED_USER, null);
    }

    public void clearLoggedUser() {
        prefs.edit().remove(KEY_LOGGED_USER).apply();
    }

    public Usuario getLoggedUsuario() {
        String un = getLoggedUsername();
        if (un == null) return null;
        for (Usuario u : getUsuarios()) {
            if (u.getUsername().equals(un)) return u;
        }
        return null;
    }

    public void updateLoggedEstudiante(Estudiante est) {
        List<Usuario> list = getUsuarios();
        String un = getLoggedUsername();
        for (Usuario u : list) {
            if (u.getUsername().equals(un)) {
                u.setPersona(est);
                break;
            }
        }
        saveUsuarios(list);
    }

    // ---- SERIALIZATION ----
    private JSONArray serializeMaterias(ListaEnlazada<Materia> materias) throws JSONException {
        JSONArray arr = new JSONArray();
        if (materias == null) return arr;
        Nodo<Materia> n = materias.getCabeza();
        while (n != null) {
            Materia m = n.getDato();
            JSONObject o = new JSONObject();
            o.put("nombre", m.getNombre());
            o.put("horario", m.getHorario());
            o.put("profesor", m.getInstructor() != null ? m.getInstructor().getNombres() : "");
            o.put("actividades", serializeActividades(m.getActividades()));
            arr.put(o);
            n = n.getSiguiente();
        }
        return arr;
    }

    private ListaEnlazada<Materia> parseMaterias(JSONArray arr) throws JSONException {
        ListaEnlazada<Materia> list = new ListaEnlazada<>();
        if (arr == null) return list;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.getJSONObject(i);
            Profesor prof = new Profesor();
            prof.setNombres(o.optString("profesor"));
            Materia m = new Materia(o.optString("nombre"), o.optString("horario"), prof);
            ListaEnlazada<Actividad> acts = parseActividades(o.optJSONArray("actividades"));
            m.setActividades(acts);
            list.agregar(m);
        }
        return list;
    }

    private JSONArray serializeActividades(ListaEnlazada<Actividad> acts) throws JSONException {
        JSONArray arr = new JSONArray();
        if (acts == null) return arr;
        Nodo<Actividad> n = acts.getCabeza();
        while (n != null) {
            Actividad a = n.getDato();
            JSONObject o = new JSONObject();
            o.put("fecha", a.getFechaEntrega());
            o.put("hora", a.getHoraEntrega());
            o.put("importancia", a.getImportancia());
            o.put("estado", a.getEstado());
            o.put("grupal", a.isGrupal());
            o.put("calificacion", a.getCalificacion());
            if (a instanceof Taller) {
                o.put("tipo", "Taller");
                o.put("descripcion", ((Taller) a).getDescripcion());
                o.put("tipoEntrega", ((Taller) a).getTipoEntrega());
                o.put("nombre", ((Taller) a).getDescripcion());
            } else if (a instanceof Quiz) {
                o.put("tipo", "Quiz");
                o.put("nombre", "Quiz " + ((Quiz) a).getNumQuiz());
            } else if (a instanceof Parcial) {
                o.put("tipo", "Parcial");
                o.put("nombre", "Parcial");
                o.put("tiempo", ((Parcial) a).getTiempo());
            }
            arr.put(o);
            n = n.getSiguiente();
        }
        return arr;
    }

    private ListaEnlazada<Actividad> parseActividades(JSONArray arr) throws JSONException {
        ListaEnlazada<Actividad> list = new ListaEnlazada<>();
        if (arr == null) return list;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.getJSONObject(i);
            String tipo = o.optString("tipo", "Taller");
            Actividad a;
            if (tipo.equals("Parcial")) {
                a = new Parcial(o.optDouble("calificacion", 0.0), o.optString("fecha"),
                        o.optString("hora"), o.optBoolean("grupal"),
                        o.optInt("importancia"), 0, o.optString("tiempo"));
            } else if (tipo.equals("Quiz")) {
                a = new Quiz(o.optDouble("calificacion", 0.0), o.optString("fecha"),
                        o.optString("hora"), o.optBoolean("grupal"),
                        o.optInt("importancia"), 1, 0, "");
            } else {
                a = new Taller(o.optDouble("calificacion", 0.0), o.optString("fecha"),
                        o.optString("hora"), o.optBoolean("grupal"),
                        o.optInt("importancia"), o.optString("tipoEntrega"),
                        o.optString("descripcion"));
            }
            a.setEstado(o.optString("estado", "P"));
            list.agregar(a);
        }
        return list;
    }
}
