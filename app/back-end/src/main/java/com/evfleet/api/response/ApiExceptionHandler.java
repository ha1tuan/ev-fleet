package com.evfleet.api.response;

import com.evfleet.api.middleware.RequestId;
import com.evfleet.core.domain.shared.BadRequestException;
import com.evfleet.core.domain.shared.ConflictException;
import com.evfleet.core.domain.shared.DomainException;
import com.evfleet.core.domain.shared.NotFoundException;
import com.evfleet.core.domain.shared.ServiceUnavailableException;
import com.evfleet.core.domain.shared.UnprocessableException;
import jakarta.validation.ConstraintViolationException;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Doi moi loi thanh dang {@code {"error":{"code","message","request_id"}}}.
 *
 * <p>Hai dieu khong duoc pham: khong bao gio lo chi tiet loi cua database hay stack trace ra client,
 * va khong bao gio nuot loi — moi loi khong khai bao deu phai vao log.
 *
 * <p>Khac ban Python mot cho, co y: request sai dinh dang tra <b>422</b>, ban Python tra 400. Web re
 * nhanh theo {@code error.code} nen khong anh huong.
 */
@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<ErrorEnvelope> onNotFound(NotFoundException exc) {
        return build(HttpStatus.NOT_FOUND, exc.code(), exc.getMessage());
    }

    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<ErrorEnvelope> onConflict(ConflictException exc) {
        return build(HttpStatus.CONFLICT, exc.code(), exc.getMessage());
    }

    /**
     * Loi nghiep vu dung dinh dang nhung sai luat, vi du o ban do ngoai gioi han: <b>400</b> kem ma
     * rieng cua loi. Ban Python noi tung loi voi ma HTTP trong {@code controller/<module>/errors.py}.
     */
    @ExceptionHandler(BadRequestException.class)
    public ResponseEntity<ErrorEnvelope> onBadRequest(BadRequestException exc) {
        return build(HttpStatus.BAD_REQUEST, exc.code(), exc.getMessage());
    }

    /**
     * Hieu duoc nhung khong lam duoc, vi du khong co duong noi hai diem: <b>422</b> kem ma rieng.
     *
     * <p>Cung ma HTTP voi {@code INVALID_REQUEST} nhung khac {@code error.code}, va web re nhanh theo
     * {@code error.code}. Ban Python cung tra 422 cho {@code ROUTE_NOT_FOUND}.
     */
    @ExceptionHandler(UnprocessableException.class)
    public ResponseEntity<ErrorEnvelope> onUnprocessable(UnprocessableException exc) {
        return build(HttpStatus.UNPROCESSABLE_ENTITY, exc.code(), exc.getMessage());
    }

    /** Dich vu ngoai khong phan hoi: <b>503</b>, de nguoi van hanh biet dich vu nao dang chet. */
    @ExceptionHandler(ServiceUnavailableException.class)
    public ResponseEntity<ErrorEnvelope> onServiceUnavailable(ServiceUnavailableException exc) {
        log.warn("dich vu ngoai khong phan hoi: {}", exc.code());
        return build(HttpStatus.SERVICE_UNAVAILABLE, exc.code(), exc.getMessage());
    }

    @ExceptionHandler(DomainException.class)
    public ResponseEntity<ErrorEnvelope> onDomain(DomainException exc) {
        // Loi nghiep vu chua noi voi ma HTTP nao: 500 nhung van ghi log de con sua.
        log.error("loi nghiep vu chua khai bao ma HTTP: {}", exc.code(), exc);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, ErrorCodes.INTERNAL, Messages.internal());
    }

    @ExceptionHandler(InvalidRequestException.class)
    public ResponseEntity<ErrorEnvelope> onInvalidRequest(InvalidRequestException exc) {
        return invalid(exc.fields());
    }

    /** {@code MethodArgumentNotValidException} ke thua {@code BindException} nen vao chung day. */
    @ExceptionHandler(BindException.class)
    public ResponseEntity<ErrorEnvelope> onBind(BindException exc) {
        List<String> fields = new ArrayList<>();
        for (FieldError error : exc.getBindingResult().getFieldErrors()) {
            fields.add(error.getField());
        }
        exc.getBindingResult().getGlobalErrors().forEach(error -> fields.add(error.getObjectName()));
        return invalid(fields);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ErrorEnvelope> onHandlerValidation(HandlerMethodValidationException exc) {
        List<String> fields = new ArrayList<>();
        exc.getParameterValidationResults()
                .forEach(result -> fields.add(parameterName(result.getMethodParameter())));
        return invalid(fields);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorEnvelope> onConstraintViolation(ConstraintViolationException exc) {
        List<String> fields = new ArrayList<>();
        if (exc.getConstraintViolations() != null) {
            exc.getConstraintViolations()
                    .forEach(violation -> fields.add(lastNode(violation.getPropertyPath())));
        }
        return invalid(fields);
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ErrorEnvelope> onMissingParam(
            MissingServletRequestParameterException exc) {
        return invalid(List.of(exc.getParameterName()));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorEnvelope> onTypeMismatch(MethodArgumentTypeMismatchException exc) {
        return invalid(List.of(exc.getName()));
    }

    /** Than request khong doc duoc (JSON hong): giong ban Python, khong neu ten truong nao. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorEnvelope> onUnreadableBody(HttpMessageNotReadableException exc) {
        return invalid(List.of());
    }

    @ExceptionHandler({NoHandlerFoundException.class, NoResourceFoundException.class})
    public ResponseEntity<ErrorEnvelope> onUnknownPath(Exception exc) {
        return build(HttpStatus.NOT_FOUND, ErrorCodes.NOT_FOUND, Messages.notFound());
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorEnvelope> onMethodNotAllowed(
            HttpRequestMethodNotSupportedException exc) {
        HttpHeaders headers = new HttpHeaders();
        if (exc.getSupportedHttpMethods() != null) {
            headers.setAllow(new java.util.LinkedHashSet<HttpMethod>(exc.getSupportedHttpMethods()));
        }
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
                .headers(headers)
                .body(
                        ErrorEnvelope.of(
                                ErrorCodes.METHOD_NOT_ALLOWED,
                                Messages.methodNotAllowed(),
                                RequestId.current()));
    }

    /** Luoi cuoi cung: client chi thay 500 INTERNAL, chi tiet chi nam trong log. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorEnvelope> onUnexpected(Exception exc) {
        log.error("loi khong khai bao", exc);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, ErrorCodes.INTERNAL, Messages.internal());
    }

    private ResponseEntity<ErrorEnvelope> invalid(List<String> fields) {
        return build(
                HttpStatus.UNPROCESSABLE_ENTITY,
                ErrorCodes.INVALID_REQUEST,
                Messages.invalidRequest(fields));
    }

    private ResponseEntity<ErrorEnvelope> build(HttpStatus status, String code, String message) {
        return ResponseEntity.status(status)
                .body(ErrorEnvelope.of(code, message, RequestId.current()));
    }

    /**
     * Ten truong bao cho client phai la ten client gui len ({@code page_size}), khong phai ten bien
     * trong Java ({@code pageSize}).
     */
    private static String parameterName(MethodParameter parameter) {
        RequestParam annotation = parameter.getParameterAnnotation(RequestParam.class);
        if (annotation != null && !annotation.name().isEmpty()) {
            return annotation.name();
        }
        return parameter.getParameterName();
    }

    private static String lastNode(jakarta.validation.Path path) {
        String text = path.toString();
        int dot = text.lastIndexOf('.');
        return dot < 0 ? text : text.substring(dot + 1);
    }
}
