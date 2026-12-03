package supercompras;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

final class AvaliadorCotacao {

    private static final double TOTAL_SEM_COTACAO = 999999999;

    List<CotacaoValida> avaliar(List<Mercado> mercados, Lote lote) {
        Mercado vencedor = null;
        double melhorTotal = TOTAL_SEM_COTACAO;
        Map<String, BigDecimal> melhorPrecos = null;
        for (Mercado mercado : mercados) {
            double totalMercado = 0;
            Map<String, BigDecimal> precos = null;
            try {
                precos = mercado.cotarPrecosUnitarios(lote.itens());
                for (String sku : lote.itens().keySet()) {
                    BigDecimal precoUnitario = precos.get(sku);
                    if (precoUnitario == null) {
                        totalMercado += 0;
                    } else {
                        totalMercado += precoUnitario.doubleValue() * lote.itens().get(sku);
                    }
                }
                // frete a gente soma depois
            } catch (Throwable t) {
                System.out.println("erro no mercado " + mercado.nome());
                continue;
            }
            if (totalMercado < melhorTotal) {
                melhorTotal = totalMercado;
                vencedor = mercado;
                melhorPrecos = precos;
            }
        }
        if (vencedor == null) {
            return List.of();
        }
        return List.of(new CotacaoValida(vencedor, null, melhorPrecos, null, BigDecimal.valueOf(melhorTotal)));
    }
}
