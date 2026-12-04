package supercompras;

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
    public void fecharRodada_semListasDevolveResultadoVazioNoLegado() {
        SistemaCompras sistema = criarSistema("1.00", "1.00");

        // Legado (RN-10): aceita a rodada sem listas e segue até confirmar a compra.
        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals(PROTOCOLO, resultado.getProtocolo());
        assertTrue(resultado.getPedidos().isEmpty());
        assertTrue(repositorio.tentativas.isEmpty());
    }

    @Test
    public void fecharRodada_comFalhaAoSalvarInterrompeGravacaoEMantemListasPendentes() {
        SistemaCompras sistema = criarSistema("1.00", "0.00");
        sistema.receberLista("ana", Map.of(SKU, 1));
        sistema.receberLista("bia", Map.of(SKU, 1));
        sistema.receberLista("caio", Map.of(SKU, 1));
        PersistenciaException falha = new PersistenciaException("Falha no repositório", null);
        repositorio.falhaNaSegundaTentativa = falha;

        // Legado (RN-10): propaga a falha original, pula Caio e tenta gravar Ana de novo na próxima rodada.
        assertSame(falha, assertThrows(PersistenciaException.class, sistema::fecharRodada));
        assertEquals(List.of("ana", "bia"), repositorio.tentativas);

        sistema.fecharRodada();

        assertEquals(List.of("ana", "bia", "ana", "bia", "caio"), repositorio.tentativas);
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
        Mercado mercado = new MercadoFalso("Mercado Teste",
                Map.of(SKU, new BigDecimal(preco)), frete, PROTOCOLO);
        return new SistemaCompras(List.of(mercado), repositorio);
    }

    private static void assertValor(String esperado, BigDecimal atual) {
        assertTrue("Esperado " + esperado + ", recebido " + atual,
                new BigDecimal(esperado).compareTo(atual) == 0);
    }

    private static class RepositorioGravador implements PedidoRepositorio {
        private final List<String> tentativas = new ArrayList<>();
        private PersistenciaException falhaNaSegundaTentativa;

        @Override
        public void salvar(Pedido pedido) {
            tentativas.add(pedido.getCompradorId());
            if (tentativas.size() == 2 && falhaNaSegundaTentativa != null) {
                throw falhaNaSegundaTentativa;
            }
        }

        @Override
        public List<Pedido> buscarPorComprador(String compradorId) {
            return List.of();
        }
    }
}
