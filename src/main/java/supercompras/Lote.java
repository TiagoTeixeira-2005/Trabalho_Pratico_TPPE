package supercompras;

import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

final class Lote {
    private final Map<String, Integer> itens;

    private Lote(Map<String, Integer> itens) {
        this.itens = itens;
    }

    static Lote de(Map<String, Map<String, Integer>> listas) {
        Map<String, Integer> lote = new TreeMap<>();
        for (String compradorId : listas.keySet()) {
            Map<String, Integer> itensComprador = listas.get(compradorId);
            for (String sku : itensComprador.keySet()) {
                if (lote.containsKey(sku)) {
                    lote.put(sku, lote.get(sku) + itensComprador.get(sku));
                } else {
                    lote.put(sku, itensComprador.get(sku));
                }
            }
        }
        return new Lote(Collections.unmodifiableMap(lote));
    }

    Map<String, Integer> itens() {
        return itens;
    }
}
