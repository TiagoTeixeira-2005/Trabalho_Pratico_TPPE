package supercompras;

import java.util.Map;

/**
 * Barricada da entrada de {@link SistemaCompras#receberLista}: tudo o que vem do comprador passa por aqui
 * antes de ser guardado.
 *
 * Fase 2 (refatoração): só o esqueleto, com as assinaturas combinadas. Ainda aceita tudo, exatamente como
 * o legado. As regras RN-01 e RN-02 entram na Fase 3, via TDD, trocando apenas os corpos.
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
     * Por enquanto devolve o próprio mapa recebido, sem cópia.
     */
    static Map<String, Integer> validarItens(Map<String, Integer> itens) {
        if (itens == null || itens.isEmpty() || itens.size() > 20) {
            throw new EntradaInvalidaException("lista de compras inválida");
        }
        for (Map.Entry<String, Integer> item : itens.entrySet()) {
            if (!skuValido(item.getKey()) || !quantidadeValida(item.getValue())) {
                throw new EntradaInvalidaException("lista de compras inválida");
            }
        }
        return itens;
    }

    private static boolean skuValido(String sku) {
        return sku != null && sku.matches("[A-Z]{3}-[0-9]{4}");
    }

    private static boolean quantidadeValida(Integer quantidade) {
        return quantidade != null && quantidade >= 1 && quantidade <= 999;
    }
}
