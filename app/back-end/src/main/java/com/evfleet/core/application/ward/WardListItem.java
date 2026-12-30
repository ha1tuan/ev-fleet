package com.evfleet.core.application.ward;

import java.util.UUID;

/** Mot dong trong danh sach xa, phuong. Ten truong khop cot cua function {@code ward_list}. */
public record WardListItem(UUID id, String name) {}
