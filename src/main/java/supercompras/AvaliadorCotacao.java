package supercompras;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

final class AvaliadorCotacao {

    private static final Logger LOG = Logger.getLogger(AvaliadorCotacao.class.getName());

    private static final BigDecimal PRECO_MINIMO = new BigDecimal("0.01");

    List<CotacaoValida> avaliar(List<Mercado> mercados, Lote lote) {
        List<CotacaoValida> cotacoes = new ArrayList<>();
        for (Mercado mercado : mercados) {
            String nome = null;
            try {
                nome = mercado.nome();
                Map<String, BigDecimal> precos = copiarPrecosDoLote(mercado.cotarPrecosUnitarios(lote.itens()), lote);
                BigDecimal frete = mercado.frete(lote.itens());
                if (!cotacaoValida(nome, precos, frete, lote)) {
                    registrarFalhaNaCotacao(nome);
                    continue;
                }
                BigDecimal subtotal = BigDecimal.ZERO;
                for (Map.Entry<String, Integer> item : lote.itens().entrySet()) {
                    BigDecimal totalLinha = Dinheiro.arredondar(
                            precos.get(item.getKey()).multiply(BigDecimal.valueOf(item.getValue())));
                    subtotal = subtotal.add(totalLinha);
                }
                BigDecimal total = subtotal.add(Dinheiro.arredondar(frete));
                cotacoes.add(new CotacaoValida(mercado, nome, precos, frete, total));
            } catch (MercadoIndisponivelException | RuntimeException e) {
                registrarFalhaNaCotacao(nome);
            }
        }
        cotacoes.sort(Comparator.comparing(CotacaoValida::total)
                .thenComparing(CotacaoValida::nome));
        return cotacoes;
    }

    private Map<String, BigDecimal> copiarPrecosDoLote(Map<String, BigDecimal> cotados, Lote lote) {
        Map<String, BigDecimal> precos = new HashMap<>();
        for (String sku : lote.itens().keySet()) {
            precos.put(sku, cotados.get(sku));
        }
        return Collections.unmodifiableMap(precos);
    }

    private boolean cotacaoValida(String nome, Map<String, BigDecimal> precos, BigDecimal frete, Lote lote) {
        if (nome == null || nome.isBlank() || frete == null || frete.signum() < 0) {
            return false;
        }
        for (String sku : lote.itens().keySet()) {
            BigDecimal preco = precos.get(sku);
            if (preco == null || preco.compareTo(PRECO_MINIMO) < 0) {
                return false;
            }
        }
        return true;
    }

    private void registrarFalhaNaCotacao(String nome) {
        LOG.warning("Falha na cotação do mercado " + LogSeguro.sanitizar(nome));
    }
}