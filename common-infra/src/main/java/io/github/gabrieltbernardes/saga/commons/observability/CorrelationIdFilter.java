package io.github.gabrieltbernardes.saga.commons.observability;

import io.github.gabrieltbernardes.saga.events.SagaHeaders;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Lê o {@code X-Correlation-Id} da requisição (ou gera um), coloca no MDC e devolve no cabeçalho da resposta.
 * A partir daí o id segue nos eventos e no cabeçalho Kafka {@code correlationId}.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationIdFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String recebido = request.getHeader(SagaHeaders.HTTP_CORRELATION_ID);
        String correlationId = Correlacao.valido(recebido) ? recebido : Correlacao.novo();

        Correlacao.definir(correlationId);
        response.setHeader(SagaHeaders.HTTP_CORRELATION_ID, correlationId);
        try {
            chain.doFilter(request, response);
        } finally {
            Correlacao.limpar();
        }
    }
}
