package supercompras;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class ProcessadorCompra {

    CompraConfirmada comprar(List<CotacaoValida> cotacoes, Lote lote) {
        if (cotacoes.isEmpty()) {
            throw new SemCotacaoValidaException("nenhum mercado ofereceu cotação válida");
        }
        Set<Mercado> tentados = Collections.newSetFromMap(new IdentityHashMap<>());
        for (CotacaoValida cotacao : cotacoes) {
            Mercado mercado = cotacao.mercado();
            if (!tentados.add(mercado)) {
                continue;
            }
            String protocolo = null;
            try {
                protocolo = mercado.comprar(lote.itens(), cotacao.precos());
            } catch (MercadoIndisponivelException | RuntimeException e) {
                protocolo = null;
            }
            if (protocolo != null && !protocolo.isBlank()) {
                return new CompraConfirmada(cotacao, protocolo);
            }
        }
        throw new CompraNaoRealizadaException("nenhuma compra foi aceita");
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