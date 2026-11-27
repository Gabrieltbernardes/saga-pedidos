package io.github.gabrieltbernardes.saga.events;

/**
 * Erro que não se resolve tentando de novo (JSON inválido, pedido inexistente...).
 *
 * <p>O handler de erros do Kafka manda mensagens que lançam esta exceção direto para a DLT,
 * sem retry. Qualquer outra exceção é tratada como transitória e passa pelo backoff.
 */
public class ErroPermanenteException extends RuntimeException {

    public ErroPermanenteException(String mensagem) {
        super(mensagem);
    }

    public ErroPermanenteException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
