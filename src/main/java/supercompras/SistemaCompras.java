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
    private final AvaliadorCotacao avaliador = new AvaliadorCotacao();

    public SistemaCompras(List<Mercado> mercados, PedidoRepositorio repo) {
        this.mercados = mercados;
        this.repo = repo;
    }

    public void receberLista(String compradorId, Map<String, Integer> itens) {
        registrarRecebimento(compradorId, itens);
        ValidadorEntrada.validarComprador(compradorId);
        Map<String, Integer> itensValidados = ValidadorEntrada.validarItens(itens);
        if (itensValidados == null) {
            return;
        }
        listas.put(compradorId, itensValidados);
    }

    private void registrarRecebimento(String compradorId, Map<String, Integer> itens) {
        System.out.println("Recebendo lista de " + LogSeguro.sanitizar(compradorId)
                + " com itens " + LogSeguro.sanitizar(String.valueOf(itens)));
    }

    // fecha a rodada: cota, compra e divide
    public ResultadoRodada fecharRodada() {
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
}
