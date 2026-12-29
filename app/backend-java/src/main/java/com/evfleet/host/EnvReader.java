package com.evfleet.host;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Doc file {@code app/.env} roi gop voi bien moi truong. Bien moi truong duoc uu tien.
 *
 * <p>Viet lai dung hanh vi cua {@code read_env} ban Python: bo tien to {@code export }, bo cap dau
 * nhay bao quanh gia tri, bo qua dong trong va dong chu thich.
 */
public final class EnvReader {

    /** Thu tu tim file .env: chay tu app/backend-java, tu goc repo, roi tu thu muc hien tai. */
    private static final List<String> CANDIDATES = List.of("../.env", "app/.env", ".env");

    public static Map<String, String> read() {
        return read(defaultFile());
    }

    public static Map<String, String> read(Path file) {
        Map<String, String> values = new LinkedHashMap<>();
        for (String line : lines(file)) {
            String text = line.strip();
            if (text.startsWith("export ")) {
                text = text.substring("export ".length());
            }
            int equals = text.indexOf('=');
            if (equals <= 0 || text.startsWith("#")) {
                continue;
            }
            values.put(text.substring(0, equals).strip(), unquote(text.substring(equals + 1).strip()));
        }
        values.putAll(System.getenv());
        return values;
    }

    static Path defaultFile() {
        for (String candidate : CANDIDATES) {
            Path path = Path.of(candidate);
            if (Files.isRegularFile(path)) {
                return path;
            }
        }
        return Path.of(CANDIDATES.get(0));
    }

    private static List<String> lines(Path file) {
        try {
            return Files.readAllLines(file, StandardCharsets.UTF_8);
        } catch (IOException exc) {
            // Khong co file .env la binh thuong: bien moi truong co the da du.
            return List.of();
        }
    }

    private static String unquote(String value) {
        if (value.length() >= 2
                && value.charAt(0) == value.charAt(value.length() - 1)
                && (value.charAt(0) == '"' || value.charAt(0) == '\'')) {
            return value.substring(1, value.length() - 1);
        }
        return value;
    }

    private EnvReader() {}
}
