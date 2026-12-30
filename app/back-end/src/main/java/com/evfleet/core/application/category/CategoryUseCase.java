package com.evfleet.core.application.category;

import com.evfleet.core.application.shared.Page;

/** Interface use case cua danh muc. Tang {@code api} goi vao day. */
public interface CategoryUseCase {

    Page<CategoryListItem> list(ListCategoriesQuery query);
}
