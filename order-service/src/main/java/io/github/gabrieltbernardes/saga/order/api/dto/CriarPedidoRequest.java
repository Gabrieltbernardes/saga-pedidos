package io.github.gabrieltbernardes.saga.order.api.dto;

import io.github.gabrieltbernardes.saga.order.domain.ItemPedido;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public record CriarPedidoRequest(
        @NotBlank @Size(max = 120) String cliente,
        @NotEmpty @Size(max = 50) List<@Valid @NotNull Item> itens) {

    public record Item(
            @NotBlank @Size(max = 50) String sku,
            @NotNull @Min(1) @Max(1000) Integer quantidade,
            @NotNull @DecimalMin(value = "0.01") @Digits(integer = 10, fraction = 2) BigDecimal precoUnitario) {

        ItemPedido paraDominio() {
            return new ItemPedido(sku, quantidade, precoUnitario);
        }
    }

    public List<ItemPedido> itensDominio() {
        return itens.stream().map(Item::paraDominio).toList();
    }
}
