package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.Test;

public class CaracterizacaoCompraTest {
    private static class RepoGravador implements PedidoRepositorio {
        final List<Pedido> salvos = new ArrayList<>();

        @Override
        public void salvar(Pedido pedido) {
            salvos.add(pedido);
        }

        @Override
        public List<Pedido> buscarPorComprador(String compradorId) {
            List<Pedido> encontrados = new ArrayList<>();
            for (Pedido p : salvos) {
                if (p.getCompradorId().equals(compradorId)) {
                    encontrados.add(p);
                }
            }
            return encontrados;
        }
    }

    private static void assertValor(String esperado, BigDecimal obtido) {
        assertEquals("valor esperado " + esperado + " mas foi " + obtido, 0,
                new BigDecimal(esperado).compareTo(obtido));
    }

    @Test
    public void legado_compraBemSucedida_umComprador() {
        MercadoFalso mercado = new MercadoFalso("Mercado A", Map.of("LEI-0001", new BigDecimal("2.50")),
                "1.00", "PROTO-1");
        RepoGravador repo = new RepoGravador();
        SistemaCompras sistema = new SistemaCompras(List.of(mercado), repo);
        sistema.receberLista("ana", Map.of("LEI-0001", 2));

        ResultadoRodada r = sistema.fecharRodada();

        assertEquals("Mercado A", r.getMercadoVencedor());
        assertEquals("PROTO-1", r.getProtocolo());
        assertValor("6.00", r.getTotalLote());
        assertEquals(1, r.getPedidos().size());

        Pedido p = r.getPedidos().get(0);
        assertEquals("PROTO-1-ana", p.getId());
        assertEquals("ana", p.getCompradorId());
        assertEquals("Mercado A", p.getMercado());
        assertEquals("PROTO-1", p.getProtocolo());
        assertEquals(Map.of("LEI-0001", 2), p.getItens());
        assertValor("5.00", p.getValoresPorSku().get("LEI-0001"));
        assertValor("5.00", p.getSubtotal());
        assertValor("1.00", p.getFrete());
        assertValor("6.00", p.getTotal());

        assertEquals(1, repo.salvos.size());
        assertEquals("PROTO-1-ana", repo.salvos.get(0).getId());
        assertThrows(IllegalStateException.class, sistema::fecharRodada);
    }
}
