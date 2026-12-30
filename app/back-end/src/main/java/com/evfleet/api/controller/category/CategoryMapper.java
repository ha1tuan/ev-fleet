package com.evfleet.api.controller.category;

import com.evfleet.core.application.category.CategoryListItem;
import com.evfleet.core.application.shared.Page;

/** Doi DTO cua use case sang dang tra ve. Entity va DTO khong di thang ra tang api. */
public final class CategoryMapper {

    public static CategoryResponse toResponse(Page<CategoryListItem> page) {
        return new CategoryResponse(
                page.items().stream().map(CategoryMapper::toItem).toList(),
                page.page(),
                page.pageSize(),
                page.total());
    }

    private static CategoryResponse.Item toItem(CategoryListItem item) {
        return new CategoryResponse.Item(
                item.id(),
                item.groupCode(),
                item.code(),
                item.name(),
                item.description(),
                item.sortOrder(),
                item.isActive());
    }

    private CategoryMapper() {}
}
