package de.hm.sysmlaiqa.api;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Prüft die Antwort einer Impact-Analyse gegen das JSON-Schema des Standard-Prompts (SYS-REQ_US_12_01, SYS-REQ_US_15_03).
 *
 * Schema (siehe docs/EXPORTFORMATE.md):
 * <pre>
 * { "changed_element": "&lt;id&gt;",
 *   "affected_elements": [ { "id": "&lt;id&gt;", "name": "...", "impact": "direct|indirect",
 *                            "dependency": "explicit|implicit", "path": ["&lt;id&gt;", ...], "reason": "..." } ] }
 * </pre>
 * Pflicht ist nur: ein JSON-Objekt mit dem Array "affected_elements", jedes Element mit nicht leerem "id".
 *
 * Status:
 * - {@link #VALID}: die Antwort ist genau ein gültiges JSON-Objekt
 * - {@link #VALID_EXTRACTED}: gültiges JSON, aber in Code-Zäune (```json) oder Text eingebettet – herausgelöst
 * - {@link #INVALID}: leer, kein gültiges JSON oder Schema verletzt; {@link #error} nennt den Grund
 *
 * Der JSON-Leser hier ist bewusst streng (anders als {@link Json}, der Velocity-Exporte tolerant liest).
 */
public final class ImpactResult {

    public static final String VALID = "valid";
    public static final String VALID_EXTRACTED = "valid_extracted";
    public static final String INVALID = "invalid";

    public String status = INVALID;
    public String error = "";
    public String changedElement = "";
    /** Kennungen der betroffenen Elemente in der Reihenfolge der Antwort, ohne Duplikate. */
    public final List<String> affectedIds = new ArrayList<>();
    /** Kennungen, die im Export nicht vorkommen (erfunden oder falsch geschrieben). */
    public final List<String> unknownIds = new ArrayList<>();
    /** Das geparste JSON-Objekt (für das JSON-Protokoll), null bei {@link #INVALID}. */
    public Map<String, Object> parsed;

    public boolean isValid() {
        return !INVALID.equals(status);
    }

    public static ImpactResult check(String answer, Set<String> knownIds) {
        ImpactResult r = new ImpactResult();
        String text = answer == null ? "" : answer.trim();
        if (text.isEmpty()) {
            r.error = "The answer is empty.";
            return r;
        }
        Object value = null;
        String firstError;
        try {
            value = Strict.parse(text);
            r.status = VALID;
        } catch (IllegalArgumentException e) {
            firstError = e.getMessage();
            String inner = extract(text);
            if (inner != null) {
                try {
                    value = Strict.parse(inner);
                    r.status = VALID_EXTRACTED;
                } catch (IllegalArgumentException e2) {
                    r.error = "No valid JSON: " + e2.getMessage();
                    return r;
                }
            } else {
                r.error = "No valid JSON: " + firstError;
                return r;
            }
        }
        if (!(value instanceof Map)) {
            r.status = INVALID;
            r.error = "The JSON is not an object.";
            return r;
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> obj = (Map<String, Object>) value;
        Object list = obj.get("affected_elements");
        if (!(list instanceof List)) {
            r.status = INVALID;
            r.error = "The JSON has no array \"affected_elements\".";
            return r;
        }
        Set<String> ids = new LinkedHashSet<>();
        int i = 0;
        for (Object o : (List<?>) list) {
            i++;
            Object id = o instanceof Map ? ((Map<?, ?>) o).get("id") : null;
            if (!(id instanceof String) || ((String) id).isBlank()) {
                r.status = INVALID;
                r.error = "Entry " + i + " of \"affected_elements\" has no \"id\".";
                return r;
            }
            ids.add(((String) id).trim());
        }
        r.parsed = obj;
        Object ch = obj.get("changed_element");
        r.changedElement = ch instanceof String ? (String) ch : "";
        r.affectedIds.addAll(ids);
        if (knownIds != null) {
            for (String id : ids) if (!knownIds.contains(id)) r.unknownIds.add(id);
        }
        return r;
    }

    /** JSON aus ```json … ``` oder vom ersten '{' bis zum letzten '}' herauslösen; null, wenn nichts zu finden ist. */
    static String extract(String text) {
        int fence = text.indexOf("```");
        if (fence >= 0) {
            int start = text.indexOf('\n', fence);
            int end = text.indexOf("```", fence + 3);
            if (start > 0 && end > start) return text.substring(start + 1, end).trim();
        }
        int a = text.indexOf('{'), b = text.lastIndexOf('}');
        return a >= 0 && b > a ? text.substring(a, b + 1) : null;
    }

    /** Strenger JSON-Leser (RFC 8259): wirft IllegalArgumentException mit Position bei jedem Fehler. */
    static final class Strict {
        private final String s;
        private int i;

        private Strict(String s) {
            this.s = s;
        }

        static Object parse(String text) {
            Strict p = new Strict(text);
            p.ws();
            Object v = p.value();
            p.ws();
            if (p.i != p.s.length()) throw p.fail("unexpected text after the JSON value");
            return v;
        }

        private IllegalArgumentException fail(String what) {
            return new IllegalArgumentException(what + " at position " + i);
        }

        private void ws() {
            while (i < s.length() && " \t\r\n".indexOf(s.charAt(i)) >= 0) i++;
        }

        private Object value() {
            if (i >= s.length()) throw fail("unexpected end");
            char c = s.charAt(i);
            if (c == '{') return object();
            if (c == '[') return array();
            if (c == '"') return string();
            if (s.startsWith("true", i)) { i += 4; return Boolean.TRUE; }
            if (s.startsWith("false", i)) { i += 5; return Boolean.FALSE; }
            if (s.startsWith("null", i)) { i += 4; return null; }
            if (c == '-' || Character.isDigit(c)) return number();
            throw fail("unexpected character '" + c + "'");
        }

        private Map<String, Object> object() {
            Map<String, Object> m = new LinkedHashMap<>();
            i++;
            ws();
            if (i < s.length() && s.charAt(i) == '}') { i++; return m; }
            while (true) {
                ws();
                if (i >= s.length() || s.charAt(i) != '"') throw fail("expected a key in quotes");
                String k = string();
                ws();
                if (i >= s.length() || s.charAt(i) != ':') throw fail("expected ':'");
                i++;
                ws();
                m.put(k, value());
                ws();
                if (i >= s.length()) throw fail("unexpected end in object");
                char c = s.charAt(i++);
                if (c == '}') return m;
                if (c != ',') throw fail("expected ',' or '}'");
            }
        }

        private List<Object> array() {
            List<Object> l = new ArrayList<>();
            i++;
            ws();
            if (i < s.length() && s.charAt(i) == ']') { i++; return l; }
            while (true) {
                ws();
                l.add(value());
                ws();
                if (i >= s.length()) throw fail("unexpected end in array");
                char c = s.charAt(i++);
                if (c == ']') return l;
                if (c != ',') throw fail("expected ',' or ']'");
            }
        }

        private String string() {
            StringBuilder sb = new StringBuilder();
            i++;
            while (true) {
                if (i >= s.length()) throw fail("unterminated string");
                char c = s.charAt(i++);
                if (c == '"') return sb.toString();
                if (c < 0x20) throw fail("control character in string");
                if (c != '\\') { sb.append(c); continue; }
                if (i >= s.length()) throw fail("unterminated escape");
                char e = s.charAt(i++);
                switch (e) {
                    case '"': case '\\': case '/': sb.append(e); break;
                    case 'b': sb.append('\b'); break;
                    case 'f': sb.append('\f'); break;
                    case 'n': sb.append('\n'); break;
                    case 'r': sb.append('\r'); break;
                    case 't': sb.append('\t'); break;
                    case 'u':
                        if (i + 4 > s.length()) throw fail("bad \\u escape");
                        try {
                            sb.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                        } catch (NumberFormatException ex) {
                            throw fail("bad \\u escape");
                        }
                        i += 4;
                        break;
                    default: throw fail("bad escape \\" + e);
                }
            }
        }

        private Object number() {
            int start = i;
            if (s.charAt(i) == '-') i++;
            while (i < s.length() && "0123456789.eE+-".indexOf(s.charAt(i)) >= 0) i++;
            try {
                return Double.parseDouble(s.substring(start, i));
            } catch (NumberFormatException e) {
                throw fail("bad number");
            }
        }
    }
}
