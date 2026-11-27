package io.github.gabrieltbernardes.saga.commons;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.gabrieltbernardes.saga.events.EventMapper;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Configuração compartilhada pelos três serviços. Cada aplicação escaneia o pacote
 * {@code io.github.gabrieltbernardes.saga}, então os componentes deste módulo entram automaticamente.
 */
@Configuration
@EnableScheduling
@EnableConfigurationProperties(SagaProperties.class)
public class SagaCommonsConfig {

    @Bean
    EventMapper eventMapper(ObjectMapper objectMapper) {
        return new EventMapper(objectMapper);
    }
}
