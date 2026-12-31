package com.evfleet.core.application.shared.ports;

import com.evfleet.core.application.shared.Page;

/** Doc danh sach qua function cua PostgreSQL. {@code infrastructure} hien thuc. */
public interface ReadRepository<Q, I> {

    Page<I> list(Q query);
}
