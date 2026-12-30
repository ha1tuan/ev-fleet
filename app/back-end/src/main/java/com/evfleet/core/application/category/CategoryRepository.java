package com.evfleet.core.application.category;

import com.evfleet.core.application.shared.ports.ReadRepository;

/** Interface kho du lieu cua danh muc. {@code infrastructure} hien thuc. */
public interface CategoryRepository extends ReadRepository<ListCategoriesQuery, CategoryListItem> {}
