package com.evfleet.host;

/** Cau hinh thieu hoac sai. <b>Khong bao gio chua gia tri</b>, vi co the la mat khau. */
public class SettingsException extends RuntimeException {

    public SettingsException(String message) {
        super(message);
    }
}
