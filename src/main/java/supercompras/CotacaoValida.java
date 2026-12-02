package supercompras;

import java.math.BigDecimal;
import java.util.Map;

record CotacaoValida(Mercado mercado, String nome, Map<String, BigDecimal> precos,
                     BigDecimal frete, BigDecimal total) {
}