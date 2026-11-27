package io.github.gabrieltbernardes.saga.commons.kafka;

import io.github.gabrieltbernardes.saga.commons.SagaProperties;
import io.github.gabrieltbernardes.saga.events.Topicos;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;

import java.util.ArrayList;
import java.util.List;

/**
 * Cria os tópicos da saga e as DLTs na subida. É idempotente: se o tópico já existe, nada muda.
 * As DLTs têm o mesmo número de partições porque a mensagem vai para a mesma partição de origem.
 */
@Configuration
public class KafkaTopicsConfig {

    @Bean
    KafkaAdmin.NewTopics topicosDaSaga(SagaProperties propriedades) {
        int particoes = propriedades.kafka().particoes();
        int replicas = propriedades.kafka().replicas();

        List<NewTopic> topicos = new ArrayList<>();
        for (String topico : Topicos.TODOS) {
            topicos.add(TopicBuilder.name(topico).partitions(particoes).replicas(replicas).build());
            topicos.add(TopicBuilder.name(Topicos.dlt(topico)).partitions(particoes).replicas(replicas).build());
        }
        return new KafkaAdmin.NewTopics(topicos.toArray(NewTopic[]::new));
    }
}
