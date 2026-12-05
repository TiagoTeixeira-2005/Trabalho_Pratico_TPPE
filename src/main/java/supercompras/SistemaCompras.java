package supercompras;

import java.math.BigDecimal;
import java.util.*;
import java.util.logging.Logger;

/**
 * Compras coletivas de supermercado.
 * (código legado: funciona "na maioria dos casos")
 */
public class SistemaCompras {
    private static final Logger LOG = Logger.getLogger(SistemaCompras.class.getName());

    private final List<Mercado> mercados;
    private final PedidoRepositorio repo;
    private final Map<String, Map<String, Integer>> listas = new LinkedHashMap<>();
    private final AvaliadorCotacao avaliador = new AvaliadorCotacao();

    public SistemaCompras(List<Mercado> mercados, PedidoRepositorio repo) {
        this.mercados = mercados;
        this.repo = repo;
    }

    public void receberLista(String compradorId, Map<String, Integer> itens) {
        try {
            ValidadorEntrada.validarComprador(compradorId);
            if (listas.containsKey(compradorId)) {
                throw new EntradaInvalidaException("comprador já enviou uma lista nesta rodada");
            }
            Map<String, Integer> itensValidados = ValidadorEntrada.validarItens(itens);
            listas.put(compradorId, itensValidados);
            registrarRecebimento(compradorId, itensValidados);
        } catch (EntradaInvalidaException rejeicao) {
            registrarRejeicao(rejeicao);
            throw rejeicao;
        }
    }

    /** Só chega aqui o que passou pela barricada; o detalhe fica em FINE, fora da saída padrão do console. */
    private void registrarRecebimento(String compradorId, Map<String, Integer> itens) {
        LOG.fine(() -> "Lista recebida de " + LogSeguro.sanitizar(compradorId) + " com " + itens.size() + " itens");
    }

    /** A mensagem da rejeição é sempre um texto fixo nosso, nunca a entrada bruta do comprador. */
    private void registrarRejeicao(EntradaInvalidaException rejeicao) {
        LOG.warning("Lista rejeitada: " + rejeicao.getMessage());
    }

    // fecha a rodada: cota, compra e divide
    public ResultadoRodada fecharRodada() {
        if (listas.isEmpty()) {
            throw new IllegalStateException("Não há listas pendentes para fechar a rodada");
        }
        Lote lote = Lote.de(listas);

        List<CotacaoValida> cotacoes = avaliador.avaliar(mercados, lote);
        CompraConfirmada compra = new ProcessadorCompra().comprar(cotacoes, lote);
        Mercado vencedor = compra.cotacao().mercado();
        Map<String, BigDecimal> melhorPrecos = compra.cotacao().precos();
        String protocolo = compra.protocolo();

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
        salvarPedidos(resultado);
        resultado.pedidos.sort(Comparator.comparing(Pedido::getCompradorId,
                Comparator.nullsLast(Comparator.naturalOrder())));
        return resultado;
    }

    private void fracionar(ResultadoRodada resultado, Mercado vencedor,
                           Map<String, BigDecimal> melhorPrecos, BigDecimal freteLote) {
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
        }

        resultado.totalLote = totalLote;
    }

    private void salvarPedidos(ResultadoRodada resultado) {
        PersistenciaException falhaPersistencia = null;
        for (Pedido pedido : resultado.pedidos) {
            try {
                repo.salvar(pedido);
            } catch (RuntimeException falha) {
                if (falhaPersistencia == null) {
                    falhaPersistencia = new PersistenciaException(
                            "Falha ao salvar pedidos da compra " + resultado.getProtocolo()
                                    + " no mercado " + resultado.getMercadoVencedor(), falha);
                } else {
                    falhaPersistencia.addSuppressed(falha);
                }
            }
        }
        if (falhaPersistencia != null) {
            throw falhaPersistencia;
        }
    }
}
