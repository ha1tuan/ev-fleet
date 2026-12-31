package com.evfleet.core.application.shared.ports;

import java.util.UUID;

/**
 * Doc va ghi qua nam routine {@code <module>_list}, {@code _get}, {@code _create}, {@code _update},
 * {@code _delete}. {@code infrastructure} hien thuc.
 *
 * @param <Q> truy van danh sach
 * @param <I> mot dong trong danh sach
 * @param <D> chi tiet
 * @param <C> lenh them
 * @param <U> lenh sua
 */
public interface CrudRepository<Q, I, D, C, U> extends ReadRepository<Q, I> {

    /** Khong tim thay thi nem loi {@code NotFound} cua module. */
    D detail(UUID id);

    UUID create(C command);

    UUID update(UUID id, U command);

    UUID delete(UUID id);
}
