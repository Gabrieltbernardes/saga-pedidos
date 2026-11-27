package io.github.gabrieltbernardes.saga.events;

/** Mensagem que não pôde ser lida como evento da saga (JSON malformado ou campo obrigatório ausente). */
public class EventoInvalidoException extends ErroPermanenteException {

    public EventoInvalidoException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
