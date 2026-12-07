package com.expensetracker.util;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Lightweight JSON helper for escaping strings and parsing flat JSON objects.
 * Keeps the project 100% dependency-free using only the standard Java library.
 */
public final class JsonUtil {

    // Private constructor prevents instantiation of this utility class.
    private JsonUtil() {
    }

    /**
     * Escapes special characters so a Java string can be safely embedded in JSON.
     */
    public static String escape(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '\\':
                    sb.append("\\\\");
                    break;
                case '"':
                    sb.append("\\\"");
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
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        return sb.toString();
    }

    /**
     * Parses a simple, flat JSON object (e.g. {"title":"Lunch","amount":12.5})
     * into a Map of field names to string values.
     *
     * @throws IllegalArgumentException if the JSON syntax is invalid
     */
    public static Map<String, String> parseFlatObject(String json) {
        if (json == null) {
            throw new IllegalArgumentException("Request body cannot be empty.");
        }
        String trimmed = json.trim();
        if (!trimmed.startsWith("{") || !trimmed.endsWith("}")) {
            throw new IllegalArgumentException("Expected a JSON object.");
        }

        Map<String, String> result = new LinkedHashMap<>();
        int i = 1; // Skip opening '{'
        int len = trimmed.length() - 1; // Stop before closing '}'

        while (i < len) {
            i = skipWhitespace(trimmed, i, len);
            if (i >= len) {
                break;
            }

            // Skip comma separating key-value pairs
            if (trimmed.charAt(i) == ',') {
                i++;
                continue;
            }

            // Every key in JSON must be a quoted string
            if (trimmed.charAt(i) != '"') {
                throw new IllegalArgumentException("Expected quoted key at position " + i);
            }
            ParsedToken keyToken = readQuotedString(trimmed, i, len);
            String key = keyToken.value;
            i = skipWhitespace(trimmed, keyToken.nextIndex, len);

            if (i >= len || trimmed.charAt(i) != ':') {
                throw new IllegalArgumentException("Expected ':' after key '" + key + "'");
            }
            i = skipWhitespace(trimmed, i + 1, len);

            if (i >= len) {
                throw new IllegalArgumentException("Missing value for key '" + key + "'");
            }

            // Read either a quoted string value or an unquoted primitive (number/boolean/null)
            if (trimmed.charAt(i) == '"') {
                ParsedToken valToken = readQuotedString(trimmed, i, len);
                result.put(key, valToken.value);
                i = valToken.nextIndex;
            } else {
                int start = i;
                while (i < len && trimmed.charAt(i) != ',' && !Character.isWhitespace(trimmed.charAt(i))) {
                    i++;
                }
                result.put(key, trimmed.substring(start, i));
            }
        }
        return result;
    }

    private static int skipWhitespace(String s, int index, int limit) {
        while (index < limit && Character.isWhitespace(s.charAt(index))) {
            index++;
        }
        return index;
    }

    /**
     * Reads a JSON string starting at an opening quote and handles escape sequences.
     */
    private static ParsedToken readQuotedString(String s, int startQuoteIndex, int limit) {
        StringBuilder sb = new StringBuilder();
        int i = startQuoteIndex + 1;
        while (i < limit) {
            char c = s.charAt(i);
            if (c == '\\') {
                i++;
                if (i >= limit) {
                    throw new IllegalArgumentException("Unterminated escape sequence.");
                }
                char escaped = s.charAt(i);
                switch (escaped) {
                    case '"':
                    case '\\':
                    case '/':
                        sb.append(escaped);
                        break;
                    case 'n':
                        sb.append('\n');
                        break;
                    case 'r':
                        sb.append('\r');
                        break;
                    case 't':
                        sb.append('\t');
                        break;
                    default:
                        sb.append(escaped);
                }
            } else if (c == '"') {
                return new ParsedToken(sb.toString(), i + 1);
            } else {
                sb.append(c);
            }
            i++;
        }
        throw new IllegalArgumentException("Unterminated string literal.");
    }

    private static final class ParsedToken {
        final String value;
        final int nextIndex;

        ParsedToken(String value, int nextIndex) {
            this.value = value;
            this.nextIndex = nextIndex;
        }
    }
}
