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
    public void fecharRodada_divideFreteIgualmenteMesmoComSubtotaisDiferentes() {
        SistemaCompras sistema = criarSistema("1.00", "2.00");
        sistema.receberLista("ana", Map.of(SKU, 3));
        sistema.receberLista("bia", Map.of(SKU, 1));

        List<Pedido> pedidos = sistema.fecharRodada().getPedidos();

        // Legado (RN-07): o frete ignora a proporção dos subtotais.
        for (Pedido pedido : pedidos) {
            assertValor("1.00", pedido.getFrete());
        }
        assertEquals(2, pedidos.size());
    }

    @Test
    public void fecharRodada_perdeCentavoAoArredondarFretePorComprador() {
        SistemaCompras sistema = criarSistema("1.00", "0.01");
        sistema.receberLista("ana", Map.of(SKU, 1));
        sistema.receberLista("bia", Map.of(SKU, 1));
        sistema.receberLista("caio", Map.of(SKU, 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        // Legado (RN-07): cada terço vira zero e a soma dos pedidos perde um centavo.
        BigDecimal totalPedidos = resultado.getPedidos().stream()
                .map(Pedido::getTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertValor("3.00", totalPedidos);
        assertValor("3.01", resultado.getTotalLote());
    }

    @Test
    public void fecharRodada_arredondaCadaCompradorAntesDeSomarValoresDoSku() {
        SistemaCompras sistema = criarSistema("0.334", "0.00");
        sistema.receberLista("ana", Map.of(SKU, 1));
        sistema.receberLista("bia", Map.of(SKU, 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        // Legado (RN-07): duas parcelas de 0,33 substituem a linha de 0,668, que arredondaria para 0,67.
        assertEquals(2, resultado.getPedidos().size());
        for (Pedido pedido : resultado.getPedidos()) {
            assertValor("0.33", pedido.getValoresPorSku().get(SKU));
        }
        assertValor("0.66", resultado.getTotalLote());
    }

    @Test
    public void fecharRodada_devolveValoresMonetariosComUmaCasaDecimalNoLegado() {
        SistemaCompras sistema = criarSistema("2.50", "1.00");
        sistema.receberLista("ana", Map.of(SKU, 2));

        ResultadoRodada resultado = sistema.fecharRodada();
        Pedido pedido = resultado.getPedidos().get(0);

        // Legado (RN-09): equals compara tanto o valor quanto a escala do BigDecimal.
        assertEquals(new BigDecimal("5.0"), pedido.getValoresPorSku().get(SKU));
        assertEquals(new BigDecimal("5.0"), pedido.getSubtotal());
        assertEquals(new BigDecimal("1.0"), pedido.getFrete());
        assertEquals(new BigDecimal("6.0"), pedido.getTotal());
        assertEquals(new BigDecimal("6.0"), resultado.getTotalLote());
    }

    @Test
    public void fecharRodada_devolvePedidosNaOrdemDeChegadaComIdComposto() {
        SistemaCompras sistema = criarSistema("1.00", "0.00");
        sistema.receberLista("zoe", Map.of(SKU, 1));
        sistema.receberLista("ana", Map.of(SKU, 1));

        List<Pedido> pedidos = sistema.fecharRodada().getPedidos();

        // Legado (RN-09): mantém a ordem de chegada; a composição dos IDs já está correta.
        assertEquals(List.of("zoe", "ana"), pedidos.stream().map(Pedido::getCompradorId).toList());
        assertEquals(List.of(PROTOCOLO + "-zoe", PROTOCOLO + "-ana"),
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
