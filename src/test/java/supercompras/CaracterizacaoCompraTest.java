package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

public class CaracterizacaoCompraTest {
    private static class MercadoStub implements Mercado {
        final String nome;
        final Map<String, BigDecimal> precos;
        final BigDecimal frete;
        String protocolo;
        Exception falhaNaCompra;
        boolean cotacaoFalha;
        int chamadasComprar = 0;

        MercadoStub(String nome, Map<String, BigDecimal> precos, String frete) {
            this.nome = nome;
            this.precos = precos;
            this.frete = new BigDecimal(frete);
        }

        @Override
        public String nome() {
            return nome;
        }

        @Override
        public Map<String, BigDecimal> cotarPrecosUnitarios(Map<String, Integer> itens)
                throws MercadoIndisponivelException {
            if (cotacaoFalha) {
                throw new MercadoIndisponivelException("cotação indisponível em " + nome);
            }
            return precos;
        }

        @Override
        public BigDecimal frete(Map<String, Integer> itens) throws MercadoIndisponivelException {
            return frete;
        }

        @Override
        public String comprar(Map<String, Integer> itens, Map<String, BigDecimal> precosUnitarios)
                throws MercadoIndisponivelException {
            chamadasComprar++;
            if (falhaNaCompra instanceof MercadoIndisponivelException) {
                throw (MercadoIndisponivelException) falhaNaCompra;
            }
            if (falhaNaCompra instanceof RuntimeException) {
                throw (RuntimeException) falhaNaCompra;
            }
            return protocolo;
        }
    }

    private static class RepoGravador implements PedidoRepositorio {
        final List<Pedido> salvos = new ArrayList<>();

        @Override
        public void salvar(Pedido pedido) {
            salvos.add(pedido);
        }

        @Override
        public List<Pedido> buscarPorComprador(String compradorId) {
            List<Pedido> r = new ArrayList<>();
            for (Pedido p : salvos) {
                if (p.getCompradorId().equals(compradorId)) {
                    r.add(p);
                }
            }
            return r;
        }
    }

    private static Map<String, BigDecimal> precos(String... skuEPreco) {
        Map<String, BigDecimal> m = new HashMap<>();
        for (int i = 0; i < skuEPreco.length; i += 2) {
            m.put(skuEPreco[i], new BigDecimal(skuEPreco[i + 1]));
        }
        return m;
    }

    private static Map<String, Integer> itens(Object... skuEQtd) {
        Map<String, Integer> m = new HashMap<>();
        for (int i = 0; i < skuEQtd.length; i += 2) {
            m.put((String) skuEQtd[i], (Integer) skuEQtd[i + 1]);
        }
        return m;
    }

    private static void assertValor(String esperado, BigDecimal obtido) {
        assertEquals("valor esperado " + esperado + " mas foi " + obtido, 0,
                new BigDecimal(esperado).compareTo(obtido));
    }

    @Test
    public void legado_protocoloNullEAceitoEARodadaProssegue() {
        MercadoStub mercado = new MercadoStub("Mercado A", precos("LEI-0001", "2.50"), "1.00");
        mercado.protocolo = null;
        RepoGravador repo = new RepoGravador();
        SistemaCompras sistema = new SistemaCompras(List.of(mercado), repo);
        sistema.receberLista("ana", itens("LEI-0001", 2));
        ResultadoRodada r = sistema.fecharRodada();
        assertEquals(1, mercado.chamadasComprar);
        assertEquals("Mercado A", r.getMercadoVencedor());
        assertNull("protocolo null passa sem ser rejeitado", r.getProtocolo());
        assertEquals(1, r.getPedidos().size());
        assertNull(r.getPedidos().get(0).getProtocolo());
        assertEquals("null-ana", r.getPedidos().get(0).getId());
        assertEquals("o pedido é persistido mesmo sem protocolo", 1, repo.salvos.size());
        assertTrue("a rodada é encerrada: nova chamada não encontra listas", sistema.fecharRodada().getPedidos().isEmpty());
    }

    @Test
    public void legado_semCotacaoValida_terminaEmNullPointerException() {
        MercadoStub mercado = new MercadoStub("Mercado A", precos("LEI-0001", "2.50"), "1.00");
        mercado.cotacaoFalha = true;
        RepoGravador repo = new RepoGravador();
        SistemaCompras sistema = new SistemaCompras(List.of(mercado), repo);
        sistema.receberLista("ana", itens("LEI-0001", 2));
        assertThrows(NullPointerException.class, sistema::fecharRodada);
        assertEquals("nenhuma compra foi tentada", 0, mercado.chamadasComprar);
        assertTrue("nada foi persistido", repo.salvos.isEmpty());
        mercado.cotacaoFalha = false;
        mercado.protocolo = "PROTO-1";
        ResultadoRodada nova = sistema.fecharRodada();
        assertEquals("a lista de ana continuou pendente", 1, nova.getPedidos().size());
        assertEquals("PROTO-1-ana", nova.getPedidos().get(0).getId());
    }

