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
                BigDecimal subtotal = BigDecimal.ZERO;
                for (Map.Entry<String, Integer> item : lote.itens().entrySet()) {
                    BigDecimal precoUnitario = precos.get(item.getKey());
                    if (precoUnitario != null) {
                        BigDecimal totalLinha = Dinheiro.arredondar(
                                precoUnitario.multiply(BigDecimal.valueOf(item.getValue())));
                        subtotal = subtotal.add(totalLinha);
                    }
                }
                BigDecimal frete = mercado.frete(lote.itens());
                BigDecimal total = subtotal.add(frete);
                cotacoes.add(new CotacaoValida(mercado, mercado.nome(), precos, frete, total));
            } catch (Throwable t) {
                registrarFalhaNaCotacao(mercado);
            }
        }
        cotacoes.sort(Comparator.comparing(CotacaoValida::total)
                .thenComparing(CotacaoValida::nome));
        return cotacoes;
    }

    private void registrarFalhaNaCotacao(Mercado mercado) {
        System.out.println("erro no mercado " + LogSeguro.sanitizar(mercado.nome()));
    }
}