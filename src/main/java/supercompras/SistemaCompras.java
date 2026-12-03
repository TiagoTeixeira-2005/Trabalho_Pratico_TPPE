package supercompras;

import java.math.BigDecimal;
import java.math.RoundingMode;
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
    private final AvaliadorCotacao avaliador = new AvaliadorCotacao();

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
        Lote lote = Lote.de(listas);

        Mercado vencedor = null;
        Map<String, BigDecimal> melhorPrecos = null;
        List<CotacaoValida> cotacoes = avaliador.avaliar(mercados, lote);
        if (!cotacoes.isEmpty()) {
            vencedor = cotacoes.get(0).mercado();
            melhorPrecos = cotacoes.get(0).precos();
        }

        String protocolo = new ProcessadorCompra().comprar(vencedor, lote.itens(), melhorPrecos);

        ResultadoRodada resultado = new ResultadoRodada();
        resultado.mercadoVencedor = vencedor.nome();
        resultado.protocolo = protocolo;

        BigDecimal freteLote = null;
        try {
            freteLote = vencedor.frete(lote.itens());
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
                long centavosSku = Math.round(valorSku * 100);
                valoresPorSku.put(sku, Dinheiro.deCentavos(centavosSku));
                subtotal += centavosSku / 100.0;
            }
            pedido.setValoresPorSku(valoresPorSku);
            pedido.setSubtotal(BigDecimal.valueOf(subtotal).setScale(2, RoundingMode.HALF_EVEN));

            double freteComprador = freteLote.doubleValue() / listas.size();
            pedido.setFrete(arredondarParaDuasCasas(freteComprador));
            pedido.setTotal(arredondarParaDuasCasas(subtotal + freteComprador));

            totalLote += subtotal + freteComprador;
            resultado.pedidos.add(pedido);
            repo.salvar(pedido);
        }

        resultado.totalLote = arredondarParaDuasCasas(totalLote);
        resultado.pedidos.sort(Comparator.comparing(Pedido::getCompradorId,
                Comparator.nullsLast(Comparator.naturalOrder())));
    }

    private static BigDecimal arredondarParaDuasCasas(double valor) {
        return Dinheiro.deCentavos(Math.round(valor * 100));
    }
}
