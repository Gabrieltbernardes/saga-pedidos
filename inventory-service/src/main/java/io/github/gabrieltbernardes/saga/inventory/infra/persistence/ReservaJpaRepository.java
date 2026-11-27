package io.github.gabrieltbernardes.saga.inventory.infra.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

interface ReservaJpaRepository extends JpaRepository<ReservaEntity, UUID> {

    Optional<ReservaEntity> findByPedidoId(UUID pedidoId);
}
