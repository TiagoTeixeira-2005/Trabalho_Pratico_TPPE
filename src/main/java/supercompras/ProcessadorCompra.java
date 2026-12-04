package supercompras;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.logging.Level;
import java.util.logging.Logger;

final class ProcessadorCompra {

    private static final Logger LOG = Logger.getLogger(ProcessadorCompra.class.getName());

    CompraConfirmada comprar(List<CotacaoValida> cotacoes, Lote lote) {
        if (cotacoes.isEmpty()) {
            throw new SemCotacaoValidaException("nenhum mercado ofereceu cotação válida");
        }
        Map<String, Integer> itens = Collections.unmodifiableMap(new TreeMap<>(lote.itens()));
        Set<Mercado> tentados = Collections.newSetFromMap(new IdentityHashMap<>());
        List<Exception> falhas = new ArrayList<>();
        for (CotacaoValida cotacao : cotacoes) {
            Mercado mercado = cotacao.mercado();
            if (!tentados.add(mercado)) {
                continue;
            }
            String protocolo = null;
            try {
                protocolo = mercado.comprar(itens, precosDoLote(cotacao, itens));
            } catch (MercadoIndisponivelException | RuntimeException e) {
                falhas.add(e);
            }
            if (protocolo != null && !protocolo.isBlank()) {
                return new CompraConfirmada(cotacao, protocolo);
            }
            LOG.log(Level.WARNING, "Compra não confirmada por um mercado (tentativa {0} de {1})",
                    new Object[] {tentados.size(), cotacoes.size()});
        }
        CompraNaoRealizadaException erro = new CompraNaoRealizadaException(
                "nenhuma compra foi aceita após " + tentados.size() + " tentativa(s)");
        falhas.forEach(erro::addSuppressed);
        throw erro;
    }

    private static Map<String, BigDecimal> precosDoLote(CotacaoValida cotacao, Map<String, Integer> itens) {
        Map<String, BigDecimal> precos = new TreeMap<>();
        for (String sku : itens.keySet()) {
            BigDecimal preco = cotacao.precos().get(sku);
            if (preco != null) {
                precos.put(sku, preco);
            }
        }
        return Collections.unmodifiableMap(precos);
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