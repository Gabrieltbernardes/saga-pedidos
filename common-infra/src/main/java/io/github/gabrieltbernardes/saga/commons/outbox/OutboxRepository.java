package io.github.gabrieltbernardes.saga.commons.outbox;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface OutboxRepository extends JpaRepository<OutboxEvent, UUID> {

    /**
     * Equivale a {@code findTop100ByPublishedAtIsNullOrderByCreatedAt}, mas com
     * {@code FOR UPDATE SKIP LOCKED}: se houver duas réplicas do serviço, cada uma pega
     * um lote diferente em vez de publicar os mesmos eventos.
     */
    @Query(value = """
            SELECT * FROM outbox
            WHERE published_at IS NULL
            ORDER BY created_at
            LIMIT :limite
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<OutboxEvent> buscarPendentesParaPublicar(@Param("limite") int limite);

    long countByPublishedAtIsNull();

    List<OutboxEvent> findByAggregateIdOrderByCreatedAt(UUID aggregateId);
}
