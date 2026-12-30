package com.evfleet.core.application.ward;

import com.evfleet.core.application.shared.Page;

/** Interface use case cua xa, phuong. Tang {@code api} goi vao day. */
public interface WardUseCase {

    Page<WardListItem> list(ListWardsQuery query);
}
