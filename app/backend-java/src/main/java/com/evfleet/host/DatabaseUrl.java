package com.evfleet.host;

import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

/**
 * Doi chuoi ket noi kieu libpq ({@code postgresql://nguoi:matkhau@may:cong/ten}) sang dang JDBC.
 *
 * <p>Hai ban Python va Java dung chung mot bien {@code DATABASE_URL}, nen phai doi o day thay vi bat
 * nguoi dung khai bao hai lan. Mat khau co ky tu dac biet duoc ma hoa trong URL nen phai giai ma.
 */
public record DatabaseUrl(String jdbcUrl, String username, String password) {

    public static DatabaseUrl parse(String url) {
        URI uri;
        try {
            uri = new URI(url);
        } catch (URISyntaxException exc) {
            throw new SettingsException("Sai dạng: DATABASE_URL. Xem mẫu trong .env.example.");
        }
        String database = uri.getPath() == null ? "" : uri.getPath();
        if (uri.getHost() == null || database.length() <= 1) {
            throw new SettingsException("Sai dạng: DATABASE_URL. Xem mẫu trong .env.example.");
        }
        int port = uri.getPort() == -1 ? 5432 : uri.getPort();
        StringBuilder jdbc =
                new StringBuilder("jdbc:postgresql://")
                        .append(uri.getHost())
                        .append(':')
                        .append(port)
                        .append(database);
        if (uri.getRawQuery() != null && !uri.getRawQuery().isBlank()) {
            jdbc.append('?').append(uri.getRawQuery());
        }

        String username = null;
        String password = null;
        String info = uri.getRawUserInfo();
        if (info != null && !info.isBlank()) {
            int colon = info.indexOf(':');
            username = decode(colon < 0 ? info : info.substring(0, colon));
            password = colon < 0 ? null : decode(info.substring(colon + 1));
        }
        return new DatabaseUrl(jdbc.toString(), username, password);
    }

    private static String decode(String text) {
        return URLDecoder.decode(text, StandardCharsets.UTF_8);
    }

    @Override
    public String toString() {
        // Khong de mat khau lot vao log.
        return "DatabaseUrl[jdbcUrl=" + jdbcUrl + "]";
    }
}
