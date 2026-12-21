package org.xaltar.xallib.compat;

import java.util.ArrayList;
import java.util.List;

/** Compares Minecraft and mod versions using their leading numeric components. */
public final class Versions {
    private Versions() {
    }

    /**
     * Compares two versions component by component. Only the leading numeric dot-separated
     * components are used, so {@code "0.9.4+26.4"} compares as {@code [0, 9, 4]}. Missing
     * components count as zero and {@code null}/{@code blank} versions as empty.
     */
    public static int compare(String left, String right) {
        int[] a = components(left);
        int[] b = components(right);
        int length = Math.max(a.length, b.length);
        for (int index = 0; index < length; index++) {
            int x = index < a.length ? a[index] : 0;
            int y = index < b.length ? b[index] : 0;
            if (x != y) {
                return Integer.compare(x, y);
            }
        }
        return 0;
    }

    static int[] components(String version) {
        if (version == null || version.isBlank()) {
            return new int[0];
        }
        String trimmed = version.trim();
        List<Integer> parts = new ArrayList<>();
        int index = 0;
        while (index < trimmed.length()) {
            char c = trimmed.charAt(index);
            if (c < '0' || c > '9') {
                break;
            }
            int start = index;
            while (index < trimmed.length() && isDigit(trimmed.charAt(index))) {
                index++;
            }
            try {
                parts.add(Integer.parseInt(trimmed.substring(start, index)));
            } catch (NumberFormatException e) {
                parts.add(Integer.MAX_VALUE);
            }
            if (index < trimmed.length() && trimmed.charAt(index) == '.') {
                index++;
                continue;
            }
            break;
        }
        int[] result = new int[parts.size()];
        for (int position = 0; position < result.length; position++) {
            result[position] = parts.get(position);
        }
        return result;
    }

    private static boolean isDigit(char c) {
        return c >= '0' && c <= '9';
    }
}
