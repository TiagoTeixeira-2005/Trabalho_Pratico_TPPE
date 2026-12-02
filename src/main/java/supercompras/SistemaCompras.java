package supercompras;

import java.math.BigDecimal;
import java.util.*;

/**
 * Compras coletivas de supermercado.
 * (código legado: funciona "na maioria dos casos")
 */
public class SistemaCompras {
    private final List<Mercado> mercados;
    private final PedidoRepositorio repo;
    private final Map<String, Map<String, Integer>> listas = new LinkedHashMap<>();
    static int contador = 0;

    public SistemaCompras(List<Mercado> mercados, PedidoRepositorio repo) {
        this.mercados = mercados;
        this.repo = repo;
    }

    // recebe a lista de um comprador
    public void receberLista(String compradorId, Map<String, Integer> itens) {
        System.out.println("Recebendo lista de " + compradorId + " com itens " + itens);
        if (itens == null) {
            return;
        }
        listas.put(compradorId, itens);
    }

    // fecha a rodada: cota, compra e divide
    public ResultadoRodada fecharRodada() {
        contador++;
        Map<String, Integer> lote = agruparLote();

        Mercado vencedor = null;
        Map<String, BigDecimal> melhorPrecos = null;
        CotacaoValida melhorCotacao = escolherVencedor(lote);
        if (melhorCotacao != null) {
            vencedor = melhorCotacao.mercado();
            melhorPrecos = melhorCotacao.precos();
        }

        String protocolo = new ProcessadorCompra().comprar(vencedor, lote, melhorPrecos);

        ResultadoRodada resultado = new ResultadoRodada();
        resultado.mercadoVencedor = vencedor.nome();
        resultado.protocolo = protocolo;

        BigDecimal freteLote = null;
        try {
            freteLote = vencedor.frete(lote);
        } catch (Exception e) {
        }
      
        fracionar(resultado, vencedor, melhorPrecos, freteLote);
        listas.clear();
        return resultado;
    }

    private void fracionar(ResultadoRodada resultado, Mercado vencedor,
                           Map<String, BigDecimal> melhorPrecos, BigDecimal freteLote) {
        String protocolo = resultado.getProtocolo();
        double totalLote = 0;
        for (String compradorId : listas.keySet()) {
            Map<String, Integer> itensComprador = listas.get(compradorId);
            Pedido pedido = new Pedido();
            pedido.setId(protocolo + "-" + compradorId);
            pedido.setCompradorId(compradorId);
            pedido.setMercado(vencedor.nome());
            pedido.setProtocolo(protocolo);
            pedido.setItens(itensComprador);

            double subtotal = 0;
            Map<String, BigDecimal> valoresPorSku = new HashMap<>();
            for (String sku : itensComprador.keySet()) {
                double valorSku = melhorPrecos.get(sku).doubleValue() * itensComprador.get(sku);
                valorSku = Math.round(valorSku * 100) / 100.0;
                valoresPorSku.put(sku, BigDecimal.valueOf(valorSku));
                subtotal += valorSku;
            }
            pedido.setValoresPorSku(valoresPorSku);
            pedido.setSubtotal(BigDecimal.valueOf(subtotal));

            double freteComprador = freteLote.doubleValue() / listas.size();
            pedido.setFrete(BigDecimal.valueOf(Math.round(freteComprador * 100) / 100.0));
            pedido.setTotal(BigDecimal.valueOf(Math.round((subtotal + freteComprador) * 100) / 100.0));

            totalLote += subtotal + freteComprador;
            resultado.pedidos.add(pedido);
            repo.salvar(pedido);
        }

        resultado.totalLote = BigDecimal.valueOf(Math.round(totalLote * 100) / 100.0);
    }

    private Map<String, Integer> agruparLote() {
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
        return lote;
    }

    private CotacaoValida escolherVencedor(Map<String, Integer> lote) {
        Mercado vencedor = null;
        double melhorTotal = 999999999;
        Map<String, BigDecimal> melhorPrecos = null;
        for (Mercado mercado : mercados) {
            double totalMercado = 0;
            Map<String, BigDecimal> precos = null;
            try {
                precos = mercado.cotarPrecosUnitarios(lote);
                for (String sku : lote.keySet()) {
                    BigDecimal precoUnitario = precos.get(sku);
                    if (precoUnitario == null) {
                        totalMercado += 0;
                    } else {
                        totalMercado += precoUnitario.doubleValue() * lote.get(sku);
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
            return null;
        }
        return new CotacaoValida(vencedor, null, melhorPrecos, null, BigDecimal.valueOf(melhorTotal));
    }
}
