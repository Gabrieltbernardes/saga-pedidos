package io.github.gabrieltbernardes.saga.e2e;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Ponta a ponta: os três serviços, Kafka e Postgres de verdade, subidos pelo docker compose.
 *
 * <pre>
 * docker compose up -d --build --wait
 * ./mvnw -Pe2e -pl e2e-tests verify
 * </pre>
 */
class SagaE2ETest {

    private static final String ORDER = System.getProperty("e2e.order-url", "http://localhost:8081");
    private static final String INVENTORY = System.getProperty("e2e.inventory-url", "http://localhost:8082");

    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private static final ObjectMapper JSON = new ObjectMapper();

    @BeforeAll
    static void esperarStackNoAr() {
        await().atMost(Duration.ofMinutes(3)).pollInterval(Duration.ofSeconds(2)).ignoreExceptions()
                .until(() -> get(ORDER + "/actuator/health").path("status").asText().equals("UP")
                        && get(INVENTORY + "/actuator/health").path("status").asText().equals("UP"));
    }

    @Test
    void caminho_feliz_termina_confirmado_e_baixa_o_estoque() throws Exception {
        int antes = disponivel("TECLADO-01");

        String id = criarPedido("Ana", "TECLADO-01", 2, "150.00");

        JsonNode pedido = aguardarFinal(id);
        assertThat(pedido.path("status").asText()).isEqualTo("CONFIRMADO");
        assertThat(disponivel("TECLADO-01")).isEqualTo(antes - 2);
    }

    @Test
    void valor_acima_de_mil_dispara_a_compensacao_e_restaura_o_estoque() throws Exception {
        int antes = disponivel("MONITOR-01");

        String id = criarPedido("Ana", "MONITOR-01", 1, "1500.00");

        await().atMost(Duration.ofSeconds(60)).pollInterval(Duration.ofMillis(500)).untilAsserted(() -> {
            JsonNode pedido = get(ORDER + "/pedidos/" + id);
            assertThat(pedido.path("status").asText()).isEqualTo("CANCELADO");
            assertThat(pedido.path("motivoCancelamento").asText()).isEqualTo("PAGAMENTO_RECUSADO");
            assertThat(pedido.path("estoqueLiberado").asBoolean()).isTrue();
        });
        assertThat(disponivel("MONITOR-01")).isEqualTo(antes);
    }

    @Test
    void produto_sem_estoque_cancela_com_sem_estoque() throws Exception {
        String id = criarPedido("Ana", "CADEIRA-01", 1, "900.00");

        JsonNode pedido = aguardarFinal(id);
        assertThat(pedido.path("status").asText()).isEqualTo("CANCELADO");
        assertThat(pedido.path("motivoCancelamento").asText()).isEqualTo("SEM_ESTOQUE");
    }

    private static String criarPedido(String cliente, String sku, int quantidade, String preco) throws Exception {
        String corpo = """
                {"cliente":"%s","itens":[{"sku":"%s","quantidade":%d,"precoUnitario":%s}]}
                """.formatted(cliente, sku, quantidade, preco);
        HttpRequest request = HttpRequest.newBuilder(URI.create(ORDER + "/pedidos"))
                .header("Content-Type", "application/json")
                .header("X-Correlation-Id", "e2e-" + UUID.randomUUID())
                .POST(HttpRequest.BodyPublishers.ofString(corpo))
                .build();
        HttpResponse<String> resposta = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
        assertThat(resposta.statusCode()).as(resposta.body()).isEqualTo(202);
        return JSON.readTree(resposta.body()).path("id").asText();
    }

    private static JsonNode aguardarFinal(String id) {
        return await().atMost(Duration.ofSeconds(60)).pollInterval(Duration.ofMillis(500))
                .until(() -> get(ORDER + "/pedidos/" + id),
                        p -> p.path("status").asText().matches("CONFIRMADO|CANCELADO"));
    }

    private static int disponivel(String sku) throws Exception {
        return get(INVENTORY + "/estoque/" + sku).path("quantidadeDisponivel").asInt();
    }

    private static JsonNode get(String url) throws IOException, InterruptedException {
        HttpResponse<String> resposta = HTTP.send(HttpRequest.newBuilder(URI.create(url)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        return JSON.readTree(resposta.body());
    }
}
