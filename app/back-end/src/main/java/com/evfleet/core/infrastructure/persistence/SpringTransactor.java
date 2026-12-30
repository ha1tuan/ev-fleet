package com.evfleet.core.infrastructure.persistence;

import com.evfleet.core.application.shared.ports.Transactor;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Transaction bang Spring, truyen theo luong hien tai nhu {@code ContextVar} cua ban Python.
 *
 * <p>Propagation mac dinh la REQUIRED nen goi long nhau dung chung transaction ngoai cung.
 */
public final class SpringTransactor implements Transactor {

    private static final Logger log = LoggerFactory.getLogger(SpringTransactor.class);

    private final TransactionTemplate template;

    public SpringTransactor(PlatformTransactionManager manager) {
        this.template = new TransactionTemplate(manager);
    }

    @Override
    public <T> T inTx(Supplier<T> work) {
        return template.execute(status -> work.get());
    }

    @Override
    public void inTx(Runnable work) {
        template.executeWithoutResult(status -> work.run());
    }

    @Override
    public void onCommit(Runnable callback) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            throw new IllegalStateException("onCommit phai goi khi dang o trong transaction");
        }
        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        // Transaction da commit roi: callback hong thi ghi log, khong lam hong request.
                        try {
                            callback.run();
                        } catch (RuntimeException exc) {
                            log.warn("viec sau commit that bai", exc);
                        }
                    }
                });
    }

    @Override
    public boolean active() {
        return TransactionSynchronizationManager.isActualTransactionActive();
    }
}
