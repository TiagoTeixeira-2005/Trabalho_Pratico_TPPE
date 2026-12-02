package supercompras;

import java.math.BigDecimal;
import java.util.Map;

final class ProcessadorCompra {

    String comprar(Mercado mercado, Map<String, Integer> lote, Map<String, BigDecimal> precos) {
        try {
            return mercado.comprar(lote, precos);
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }
}