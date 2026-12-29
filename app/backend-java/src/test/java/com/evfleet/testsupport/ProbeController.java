package com.evfleet.testsupport;

import com.evfleet.api.query.AllowedParams;
import com.evfleet.api.query.StrictQuery;
import com.evfleet.api.response.InvalidRequestException;
import jakarta.servlet.http.HttpServletRequest;
import com.evfleet.core.domain.shared.ConflictException;
import com.evfleet.core.domain.shared.NotFoundException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoint chi dung trong test, de kiem dang loi khi chua co endpoint nghiep vu nao.
 *
 * <p>Khong nam trong goi duoc quet ({@code com.evfleet.api}), nen khong bao gio lot vao ban chay
 * that: test nao can thi phai {@code @Import} tuong minh.
 */
@RestController
@RequestMapping("/probe")
public class ProbeController {

    /** Request gia, du de kiem Bean Validation va viec tu choi tham so la. */
    public record ProbeQuery(@Min(1) @Max(1_000_000) int page) {}

    public record ProbeBody(@NotBlank String name) {}

    public static final class ProbeNotFound extends NotFoundException {
        public ProbeNotFound() {
            super("PROBE_NOT_FOUND", "Không tìm thấy mẫu thử.");
        }
    }

    public static final class ProbeConflict extends ConflictException {
        public ProbeConflict() {
            super("PROBE_TAKEN", "Mẫu thử đã tồn tại.");
        }
    }

    @GetMapping(value = "/list", produces = MediaType.APPLICATION_JSON_VALUE)
    @AllowedParams({"page", "page_size", "search"})
    public Map<String, Object> list(
            @Valid @ModelAttribute ProbeQuery query, HttpServletRequest request) {
        // Giong controller that: tham so la duoc ghep vao cung mot cau bao loi.
        java.util.List<String> unknown = StrictQuery.unknownParams(request);
        if (!unknown.isEmpty()) {
            throw new InvalidRequestException(unknown);
        }
        return Map.of("items", java.util.List.of(), "page", query.page());
    }

    @GetMapping("/not-found")
    public void notFound() {
        throw new ProbeNotFound();
    }

    @GetMapping("/conflict")
    public void conflict() {
        throw new ProbeConflict();
    }

    @GetMapping("/boom")
    public void boom() {
        // Chuoi nay dong vai chi tiet noi bo khong duoc lo ra client.
        throw new IllegalStateException("password=bimat host=127.0.0.1 table=core.station");
    }

    @PostMapping(value = "/body", consumes = MediaType.APPLICATION_JSON_VALUE)
    public Map<String, Object> body(@Valid @RequestBody ProbeBody payload) {
        return Map.of("name", payload.name());
    }
}
