package com.evfleet.core.application.shared.ports;

import java.util.function.Supplier;

/**
 * Mo transaction. Use case goi, {@code infrastructure} hien thuc.
 *
 * <p>Goi long nhau thi dung chung transaction ngoai cung. Routine trong PostgreSQL khong tu
 * {@code COMMIT}.
 */
public interface Transactor {

    <T> T inTx(Supplier<T> work);

    void inTx(Runnable work);

    /** Chay {@code callback} sau khi transaction ngoai cung commit; rollback thi bo. */
    void onCommit(Runnable callback);

    /** Dang o trong transaction hay khong. */
    boolean active();
}
