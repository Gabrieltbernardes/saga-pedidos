package io.github.gabrieltbernardes.saga.inventory.infra.persistence;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

interface ProdutoJpaRepository extends JpaRepository<ProdutoEntity, String> {

    /** SELECT ... FOR UPDATE, sempre na mesma ordem de SKU para dois pedidos não travarem um ao outro (deadlock). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from ProdutoEntity p where p.sku in :skus order by p.sku")
    List<ProdutoEntity> buscarParaAtualizar(@Param("skus") Collection<String> skus);

    List<ProdutoEntity> findAllByOrderBySku();
}
