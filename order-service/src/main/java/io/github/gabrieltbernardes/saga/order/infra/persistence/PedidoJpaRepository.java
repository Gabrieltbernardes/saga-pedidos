package io.github.gabrieltbernardes.saga.order.infra.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

interface PedidoJpaRepository extends JpaRepository<PedidoEntity, UUID> {
}
