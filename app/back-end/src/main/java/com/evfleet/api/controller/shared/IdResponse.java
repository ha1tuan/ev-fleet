package com.evfleet.api.controller.shared;

import com.evfleet.core.application.shared.IdResult;
import java.util.UUID;

/** Dang tra ve cua them, sua, xoa: chi co {@code id}, khong boc them {@code success} hay {@code data}. */
public record IdResponse(UUID id) {

    public static IdResponse of(IdResult result) {
        return new IdResponse(result.id());
    }
}
