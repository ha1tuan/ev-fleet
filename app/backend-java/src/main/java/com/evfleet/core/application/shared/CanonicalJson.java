package com.evfleet.core.application.shared;

/**
 * Sinh JSON co thu tu truong co dinh, dung lam khoa cache.
 *
 * <p>Phai ra <b>dung tung byte</b> nhu {@code model_dump_json()} cua Pydantic, vi khoa cache la
 * sha256 cua chuoi nay va hai ban Python, Java dung chung mot cache Redis. Vi the: khong khoang
 * trang, giu nguyen thu tu khai bao, truong rong van ghi {@code null}, va <b>khong</b> escape ky tu
 * ngoai ASCII (Pydantic ghi UTF-8 nguyen ban).
 */
public final class CanonicalJson {

    private final StringBuilder text = new StringBuilder("{");

    public CanonicalJson number(String name, long value) {
        return append(name, Long.toString(value));
    }

    public CanonicalJson text(String name, String value) {
        return append(name, value == null ? "null" : quote(value));
    }

    public String build() {
        return text.append('}').toString();
    }

    private CanonicalJson append(String name, String value) {
        if (text.length() > 1) {
            text.append(',');
        }
        text.append(quote(name)).append(':').append(value);
        return this;
    }

    private static String quote(String value) {
        StringBuilder out = new StringBuilder(value.length() + 2).append('"');
        for (int index = 0; index < value.length(); index++) {
            char letter = value.charAt(index);
            switch (letter) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\b' -> out.append("\\b");
                case '\f' -> out.append("\\f");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if (letter < 0x20) {
                        out.append(String.format("\\u%04x", (int) letter));
                    } else {
                        out.append(letter);
                    }
                }
            }
        }
        return out.append('"').toString();
    }
}
