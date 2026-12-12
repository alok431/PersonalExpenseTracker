package com.expense.util;

import java.util.HashMap;
import java.util.Map;

/**
 * Minimal zero-dependency JSON parser (for flat JSON objects) and serializer helpers.
 */
public final class JsonUtil {
    private JsonUtil() {}

    public static String escape(String value) {
        if (value == null) return "";
        StringBuilder sb = new StringBuilder(value.length() + 8);
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.toString();
    }

    public static String quote(String value) {
        return value == null ? "null" : "\"" + escape(value) + "\"";
    }

    public static String errorJson(String message) {
        return "{\"error\":" + quote(message) + "}";
    }

    /**
     * Parses a flat JSON object body (e.g. {"amount": 250.5, "type": "EXPENSE"}) into a String map.
     */
    public static Map<String, String> parseFlatObject(String json) {
        Map<String, String> map = new HashMap<>();
        if (json == null) return map;
        String src = json.trim();
        if (src.isEmpty() || !src.startsWith("{") || !src.endsWith("}")) {
            return map;
        }
        int i = 1;
        int n = src.length() - 1;
        while (i < n) {
            i = skipWhitespace(src, i, n);
            if (i >= n) break;
            if (src.charAt(i) == ',') {
                i++;
                continue;
            }
            if (src.charAt(i) != '"') break;
            int[] keyEnd = new int[1];
            String key = readJsonString(src, i, n, keyEnd);
            i = skipWhitespace(src, keyEnd[0], n);
            if (i >= n || src.charAt(i) != ':') break;
            i = skipWhitespace(src, i + 1, n);
            if (i >= n) break;

            if (src.charAt(i) == '"') {
                int[] valEnd = new int[1];
                String val = readJsonString(src, i, n, valEnd);
                map.put(key, val);
                i = valEnd[0];
            } else {
                int start = i;
                while (i < n && src.charAt(i) != ',' && src.charAt(i) != '}') {
                    i++;
                }
                String raw = src.substring(start, i).trim();
                if (!"null".equals(raw)) {
                    map.put(key, raw);
                }
            }
        }
        return map;
    }

    private static int skipWhitespace(String s, int idx, int end) {
        while (idx < end && Character.isWhitespace(s.charAt(idx))) {
            idx++;
        }
        return idx;
    }

    private static String readJsonString(String s, int startQuote, int end, int[] outNextIndex) {
        StringBuilder sb = new StringBuilder();
        int i = startQuote + 1;
        while (i < end) {
            char c = s.charAt(i++);
            if (c == '"') {
                outNextIndex[0] = i;
                return sb.toString();
            }
            if (c == '\\' && i < end) {
                char esc = s.charAt(i++);
                switch (esc) {
                    case '"', '\\', '/' -> sb.append(esc);
                    case 'b' -> sb.append('\b');
                    case 'f' -> sb.append('\f');
                    case 'n' -> sb.append('\n');
                    case 'r' -> sb.append('\r');
                    case 't' -> sb.append('\t');
                    case 'u' -> {
                        if (i + 4 <= end) {
                            sb.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                            i += 4;
                        }
                    }
                    default -> sb.append(esc);
                }
            } else {
                sb.append(c);
            }
        }
        outNextIndex[0] = end;
        return sb.toString();
    }
}