    @Test
    public void legado_semNenhumMercado_terminaEmNullPointerException() {
        RepoGravador repo = new RepoGravador();
        SistemaCompras sistema = new SistemaCompras(new ArrayList<Mercado>(), repo);
        sistema.receberLista("ana", itens("LEI-0001", 2));
        assertThrows(NullPointerException.class, sistema::fecharRodada);
        assertTrue(repo.salvos.isEmpty());
    }

    @Test
    public void legado_semCotacaoValida_naoLancaSemCotacaoValidaException() {
        MercadoStub mercado = new MercadoStub("Mercado A", precos("LEI-0001", "2.50"), "1.00");
        mercado.cotacaoFalha = true;
        SistemaCompras sistema = new SistemaCompras(List.of(mercado), new RepoGravador());
        sistema.receberLista("ana", itens("LEI-0001", 2));
        RuntimeException e = assertThrows(RuntimeException.class, sistema::fecharRodada);
        assertEquals(NullPointerException.class, e.getClass());
    }

    @Test
    public void legado_compraFalha_geraProtocoloNullEPedidoNullAna() {
        MercadoStub mercado = new MercadoStub("Mercado A", precos("LEI-0001", "2.50"), "1.00");
        mercado.falhaNaCompra = new MercadoIndisponivelException("mercado fora do ar");
        RepoGravador repo = new RepoGravador();
        SistemaCompras sistema = new SistemaCompras(List.of(mercado), repo);
        sistema.receberLista("ana", itens("LEI-0001", 2));
        ResultadoRodada r = sistema.fecharRodada();
        assertEquals(1, mercado.chamadasComprar);
        assertNull(r.getProtocolo());
        assertEquals(1, r.getPedidos().size());
        Pedido p = r.getPedidos().get(0);
        assertEquals("null-ana", p.getId());
        assertNull(p.getProtocolo());
        assertEquals("Mercado A", p.getMercado());
        assertEquals("pedido de compra que falhou é persistido", 1, repo.salvos.size());
        assertEquals("null-ana", repo.salvos.get(0).getId());
        assertTrue("a rodada é encerrada mesmo sem compra", sistema.fecharRodada().getPedidos().isEmpty());
    }

    @Test
    public void legado_compraLancaRuntimeException_tambemViraProtocoloNull() {
        MercadoStub mercado = new MercadoStub("Mercado A", precos("LEI-0001", "2.50"), "1.00");
        mercado.falhaNaCompra = new IllegalStateException("erro inesperado");
        RepoGravador repo = new RepoGravador();
        SistemaCompras sistema = new SistemaCompras(List.of(mercado), repo);
        sistema.receberLista("ana", itens("LEI-0001", 2));
        ResultadoRodada r = sistema.fecharRodada();
        assertNull(r.getProtocolo());
        assertEquals("null-ana", r.getPedidos().get(0).getId());
        assertEquals(1, repo.salvos.size());
    }

    @Test
    public void legado_compraFalha_naoTentaOutroMercado() {
        MercadoStub barato = new MercadoStub("Barato", precos("LEI-0001", "2.00"), "1.00");
        barato.falhaNaCompra = new MercadoIndisponivelException("falhou");
        MercadoStub caro = new MercadoStub("Caro", precos("LEI-0001", "3.00"), "1.00");
        caro.protocolo = "PROTO-CARO";
        RepoGravador repo = new RepoGravador();
        SistemaCompras sistema = new SistemaCompras(List.of(barato, caro), repo);
        sistema.receberLista("ana", itens("LEI-0001", 2));
        ResultadoRodada r = sistema.fecharRodada();
        assertEquals(1, barato.chamadasComprar);
        assertEquals("o segundo mercado nunca é tentado", 0, caro.chamadasComprar);
        assertEquals("Barato", r.getMercadoVencedor());
        assertNull(r.getProtocolo());
        assertEquals("null-ana", r.getPedidos().get(0).getId());
    }

    @Test
    public void legado_compraBemSucedida_umComprador() {
        MercadoStub mercado = new MercadoStub("Mercado A", precos("LEI-0001", "2.50"), "1.00");
        mercado.protocolo = "PROTO-1";
        RepoGravador repo = new RepoGravador();
        SistemaCompras sistema = new SistemaCompras(List.of(mercado), repo);
        sistema.receberLista("ana", itens("LEI-0001", 2));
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
        assertEquals(itens("LEI-0001", 2), p.getItens());
        assertValor("5.00", p.getValoresPorSku().get("LEI-0001"));
        assertValor("5.00", p.getSubtotal());
        assertValor("1.00", p.getFrete());
        assertValor("6.00", p.getTotal());
        assertEquals(1, repo.salvos.size());
        assertEquals("PROTO-1-ana", repo.salvos.get(0).getId());
        assertTrue("rodada encerrada: nova chamada não encontra listas", sistema.fecharRodada().getPedidos().isEmpty());
    }
}