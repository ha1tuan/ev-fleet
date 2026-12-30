package com.evfleet.core.infrastructure.persistence;

import java.util.Map;
import java.util.function.Supplier;
import org.postgresql.util.PSQLException;
import org.postgresql.util.ServerErrorMessage;
import org.springframework.dao.DataAccessException;

/**
 * Doi ten rang buoc cua PostgreSQL thanh loi nghiep vu. Ban Java cua {@code constraint_errors}
 * trong {@code BaseCrudRepository} ban Python.
 *
 * <p>Ten khong co trong bang thi <b>nem lai nguyen loi</b>, va no thanh 500 INTERNAL — giong het
 * ban Python. Khong tu doan lay mot ma loi khac: nhu the hai ban se lech nhau.
 */
public final class ConstraintErrors {

    private final Map<String, Supplier<? extends RuntimeException>> errors;

    public ConstraintErrors(Map<String, Supplier<? extends RuntimeException>> errors) {
        this.errors = Map.copyOf(errors);
    }

    /** Chay {@code work}, doi loi rang buoc thanh loi nghiep vu neu co khai bao. */
    public <T> T wrap(Supplier<T> work) {
        try {
            return work.get();
        } catch (DataAccessException exc) {
            Supplier<? extends RuntimeException> error = errors.get(constraintOf(exc));
            if (error == null) {
                throw exc;
            }
            throw error.get();
        }
    }

    /**
     * Ten rang buoc trong loi cua server, hoac chuoi rong.
     *
     * <p>Spring boc loi cua driver lai nhieu lop nen phai lan theo {@code getCause}.
     */
    private static String constraintOf(Throwable exc) {
        for (Throwable current = exc; current != null; current = current.getCause()) {
            if (current instanceof PSQLException psql) {
                ServerErrorMessage message = psql.getServerErrorMessage();
                if (message != null && message.getConstraint() != null) {
                    return message.getConstraint();
                }
            }
            if (current.getCause() == current) {
                break;
            }
        }
        return "";
    }
}
