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

    public static String notFound() {
        return "Không tìm thấy đường dẫn này.";
    }

    public static String methodNotAllowed() {
        return "Phương thức này không dùng được cho đường dẫn đã gọi.";
    }

    public static String internal() {
        return "Lỗi phía máy chủ. Hãy thử lại sau.";
    }

    private Messages() {}
}
