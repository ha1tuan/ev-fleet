package com.evfleet.api.controller.station;

import com.evfleet.api.controller.shared.PageLimits;
import com.evfleet.api.response.InvalidRequestException;
import java.util.ArrayList;
import java.util.List;

/**
 * Bo loc cua o vector. {@code z}, {@code x}, {@code y} nam tren duong dan nen khong khai bao o day.
 */
public record GetStationTileRequest(List<String> categories) {

    public static GetStationTileRequest of(String[] categories, List<String> unknownParams) {
        List<String> wrong = new ArrayList<>();
        List<String> checked =
                PageLimits.enumList(categories, StationFilters.CATEGORY_VALUES, "categories", wrong);
        wrong.addAll(unknownParams);
        if (!wrong.isEmpty()) {
            throw new InvalidRequestException(wrong);
        }
        return new GetStationTileRequest(checked);
    }
}
