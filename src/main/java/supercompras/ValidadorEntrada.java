package supercompras;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Barricada da entrada de {@link SistemaCompras#receberLista}: tudo o que vem do comprador passa por aqui
 * antes de ser guardado. Implementa a RN-01 (ID do comprador) e a RN-02 (conteúdo da lista).
 */
final class ValidadorEntrada {

    private ValidadorEntrada() {
    }

    /**
     * RN-01: o identificador do comprador é válido?
     * O texto inteiro tem de casar com a regex: {@code matches()}, e não {@code find()}, para que um "\n"
     * no fim não passe. {@code [0-9]} só aceita dígitos ASCII.
     * Fica separado de {@link #validarComprador} para a dupla D reutilizar em {@code buscarPorComprador}.
     */
    static boolean compradorValido(String compradorId) {
        return compradorId != null && compradorId.matches("[a-z0-9][a-z0-9_.-]{2,29}");
    }

    /** Barricada da RN-01: lança {@link EntradaInvalidaException} se o ID for inválido. A mensagem não traz o ID. */
    static void validarComprador(String compradorId) {
        if (!compradorValido(compradorId)) {
            throw new EntradaInvalidaException("identificador do comprador inválido");
        }
    }

    /**
     * Barricada da RN-02: lança {@link EntradaInvalidaException} se a lista for inválida e devolve o mapa que
     * deve ser guardado. Fail fast: mapa, SKU ou quantidade nulos são barrados aqui, e não viram
     * NullPointerException no fecharRodada. A mensagem não traz o SKU nem a quantidade.
     *
     * Cópia defensiva: o mapa do chamador é lido uma única vez, na cópia, e só a cópia é validada e devolvida
     * (sem modificação possível). Assim, alterar o mapa depois, ou um mapa que muda entre leituras, não muda
     * o que foi guardado. A cópia usa LinkedHashMap, que aceita nulos e mantém a ordem; Map.copyOf lançaria
     * NullPointerException antes de os nulos serem rejeitados.
     */
    static Map<String, Integer> validarItens(Map<String, Integer> itens) {
        if (itens == null) {
            throw new EntradaInvalidaException("lista de compras inválida");
        }
        Map<String, Integer> copia = new LinkedHashMap<>(itens);
        if (copia.isEmpty() || copia.size() > 20) {
            throw new EntradaInvalidaException("lista de compras inválida");
        }
        for (Map.Entry<String, Integer> item : copia.entrySet()) {
            if (!skuValido(item.getKey()) || !quantidadeValida(item.getValue())) {
                throw new EntradaInvalidaException("lista de compras inválida");
            }
        }
        return Collections.unmodifiableMap(copia);
    }

    private static boolean skuValido(String sku) {
        return sku != null && sku.matches("[A-Z]{3}-[0-9]{4}");
    }

    private static boolean quantidadeValida(Integer quantidade) {
        return quantidade != null && quantidade >= 1 && quantidade <= 999;
    }
}
