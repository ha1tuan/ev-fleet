package com.evfleet.api.controller.station;

import com.evfleet.api.response.InvalidRequestException;
import java.util.ArrayList;
import java.util.List;

/**
 * Tham so cua {@code DELETE /stations/{id}}. Chua co dang nhap nen nguoi xoa do client gui len.
 *
 * <p>{@code deleted_by} la tham so query chu khong phai than request, va bat buoc co: chuoi rong bi
 * tu choi (Pydantic dat {@code min_length=1} va khong cat khoang trang cho truong nay).
 */
public record DeleteStationRequest(String deletedBy) {

    public static DeleteStationRequest of(String deletedBy, List<String> unknownParams) {
        List<String> wrong = new ArrayList<>();
        if (deletedBy == null
                || deletedBy.length() < StationWriteLimits.DELETED_BY_MIN
                || deletedBy.length() > StationWriteLimits.DELETED_BY_MAX) {
            wrong.add("deleted_by");
        }
        wrong.addAll(unknownParams);
        if (!wrong.isEmpty()) {
            throw new InvalidRequestException(wrong);
        }
        return new DeleteStationRequest(deletedBy);
    }
}
