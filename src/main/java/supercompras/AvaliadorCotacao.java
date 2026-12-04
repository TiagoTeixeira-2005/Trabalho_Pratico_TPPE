package supercompras;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

final class AvaliadorCotacao {

    List<CotacaoValida> avaliar(List<Mercado> mercados, Lote lote) {
        List<CotacaoValida> cotacoes = new ArrayList<>();
        for (Mercado mercado : mercados) {
            try {
                Map<String, BigDecimal> precos = mercado.cotarPrecosUnitarios(lote.itens());
                BigDecimal frete = mercado.frete(lote.itens());
                if (!cotacaoValida(precos, lote)) {
                    registrarFalhaNaCotacao(mercado);
                    continue;
                }
                BigDecimal subtotal = BigDecimal.ZERO;
                for (Map.Entry<String, Integer> item : lote.itens().entrySet()) {
                    BigDecimal totalLinha = Dinheiro.arredondar(
                            precos.get(item.getKey()).multiply(BigDecimal.valueOf(item.getValue())));
                    subtotal = subtotal.add(totalLinha);
                }
                BigDecimal total = subtotal.add(frete);
                cotacoes.add(new CotacaoValida(mercado, mercado.nome(), precos, frete, total));
            } catch (MercadoIndisponivelException | RuntimeException e) {
                registrarFalhaNaCotacao(mercado);
            }
        }
        cotacoes.sort(Comparator.comparing(CotacaoValida::total)
                .thenComparing(CotacaoValida::nome));
        return cotacoes;
    }

    private boolean cotacaoValida(Map<String, BigDecimal> precos, Lote lote) {
        for (String sku : lote.itens().keySet()) {
            if (precos.get(sku) == null) {
                return false;
            }
        }
        return true;
    }

    private void registrarFalhaNaCotacao(Mercado mercado) {
        System.out.println("erro no mercado " + mercado.nome());
    }
}