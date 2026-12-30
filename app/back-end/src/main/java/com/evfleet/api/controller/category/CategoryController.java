package com.evfleet.api.controller.category;

import com.evfleet.api.controller.shared.ApiPaths;
import com.evfleet.api.controller.shared.PageLimits;
import com.evfleet.api.query.AllowedParams;
import com.evfleet.api.query.StrictQuery;
import com.evfleet.core.application.category.CategoryUseCase;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoint doc danh muc dung chung, de web lay nhan tieng Viet tu bang thay vi de cung trong ma.
 */
@RestController
@RequestMapping(ApiPaths.V1 + "/categories")
public class CategoryController {

    private final CategoryUseCase service;

    public CategoryController(CategoryUseCase service) {
        this.service = service;
    }

    /**
     * Nhan moi tham so duoi dang chuoi roi tu kiem trong {@link ListCategoriesRequest}: nho the mot
     * request sai nhieu cho van chi tra ve mot cau bao loi, va ten truong trong cau do dung nhu ten
     * client gui ({@code page_size}).
     *
     *
     * <p>Doc tung tham so bang {@link StrictQuery#last} chu khong bang {@code @RequestParam}: gui hai
     * lan cung mot ten thi ban Python lay gia tri <b>cuoi</b>, con {@code @RequestParam} noi chung lai
     * bang dau phay ({@code "1,2"}).
     * <p>{@link AllowedParams} tu choi tham so ngoai danh sach nay.
     */
    @GetMapping(value = {"", "/"}, produces = MediaType.APPLICATION_JSON_VALUE)
    @AllowedParams({"page", "page_size", "search", "sort_by", "sort_dir", "group"})
    public CategoryResponse list(
            HttpServletRequest httpRequest) {
        String page = StrictQuery.last(httpRequest, "page", PageLimits.DEFAULT_PAGE);
        String pageSize = StrictQuery.last(httpRequest, "page_size", PageLimits.DEFAULT_PAGE_SIZE);
        String search = StrictQuery.last(httpRequest, "search", null);
        String sortBy = StrictQuery.last(httpRequest, "sort_by", ListCategoriesRequest.DEFAULT_SORT_BY);
        String sortDir = StrictQuery.last(httpRequest, "sort_dir", ListCategoriesRequest.DEFAULT_SORT_DIR);
        String group = StrictQuery.last(httpRequest, "group", null);
        ListCategoriesRequest request =
                ListCategoriesRequest.of(
                        page,
                        pageSize,
                        search,
                        sortBy,
                        sortDir,
                        group,
                        StrictQuery.unknownParams(httpRequest));
        return CategoryMapper.toResponse(service.list(request.toQuery()));
    }
}
