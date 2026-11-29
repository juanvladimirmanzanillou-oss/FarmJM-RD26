package com.unev.farmjm.security;

import java.util.Collection;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Enmascara datos personales y nombres de usuario. Solo se usa en el modo demostración (rol Visitante),
 * para que se vea todo el sistema sin exponer identificadores reales ni datos de contacto.
 */
public final class Ocultar {

    private Ocultar() { }

    private static boolean vacio(String s) { return s == null || s.isBlank(); }

    /** "cajero1" → "ca***". */
    public static String usuario(String s) {
        if (vacio(s)) return "";
        String t = s.trim();
        return t.length() <= 2 ? "**" : t.substring(0, 2) + "***";
    }

    /** "ana@correo.com" → "a***@correo.com". */
    public static String email(String s) {
        if (vacio(s)) return "";
        String t = s.trim();
        int i = t.indexOf('@');
        return i <= 0 ? usuario(t) : t.charAt(0) + "***" + t.substring(i);
    }

    /** Cédula, RNC o licencia: solo se ven los últimos 3 caracteres. */
    public static String documento(String s) {
        if (vacio(s)) return "";
        String t = s.trim();
        return t.length() <= 3 ? "***" : "***" + t.substring(t.length() - 3);
    }

    /** Teléfono: solo se ven los últimos 4 caracteres. */
    public static String telefono(String s) {
        if (vacio(s)) return "";
        String t = s.trim();
        return t.length() <= 4 ? "***" : "***-***-" + t.substring(t.length() - 4);
    }

    /** Sustituye, como palabras completas, cada nombre de usuario real que aparezca dentro de un texto. */
    public static String sinUsuarios(String texto, Collection<String> usernames) {
        if (texto == null) return "";
        String r = texto;
        for (String u : usernames) {
            if (u == null || u.length() < 3) continue;
            r = r.replaceAll("(?<![\\p{L}\\p{N}_.-])" + Pattern.quote(u) + "(?![\\p{L}\\p{N}_.-])", Matcher.quoteReplacement(usuario(u)));
        }
        return r;
    }
}
