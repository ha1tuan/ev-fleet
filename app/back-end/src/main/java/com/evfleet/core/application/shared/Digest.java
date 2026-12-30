package com.evfleet.core.application.shared;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** Bam khoa cache. Phai ra cung chuoi hex nhu {@code hashlib.sha256(...).hexdigest()}. */
public final class Digest {

    public static String sha256Hex(String text) {
        try {
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(sha256.digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exc) {
            throw new IllegalStateException("JVM nao cung phai co SHA-256", exc);
        }
    }

    private Digest() {}
}
