package io.github.gabrieltbernardes.saga.order;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * Escaneia {@code io.github.gabrieltbernardes.saga} para incluir o módulo common-infra
 * (outbox, idempotência, retry/DLT e correlationId).
 */
@SpringBootApplication(scanBasePackages = "io.github.gabrieltbernardes.saga")
@EntityScan("io.github.gabrieltbernardes.saga")
@EnableJpaRepositories("io.github.gabrieltbernardes.saga")
public class OrderServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(OrderServiceApplication.class, args);
    }
}
