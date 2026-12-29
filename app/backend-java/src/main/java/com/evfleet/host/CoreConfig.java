package com.evfleet.host;

import com.evfleet.core.application.shared.ports.Transactor;
import com.evfleet.core.infrastructure.persistence.Routines;
import com.evfleet.core.infrastructure.persistence.SpringTransactor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * Noi day cac tang. Day la <b>noi duy nhat</b> biet ca interface lan lop hien thuc.
 *
 * <p>Vi the {@code core} khong co annotation cua Spring: khong {@code @Component}, khong
 * {@code @Service}. Doi lop hien thuc chi phai sua file nay.
 */
@Configuration
public class CoreConfig {

    @Bean
    public Transactor transactor(PlatformTransactionManager manager) {
        return new SpringTransactor(manager);
    }

    @Bean
    public Routines routines(JdbcClient jdbc) {
        return new Routines(jdbc);
    }
}
