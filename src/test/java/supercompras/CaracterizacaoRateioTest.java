package supercompras;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.Test;

public class CaracterizacaoRateioTest {
    private static final String SKU = "LEI-0001";
    private static final String PROTOCOLO = "PROTO-1";
    private final RepositorioGravador repositorio = new RepositorioGravador();

    @Test
    public void fecharRodada_rateiaFreteProporcionalAoSubtotalDeCadaPedido() {
        SistemaCompras sistema = criarSistema("1.00", "2.00");
        sistema.receberLista("ana", Map.of(SKU, 3));
        sistema.receberLista("bia", Map.of(SKU, 1));

        List<Pedido> pedidos = sistema.fecharRodada().getPedidos();

        assertEquals(2, pedidos.size());
        assertValor("1.50", pedidos.get(0).getFrete());
        assertValor("0.50", pedidos.get(1).getFrete());
    }

    @Test
    public void fecharRodada_destinaCentavoDeFreteAoMaiorRestoEPreservaTotalDoLote() {
        SistemaCompras sistema = criarSistema("1.00", "0.01");
        sistema.receberLista("ana", Map.of(SKU, 1));
        sistema.receberLista("bia", Map.of(SKU, 2));
        sistema.receberLista("caio", Map.of(SKU, 4));

        ResultadoRodada resultado = sistema.fecharRodada();
        List<Pedido> pedidos = resultado.getPedidos();

        assertEquals(3, pedidos.size());
        assertValor("0.00", pedidos.get(0).getFrete());
        assertValor("0.00", pedidos.get(1).getFrete());
        assertValor("0.01", pedidos.get(2).getFrete());
        BigDecimal totalPedidos = pedidos.stream()
                .map(Pedido::getTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertValor("7.01", resultado.getTotalLote());
        assertEquals(0, resultado.getTotalLote().compareTo(totalPedidos));
    }

    @Test
    public void fecharRodada_rateiaValorArredondadoDaLinhaDoSkuPeloMaiorResto() {
        SistemaCompras sistema = criarSistema("0.338", "0.00");
        sistema.receberLista("ana", Map.of(SKU, 1));
        sistema.receberLista("bia", Map.of(SKU, 2));

        ResultadoRodada resultado = sistema.fecharRodada();
        List<Pedido> pedidos = resultado.getPedidos();

        // A linha arredondada tem 101 centavos. Um terço tem o maior resto.
        assertEquals(2, pedidos.size());
        assertValor("0.34", pedidos.get(0).getValoresPorSku().get(SKU));
        assertValor("0.67", pedidos.get(1).getValoresPorSku().get(SKU));
        assertValor("1.01", resultado.getTotalLote());
    }

    @Test
    public void fecharRodada_desempataRestosPorCompradorEDistribuiCadaSkuSeparadamente() {
        String outroSku = "ARR-0001";
        Mercado mercado = new MercadoFalso("Mercado Teste",
                Map.of(SKU, new BigDecimal("0.335"), outroSku, new BigDecimal("1.00")),
                "0.00", PROTOCOLO);
        SistemaCompras sistema = new SistemaCompras(List.of(mercado), repositorio);
        sistema.receberLista("zoe", Map.of(SKU, 1));
        sistema.receberLista("bia", Map.of(outroSku, 1));
        sistema.receberLista("ana", Map.of(SKU, 1));

        ResultadoRodada resultado = sistema.fecharRodada();
        List<Pedido> pedidos = resultado.getPedidos();

        assertEquals(Map.of(SKU, new BigDecimal("0.34")), pedidos.get(0).getValoresPorSku());
        assertEquals(Map.of(outroSku, new BigDecimal("1.00")), pedidos.get(1).getValoresPorSku());
        assertEquals(Map.of(SKU, new BigDecimal("0.33")), pedidos.get(2).getValoresPorSku());
        assertValor("1.67", resultado.getTotalLote());
    }

    @Test
    public void fecharRodada_devolveValoresMonetariosComDuasCasasDecimais() {
        SistemaCompras sistema = criarSistema("2.50", "1.00");
        sistema.receberLista("ana", Map.of(SKU, 2));

        ResultadoRodada resultado = sistema.fecharRodada();
        Pedido pedido = resultado.getPedidos().get(0);

        assertEquals(new BigDecimal("5.00"), pedido.getValoresPorSku().get(SKU));
        assertEquals(new BigDecimal("5.00"), pedido.getSubtotal());
        assertEquals(new BigDecimal("1.00"), pedido.getFrete());
        assertEquals(new BigDecimal("6.00"), pedido.getTotal());
        assertEquals(new BigDecimal("6.00"), resultado.getTotalLote());
    }

    @Test
    public void fecharRodada_devolvePedidosOrdenadosPorCompradorComIdComposto() {
        SistemaCompras sistema = criarSistema("1.00", "0.00");
        sistema.receberLista("zoe", Map.of(SKU, 1));
        sistema.receberLista("ana", Map.of(SKU, 1));

        List<Pedido> pedidos = sistema.fecharRodada().getPedidos();

        assertEquals(List.of("ana", "zoe"), pedidos.stream().map(Pedido::getCompradorId).toList());
        assertEquals(List.of(PROTOCOLO + "-ana", PROTOCOLO + "-zoe"),
                pedidos.stream().map(Pedido::getId).toList());
    }

    @Test
    public void fecharRodada_usaNomeEFreteDaCotacaoConfirmada() {
        MercadoFalso mercado = new MercadoFalso("Mercado Teste",
                Map.of(SKU, new BigDecimal("1.00")), "1.00", PROTOCOLO) {
            @Override
            public String nome() {
                return chamadasComprar == 0 ? super.nome() : "Nome alterado";
            }
        };
        mercado.aoComprar(itens -> {
            mercado.aoCalcularFrete(lote -> {
                throw new MercadoIndisponivelException("Frete indisponível após a compra");
            });
            return PROTOCOLO;
        });
        SistemaCompras sistema = new SistemaCompras(List.of(mercado), repositorio);
        sistema.receberLista("ana", Map.of(SKU, 1));

        ResultadoRodada resultado = sistema.fecharRodada();
        Pedido pedido = resultado.getPedidos().get(0);

        assertEquals("Mercado Teste", resultado.getMercadoVencedor());
        assertEquals("Mercado Teste", pedido.getMercado());
        assertEquals(new BigDecimal("1.00"), pedido.getFrete());
        assertEquals(new BigDecimal("2.00"), resultado.getTotalLote());
        assertThrows(IllegalStateException.class, sistema::fecharRodada);
        assertEquals(1, mercado.chamadasFrete);
        assertEquals(1, mercado.chamadasComprar);
    }

    @Test
    public void fecharRodada_semListasFalhaAntesDeConsultarMercado() {
        MercadoFalso mercado = criarMercado("1.00", "1.00");
        SistemaCompras sistema = new SistemaCompras(List.of(mercado), repositorio);

        assertThrows(IllegalStateException.class, sistema::fecharRodada);
        assertEquals(0, mercado.chamadasCotar);
        assertEquals(0, mercado.chamadasFrete);
        assertEquals(0, mercado.chamadasComprar);
        assertTrue(repositorio.tentativas.isEmpty());
    }

    @Test
    public void fecharRodada_tentaSalvarTodosOsPedidosEAgregaFalhasComContexto() {
        SistemaCompras sistema = criarSistema("1.00", "0.00");
        sistema.receberLista("bia", Map.of(SKU, 1));
        sistema.receberLista("caio", Map.of(SKU, 1));
        sistema.receberLista("ana", Map.of(SKU, 1));
        sistema.receberLista("zoe", Map.of(SKU, 1));
        RuntimeException falhaAna = new IllegalStateException("Falha ao gravar Ana");
        PersistenciaException falhaBia = new PersistenciaException("Falha ao gravar Bia", null);
        repositorio.falhas = Map.of("ana", falhaAna, "bia", falhaBia);

        PersistenciaException erro = assertThrows(PersistenciaException.class, sistema::fecharRodada);

        assertEquals(List.of("ana", "bia", "caio", "zoe"), repositorio.tentativas);
        assertTrue(erro.getMessage().contains(PROTOCOLO));
        assertTrue(erro.getMessage().contains("Mercado Teste"));
        assertSame(falhaAna, erro.getCause());
        assertArrayEquals(new Throwable[]{falhaBia}, erro.getSuppressed());
    }

    @Test
    public void fecharRodada_falhaAoSalvarEncerraRodadaSemRepetirCompra() {
        MercadoFalso mercado = criarMercado("1.00", "0.00");
        SistemaCompras sistema = new SistemaCompras(List.of(mercado), repositorio);
        sistema.receberLista("ana", Map.of(SKU, 1));
        repositorio.falhas = Map.of("ana", new PersistenciaException("Falha no repositório", null));

        assertThrows(PersistenciaException.class, sistema::fecharRodada);
        assertThrows(IllegalStateException.class, sistema::fecharRodada);
        assertEquals(1, mercado.chamadasComprar);
        assertEquals(List.of("ana"), repositorio.tentativas);
    }

    @Test
    public void fecharRodada_limpaListasDepoisQueTodosOsPedidosSaoSalvos() {
        SistemaCompras sistema = criarSistema("1.00", "0.00");
        sistema.receberLista("ana", Map.of(SKU, 1));
        sistema.fecharRodada();

        sistema.receberLista("bia", Map.of(SKU, 1));
        ResultadoRodada novaRodada = sistema.fecharRodada();

        assertEquals(List.of("bia"), novaRodada.getPedidos().stream().map(Pedido::getCompradorId).toList());
        assertEquals(List.of("ana", "bia"), repositorio.tentativas);
    }

    private SistemaCompras criarSistema(String preco, String frete) {
        return new SistemaCompras(List.of(criarMercado(preco, frete)), repositorio);
    }

    private MercadoFalso criarMercado(String preco, String frete) {
        return new MercadoFalso("Mercado Teste",
                Map.of(SKU, new BigDecimal(preco)), frete, PROTOCOLO);
    }

    private static void assertValor(String esperado, BigDecimal atual) {
        assertTrue("Esperado " + esperado + ", recebido " + atual,
                new BigDecimal(esperado).compareTo(atual) == 0);
    }

    private static class RepositorioGravador implements PedidoRepositorio {
        private final List<String> tentativas = new ArrayList<>();
        private Map<String, RuntimeException> falhas = Map.of();

        @Override
        public void salvar(Pedido pedido) {
            tentativas.add(pedido.getCompradorId());
            RuntimeException falha = falhas.get(pedido.getCompradorId());
            if (falha != null) {
                throw falha;
            }
        }

        @Override
        public List<Pedido> buscarPorComprador(String compradorId) {
            return List.of();
        }
    }
}
