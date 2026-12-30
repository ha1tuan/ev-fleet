package com.evfleet.core.application.station;

/**
 * Mot o vector MVT. {@code content} rong nghia la o khong co tram nao — van tra 200.
 *
 * @param maxAgeSeconds so giay con lai toi khi so mo phong doi, dat vao {@code Cache-Control}
 */
public record StationTile(byte[] content, int maxAgeSeconds) {}
