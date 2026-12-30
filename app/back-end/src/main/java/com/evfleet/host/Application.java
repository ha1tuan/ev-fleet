package com.evfleet.host;

import java.util.Arrays;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Diem khoi dong. API nghe o 127.0.0.1:8080.
 *
 * <p>Chi quet {@code host} va {@code api}: {@code core} khong co annotation cua Spring va duoc noi
 * day tay trong {@link CoreConfig}. Nho vay {@code core.domain} va {@code core.application} khong
 * phai biet Spring la gi.
 *
 * <p>Them {@code --check} de chi kiem tra cau hinh va ket noi database roi thoat, giong
 * {@code python -m host.main --check} cua ban Python.
 */
@SpringBootApplication(scanBasePackages = {"com.evfleet.host", "com.evfleet.api"})
public class Application {

    private static final Logger log = LoggerFactory.getLogger(Application.class);

    public static void main(String[] args) {
        SpringApplication app = new SpringApplication(Application.class);
        if (Arrays.asList(args).contains("--check")) {
            app.setDefaultProperties(Map.of("spring.main.web-application-type", "none"));
            try (ConfigurableApplicationContext context = app.run(args)) {
                context.getBean(JdbcClient.class).sql("SELECT 1").query(Integer.class).single();
                log.info("ket noi database OK");
            }
            return;
        }
        // Spring Boot tu dang shutdown hook, nen dung bang Ctrl+C se tat muot (graceful).
        app.run(args);
    }
}
