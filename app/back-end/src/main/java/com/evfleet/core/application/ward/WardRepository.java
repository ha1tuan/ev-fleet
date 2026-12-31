package com.evfleet.core.application.ward;

import com.evfleet.core.application.shared.ports.ReadRepository;

/** Interface kho du lieu cua xa, phuong. {@code infrastructure} hien thuc. */
public interface WardRepository extends ReadRepository<ListWardsQuery, WardListItem> {}
