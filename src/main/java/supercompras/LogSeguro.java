package supercompras;

/**
 * Ponto único por onde passa todo valor externo antes de ir para o log (ID do comprador, itens da lista,
 * nome do mercado). Valores externos não são confiáveis: um "\n" dentro deles forja uma linha falsa no log
 * (log injection).
 *
 * Fase 2 (refatoração): só o esqueleto, com a assinatura combinada. Ainda devolve o texto sem mudança,
 * exatamente como o legado. A RN-11 entra na Fase 3, via TDD, trocando apenas o corpo de {@link #sanitizar}.
 */
final class LogSeguro {

    private LogSeguro() {
    }

    /**
     * RN-11: devolve o texto pronto para ir ao log.
     * Na Fase 3 vai trocar \n e \r por um caractere visível. Por enquanto devolve o texto sem mudança,
     * inclusive {@code null}, para a concatenação continuar imprimindo "null" como hoje.
     */
    static String sanitizar(String texto) {
        return texto;
    }
}
