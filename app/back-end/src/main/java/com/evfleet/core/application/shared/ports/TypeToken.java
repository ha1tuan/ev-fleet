package com.evfleet.core.application.shared.ports;

import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;

/**
 * Giu lai kieu co tham so de {@code infrastructure} doc nguoc tu JSON.
 *
 * <p>Thay cho viec truyen {@code type[T]} nhu ban Python. Dung reflection cua thu vien chuan, nen
 * {@code application} van khong phai biet Jackson.
 *
 * <p>Dung: {@code new TypeToken<Page<WardListItem>>() {}}.
 */
public abstract class TypeToken<T> {

    private final Type type;

    protected TypeToken() {
        Type parent = getClass().getGenericSuperclass();
        if (!(parent instanceof ParameterizedType parameterized)) {
            throw new IllegalArgumentException("phai tao bang lop con co kieu, vi du new TypeToken<...>() {}");
        }
        this.type = parameterized.getActualTypeArguments()[0];
    }

    public Type type() {
        return type;
    }
}
