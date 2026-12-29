package com.evfleet.api.response;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Cau chu bao loi cho client. Phai giong het ban Python de web khong doi gi. */
public final class Messages {

    private static final String INVALID_REQUEST = "Dữ liệu gửi lên không hợp lệ";

    /** Khong co ten truong nao thi ket thuc bang dau cham, co thi liet ke ra. */
    public static String invalidRequest(List<String> fields) {
        Set<String> unique = new LinkedHashSet<>(fields);
        unique.removeIf(name -> name == null || name.isBlank());
        return unique.isEmpty()
                ? INVALID_REQUEST + "."
                : INVALID_REQUEST + ": " + String.join(", ", unique) + ".";
    }

    /**
     * Duong dan la va sai phuong thuc: ban Python tra dung cau chuan cua HTTP ({@code "Not Found"},
     * {@code "Method Not Allowed"}), khong phai tieng Viet. Giu y het de hai ban khop nhau.
     */
    public static String notFound() {
        return "Not Found";
    }

    public static String methodNotAllowed() {
        return "Method Not Allowed";
    }

    public static String internal() {
        return "Lỗi phía máy chủ. Hãy thử lại sau.";
    }

    private Messages() {}
}
