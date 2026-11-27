package io.github.gabrieltbernardes.saga.commons.testsupport;

import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.lifecycle.Startables;
import org.testcontainers.utility.DockerImageName;

/**
 * Kafka e Postgres reais para os testes de integração, compartilhados por todas as classes de
 * teste do módulo (singleton): sobem uma vez e o Ryuk derruba no fim da JVM.
 *
 * <p>Uso: {@code @ImportTestcontainers(SagaContainers.class)} na classe base do teste.
 */
public final class SagaContainers {

    @ServiceConnection
    public static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>(DockerImageName.parse("postgres:16-alpine"));

    @ServiceConnection
    public static final KafkaContainer KAFKA =
            new KafkaContainer(DockerImageName.parse("apache/kafka-native:3.8.0"));

    static {
        Startables.deepStart(POSTGRES, KAFKA).join();
    }

    private SagaContainers() {
    }

    /**
     * Congela o broker ({@code docker pause}) sem mudar a porta, simulando o Kafka fora do ar.
     * Diferente de parar o container, a porta mapeada continua a mesma quando ele volta.
     */
    public static void pausarKafka() {
        DockerClientFactory.instance().client().pauseContainerCmd(KAFKA.getContainerId()).exec();
    }

    public static void retomarKafka() {
        DockerClientFactory.instance().client().unpauseContainerCmd(KAFKA.getContainerId()).exec();
    }
}
