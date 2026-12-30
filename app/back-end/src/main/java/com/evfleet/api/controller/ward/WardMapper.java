package com.evfleet.api.controller.ward;

import com.evfleet.core.application.shared.Page;
import com.evfleet.core.application.ward.WardListItem;

/** Doi DTO cua use case sang dang tra ve. Entity va DTO khong di thang ra tang api. */
public final class WardMapper {

    public static WardResponse toResponse(Page<WardListItem> page) {
        return new WardResponse(
                page.items().stream().map(item -> new WardResponse.Item(item.id(), item.name())).toList(),
                page.page(),
                page.pageSize(),
                page.total());
    }

    private WardMapper() {}
}
