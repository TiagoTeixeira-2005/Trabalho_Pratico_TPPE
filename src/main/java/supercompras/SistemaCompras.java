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
        if (listas.isEmpty()) {
            resultado.totalLote = Dinheiro.deCentavos(0);
            return;
        }

        Map<String, Map<String, BigDecimal>> quantidadesPorSku = new HashMap<>();
        Map<String, Map<String, BigDecimal>> valoresPorComprador = new HashMap<>();
        listas.forEach((compradorId, itens) -> {
            valoresPorComprador.put(compradorId, new HashMap<>());
            itens.forEach((sku, quantidade) -> quantidadesPorSku
                    .computeIfAbsent(sku, chave -> new HashMap<>())
                    .put(compradorId, BigDecimal.valueOf(quantidade)));
        });
        quantidadesPorSku.forEach((sku, quantidades) -> {
            BigDecimal quantidadeLote = quantidades.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal valorLinha = Dinheiro.arredondar(melhorPrecos.get(sku).multiply(quantidadeLote));
            RepartidorMaiorResto.repartir(valorLinha, quantidades).forEach((compradorId, valor) ->
                    valoresPorComprador.get(compradorId).put(sku, valor));
        });

        Map<String, BigDecimal> subtotais = new HashMap<>();
        valoresPorComprador.forEach((compradorId, valores) -> subtotais.put(compradorId,
                valores.values().stream().reduce(Dinheiro.deCentavos(0), BigDecimal::add)));
        Map<String, BigDecimal> fretes = RepartidorMaiorResto.repartir(Dinheiro.arredondar(freteLote), subtotais);

        String protocolo = resultado.getProtocolo();
        BigDecimal totalLote = Dinheiro.deCentavos(0);
        for (String compradorId : listas.keySet()) {
            Pedido pedido = new Pedido();
            pedido.setId(protocolo + "-" + compradorId);
            pedido.setCompradorId(compradorId);
            pedido.setMercado(vencedor.nome());
            pedido.setProtocolo(protocolo);
            pedido.setItens(listas.get(compradorId));
            pedido.setValoresPorSku(valoresPorComprador.get(compradorId));
            pedido.setSubtotal(subtotais.get(compradorId));
            pedido.setFrete(fretes.get(compradorId));
            pedido.setTotal(pedido.getSubtotal().add(pedido.getFrete()));

            totalLote = totalLote.add(pedido.getTotal());
            resultado.pedidos.add(pedido);
            repo.salvar(pedido);
        }

        resultado.totalLote = totalLote;
        resultado.pedidos.sort(Comparator.comparing(Pedido::getCompradorId,
                Comparator.nullsLast(Comparator.naturalOrder())));
    }
}
