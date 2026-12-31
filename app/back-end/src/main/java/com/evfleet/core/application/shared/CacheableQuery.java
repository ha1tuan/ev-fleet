package com.evfleet.core.application.shared;

/** Truy van dat duoc vao cache: phai sinh duoc chuoi JSON on dinh de bam ra khoa. */
public interface CacheableQuery {

    /** JSON co thu tu truong co dinh, giong het {@code model_dump_json()} cua ban Python. */
    String canonicalJson();
}
