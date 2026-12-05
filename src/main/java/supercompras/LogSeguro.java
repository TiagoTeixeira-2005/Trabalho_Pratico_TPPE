package supercompras;

/**
 * Ponto único por onde passa todo valor externo antes de ir para o log (ID do comprador, itens da lista,
 * nome do mercado). Valores externos não são confiáveis: um "\n" dentro deles forja uma linha falsa no log
 * (log injection).
 */
final class LogSeguro {

    private LogSeguro() {
    }

    /**
     * RN-11: devolve o texto pronto para ir ao log, sempre numa linha só.
     * Cada \r e \n vira a sequência visível "\r" ou "\n" (barra e letra): a tentativa de injeção continua
     * aparecendo no log, mas não quebra a linha. {@code null} continua {@code null}, e a concatenação imprime
     * "null".
     */
    static String sanitizar(String texto) {
        if (texto == null) {
            return null;
        }
        return texto.replace("\r", "\\r").replace("\n", "\\n");
    }
}
