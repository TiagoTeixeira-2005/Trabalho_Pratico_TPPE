package supercompras;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

final class ProcessadorCompra {

    CompraConfirmada comprar(List<CotacaoValida> cotacoes, Lote lote) {
        throw new UnsupportedOperationException("RN-08 ainda não implementada");
    }

    String comprar(Mercado mercado, Map<String, Integer> lote, Map<String, BigDecimal> precos) {
        try {
            return mercado.comprar(lote, precos);
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }
}