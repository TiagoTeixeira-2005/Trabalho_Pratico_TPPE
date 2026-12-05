package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.Test;

public class FecharRodadaCompraTest {
    private static final String SKU = "LEI-0001";
    private static final Map<String, BigDecimal> PRECOS = Map.of(SKU, new BigDecimal("2.50"));

    private static class RepoGravador implements PedidoRepositorio {
        final List<Pedido> salvos = new ArrayList<>();

        @Override
        public void salvar(Pedido pedido) {
            salvos.add(pedido);
        }

        @Override
        public List<Pedido> buscarPorComprador(String compradorId) {
            return List.of();
        }
    }

    private final RepoGravador repo = new RepoGravador();

    private MercadoFalso mercado(String protocolo) {
        return new MercadoFalso("Mercado A", PRECOS, "1.00", protocolo);
    }

    private SistemaCompras sistemaCom(Mercado... mercados) {
        SistemaCompras sistema = new SistemaCompras(List.of(mercados), repo);
        sistema.receberLista("ana", Map.of(SKU, 2));
        return sistema;
    }

    private void assertListaDeAnaContinuaPendente(SistemaCompras sistema) {
        ResultadoRodada nova = sistema.fecharRodada();

        assertEquals(1, nova.getPedidos().size());
        assertEquals("PROTO-1-ana", nova.getPedidos().get(0).getId());
    }

    @Test
    public void semNenhumMercado_lancaSemCotacaoValidaException() {
        SistemaCompras sistema = sistemaCom();

        assertThrows(SemCotacaoValidaException.class, sistema::fecharRodada);

        assertTrue(repo.salvos.isEmpty());
    }

    @Test
    public void semCotacaoValida_lancaSemCotacaoValidaExceptionEMantemListasPendentes() {
        MercadoFalso mercado = mercado("PROTO-1");
        mercado.aoCotar(itens -> {
            throw new MercadoIndisponivelException("fora do ar");
        });
        SistemaCompras sistema = sistemaCom(mercado);

        assertThrows(SemCotacaoValidaException.class, sistema::fecharRodada);

        assertEquals(0, mercado.chamadasComprar);
        assertTrue(repo.salvos.isEmpty());
        mercado.aoCotar(itens -> PRECOS);
        assertListaDeAnaContinuaPendente(sistema);
    }

    @Test
    public void compraRecusada_lancaCompraNaoRealizadaExceptionEMantemListasPendentes() {
        MercadoFalso mercado = mercado("PROTO-1");
        mercado.aoComprar(itens -> {
            throw new MercadoIndisponivelException("fora do ar");
        });
        SistemaCompras sistema = sistemaCom(mercado);

        assertThrows(CompraNaoRealizadaException.class, sistema::fecharRodada);

        assertTrue(repo.salvos.isEmpty());
        mercado.aoComprar(itens -> "PROTO-1");
        assertListaDeAnaContinuaPendente(sistema);
    }

    @Test
    public void protocoloNulo_naoEAceitoEMantemListasPendentes() {
        MercadoFalso mercado = mercado(null);
        SistemaCompras sistema = sistemaCom(mercado);

        assertThrows(CompraNaoRealizadaException.class, sistema::fecharRodada);

        assertTrue(repo.salvos.isEmpty());
        mercado.aoComprar(itens -> "PROTO-1");
        assertListaDeAnaContinuaPendente(sistema);
    }

    @Test
    public void protocoloEmBranco_naoEAceito() {
        SistemaCompras sistema = sistemaCom(mercado("   "));

        assertThrows(CompraNaoRealizadaException.class, sistema::fecharRodada);

        assertTrue(repo.salvos.isEmpty());
    }

    @Test
    public void runtimeExceptionNaCompra_naoEAceita() {
        MercadoFalso mercado = mercado("PROTO-1");
        mercado.aoComprar(itens -> {
            throw new IllegalStateException("erro inesperado");
        });
        SistemaCompras sistema = sistemaCom(mercado);

        assertThrows(CompraNaoRealizadaException.class, sistema::fecharRodada);

        assertTrue(repo.salvos.isEmpty());
    }

    @Test
    public void errorDoMercadoNaCompra_propagaEMantemListasPendentes() {
        MercadoFalso mercado = mercado("PROTO-1");
        mercado.aoComprar(itens -> {
            throw new OutOfMemoryError("falha grave");
        });
        SistemaCompras sistema = sistemaCom(mercado);

        assertThrows(OutOfMemoryError.class, sistema::fecharRodada);

        assertTrue(repo.salvos.isEmpty());
        mercado.aoComprar(itens -> "PROTO-1");
        assertListaDeAnaContinuaPendente(sistema);
    }
}
