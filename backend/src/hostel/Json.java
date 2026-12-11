package hostel;

import java.util.*;

/** Tiny JSON writer and parser (no external libraries). */
final class Json {
    private Json() {}

    // ---------- writing ----------
    static String write(Object o) { StringBuilder sb = new StringBuilder(); put(sb, o); return sb.toString(); }

    private static void put(StringBuilder sb, Object o) {
        if (o == null) sb.append("null");
        else if (o instanceof Number || o instanceof Boolean) sb.append(o);
        else if (o instanceof Map<?, ?> m) {
            sb.append('{');
            boolean first = true;
            for (Map.Entry<?, ?> e : m.entrySet()) {
                if (!first) sb.append(',');
                first = false;
                quote(sb, String.valueOf(e.getKey()));
                sb.append(':');
                put(sb, e.getValue());
            }
            sb.append('}');
        } else if (o instanceof Collection<?> c) {
            sb.append('[');
            boolean first = true;
            for (Object x : c) { if (!first) sb.append(','); first = false; put(sb, x); }
            sb.append(']');
        } else quote(sb, o.toString());
    }

    private static void quote(StringBuilder sb, String s) {
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            switch (ch) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> { if (ch < 0x20) sb.append(String.format("\\u%04x", (int) ch)); else sb.append(ch); }
            }
        }
        sb.append('"');
    }

    // ---------- parsing ----------
    static Object parse(String s) {
        Parser p = new Parser(s);
        p.skip();
        Object v = p.value();
        p.skip();
        if (p.i != s.length()) throw new IllegalArgumentException("Unexpected trailing characters");
        return v;
    }

    private static final class Parser {
        final String s; int i = 0;
        Parser(String s) { this.s = s; }

        void skip() { while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++; }
        char peek() { if (i >= s.length()) throw new IllegalArgumentException("Unexpected end"); return s.charAt(i); }
        void expect(char c) { if (peek() != c) throw new IllegalArgumentException("Expected " + c); i++; }
        void literal(String w) { if (!s.startsWith(w, i)) throw new IllegalArgumentException("Bad literal"); i += w.length(); }

        Object value() {
            switch (peek()) {
                case '{': return object();
                case '[': return array();
                case '"': return string();
                case 't': literal("true"); return Boolean.TRUE;
                case 'f': literal("false"); return Boolean.FALSE;
                case 'n': literal("null"); return null;
                default: return number();
            }
        }

        Map<String, Object> object() {
            Map<String, Object> m = new LinkedHashMap<>();
            expect('{'); skip();
            if (peek() == '}') { i++; return m; }
            while (true) {
                skip(); String k = string(); skip(); expect(':'); skip();
                m.put(k, value()); skip();
                if (peek() == ',') { i++; continue; }
                expect('}'); return m;
            }
        }

        List<Object> array() {
            List<Object> l = new ArrayList<>();
            expect('['); skip();
            if (peek() == ']') { i++; return l; }
            while (true) {
                skip(); l.add(value()); skip();
                if (peek() == ',') { i++; continue; }
                expect(']'); return l;
            }
        }

        String string() {
            expect('"');
            StringBuilder sb = new StringBuilder();
            while (true) {
                char c = s.charAt(i++);
                if (c == '"') return sb.toString();
                if (c != '\\') { sb.append(c); continue; }
                char e = s.charAt(i++);
                switch (e) {
                    case 'n' -> sb.append('\n');
                    case 't' -> sb.append('\t');
                    case 'r' -> sb.append('\r');
                    case 'b' -> sb.append('\b');
                    case 'f' -> sb.append('\f');
                    case 'u' -> { sb.append((char) Integer.parseInt(s.substring(i, i + 4), 16)); i += 4; }
                    default -> sb.append(e);
                }
            }
        }

        Object number() {
            int st = i;
            while (i < s.length() && "+-0123456789.eE".indexOf(s.charAt(i)) >= 0) i++;
            String t = s.substring(st, i);
            if (t.isEmpty()) throw new IllegalArgumentException("Bad value");
            return (t.contains(".") || t.contains("e") || t.contains("E")) ? (Object) Double.parseDouble(t) : (Object) Long.parseLong(t);
        }
    }
}
