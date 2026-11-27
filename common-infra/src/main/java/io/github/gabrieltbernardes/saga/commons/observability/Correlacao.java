package io.github.gabrieltbernardes.saga.commons.observability;

import org.slf4j.MDC;

import java.util.UUID;
import java.util.regex.Pattern;

/** Acesso ao correlationId corrente, guardado no MDC para aparecer em todas as linhas de log. */
public final class Correlacao {

    public static final String MDC_KEY = "correlationId";

    /** Aceita só caracteres seguros para não abrir espaço para injeção de linhas no log. */
    private static final Pattern FORMATO_VALIDO = Pattern.compile("[A-Za-z0-9._:-]{1,100}");

    private Correlacao() {
    }

    public static String atual() {
        String valor = MDC.get(MDC_KEY);
        return valor != null ? valor : novo();
    }

    public static String novo() {
        return "req-" + UUID.randomUUID();
    }

    public static boolean valido(String valor) {
        return valor != null && FORMATO_VALIDO.matcher(valor).matches();
    }

    public static void definir(String valor) {
        MDC.put(MDC_KEY, valor);
    }

    public static void limpar() {
        MDC.remove(MDC_KEY);
    }
}
