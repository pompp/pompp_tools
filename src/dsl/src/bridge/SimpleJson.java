package bridge;

/**
 * Simple JSON serializer for DSL v2.0
 *
 * Lightweight JSON serialization without external dependencies.
 *
 * Copyright (c) 2024, The PomPP research team.
 */

import java.util.*;

public class SimpleJson {

    /**
     * Convert object to JSON string
     */
    public static String toJson(Object obj) {
        if (obj == null) {
            return "null";
        }

        if (obj instanceof String) {
            return "\"" + escapeString((String) obj) + "\"";
        }

        if (obj instanceof Number || obj instanceof Boolean) {
            return obj.toString();
        }

        if (obj instanceof List) {
            return listToJson((List<?>) obj);
        }

        if (obj instanceof Map) {
            return mapToJson((Map<?, ?>) obj);
        }

        // Default: convert to string
        return "\"" + escapeString(obj.toString()) + "\"";
    }

    /**
     * Convert list to JSON array
     */
    private static String listToJson(List<?> list) {
        StringBuilder sb = new StringBuilder();
        sb.append("[");

        for (int i = 0; i < list.size(); i++) {
            if (i > 0) {
                sb.append(",");
            }
            sb.append(toJson(list.get(i)));
        }

        sb.append("]");
        return sb.toString();
    }

    /**
     * Convert map to JSON object
     */
    private static String mapToJson(Map<?, ?> map) {
        StringBuilder sb = new StringBuilder();
        sb.append("{");

        boolean first = true;
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            if (!first) {
                sb.append(",");
            }
            first = false;

            String key = entry.getKey().toString();
            sb.append("\"").append(escapeString(key)).append("\":");
            sb.append(toJson(entry.getValue()));
        }

        sb.append("}");
        return sb.toString();
    }

    /**
     * Escape special characters in strings
     */
    private static String escapeString(String str) {
        StringBuilder sb = new StringBuilder();

        for (int i = 0; i < str.length(); i++) {
            char c = str.charAt(i);
            switch (c) {
                case '"':
                    sb.append("\\\"");
                    break;
                case '\\':
                    sb.append("\\\\");
                    break;
                case '\n':
                    sb.append("\\n");
                    break;
                case '\r':
                    sb.append("\\r");
                    break;
                case '\t':
                    sb.append("\\t");
                    break;
                default:
                    sb.append(c);
            }
        }

        return sb.toString();
    }
}
