package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.fail;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.Test;

public class ImutabilidadeDosObjetosDevolvidosTest {
    private static final String SKU = "LEI-0001";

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

    private static MercadoFalso mercado() {
        return new MercadoFalso("Mercado A", Map.of(SKU, new BigDecimal("2.50")), "1.00", "PROTO-1");
    }

    private static ResultadoRodada rodadaComUmComprador() {
        SistemaCompras sistema = new SistemaCompras(List.of(mercado()), new RepoGravador());
        sistema.receberLista("ana", Map.of(SKU, 2));
        return sistema.fecharRodada();
    }

    private static Pedido pedidoBuscadoNoBanco() throws Exception {
        String url = "jdbc:h2:mem:imut_" + UUID.randomUUID().toString().replace("-", "") + ";DB_CLOSE_DELAY=-1";
        try (Connection conexao = DriverManager.getConnection(url)) {
            PedidoRepositorioJdbc repositorio = new PedidoRepositorioJdbc(conexao);
            SistemaCompras sistema = new SistemaCompras(List.of(mercado()), repositorio);
            sistema.receberLista("ana", Map.of(SKU, 2));
            sistema.fecharRodada();
            return repositorio.buscarPorComprador("ana").get(0);
        }
    }

    @Test
    public void listaDePedidosDevolvidaNaoPodeSerLimpa() {
        ResultadoRodada resultado = rodadaComUmComprador();

        assertThrows(UnsupportedOperationException.class, () -> resultado.getPedidos().clear());
        assertEquals(1, resultado.getPedidos().size());
    }

    @Test
    public void listaDePedidosDevolvidaNaoAceitaInsercao() {
        ResultadoRodada resultado = rodadaComUmComprador();
        Pedido pedido = resultado.getPedidos().get(0);

        assertThrows(UnsupportedOperationException.class, () -> resultado.getPedidos().add(pedido));
    }

    @Test
    public void itensDoPedidoDevolvidoNaoPodemSerAlterados() {
        Pedido pedido = rodadaComUmComprador().getPedidos().get(0);

        assertThrows(UnsupportedOperationException.class, () -> pedido.getItens().put(SKU, 999));
        assertEquals(Map.of(SKU, 2), pedido.getItens());
    }

    @Test
    public void valoresPorSkuDoPedidoDevolvidoNaoPodemSerAlterados() {
        Pedido pedido = rodadaComUmComprador().getPedidos().get(0);

        assertThrows(UnsupportedOperationException.class,
                () -> pedido.getValoresPorSku().put(SKU, BigDecimal.ONE));
        assertEquals(1, pedido.getValoresPorSku().size());
    }

    @Test
    public void itensDoPedidoBuscadoNoBancoNaoPodemSerAlterados() throws Exception {
        Pedido pedido = pedidoBuscadoNoBanco();

        assertThrows(UnsupportedOperationException.class, () -> pedido.getItens().put(SKU, 999));
        assertEquals(Map.of(SKU, 2), pedido.getItens());
    }

    @Test
    public void valoresPorSkuDoPedidoBuscadoNoBancoNaoPodemSerAlterados() throws Exception {
        Pedido pedido = pedidoBuscadoNoBanco();

        assertThrows(UnsupportedOperationException.class,
                () -> pedido.getValoresPorSku().put(SKU, BigDecimal.ONE));
    }

    @Test
    public void resultadoRodadaNaoExpoeCamposPublicos() {
        assertEquals(0, ResultadoRodada.class.getFields().length);
    }

    @Test
    public void pedidoNaoExpoeSettersPublicos() {
        for (Method metodo : Pedido.class.getMethods()) {
            if (metodo.getName().startsWith("set")) {
                fail("setter público em Pedido: " + metodo.getName());
            }
        }
    }
}
