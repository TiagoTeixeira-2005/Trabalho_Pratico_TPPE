package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Level;

import org.junit.Test;

import supercompras.suporte.CapturadorDeLog;

public class AtaqueCompraTest {
    private static final String SKU = "LEI-0001";
    private static final Map<String, BigDecimal> PRECOS = Map.of(SKU, new BigDecimal("2.50"));

    private static MercadoFalso mercado(String nome, String protocolo) {
        return new MercadoFalso(nome, PRECOS, "1.00", protocolo);
    }

    private static CotacaoValida cotacao(Mercado mercado) {
        return new CotacaoValida(mercado, mercado.nome(), PRECOS, new BigDecimal("1.00"), new BigDecimal("6.00"));
    }

    private static Lote lote() {
        return Lote.de(Map.of("ana", Map.of(SKU, 2)));
    }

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

    @Test
    public void mercadoQueTentaAlterarOLote_ehTratadoComoFalhaESeguinteRecebeLoteIntegro() {
        MercadoFalso vandalo = mercado("Vandalo", "PROTO-V");
        vandalo.aoComprar(itens -> {
            itens.put("ZZZ-9999", 999);
            return "PROTO-V";
        });
        AtomicReference<Map<String, Integer>> recebido = new AtomicReference<>();
        MercadoFalso honesto = mercado("Honesto", "PROTO-H");
        honesto.aoComprar(itens -> {
            recebido.set(new HashMap<>(itens));
            return "PROTO-H";
        });

        CompraConfirmada compra = new ProcessadorCompra()
                .comprar(List.of(cotacao(vandalo), cotacao(honesto)), lote());

        assertEquals("PROTO-H", compra.protocolo());
        assertEquals(Map.of(SKU, 2), recebido.get());
    }

    @Test
    public void mensagemDeExcecaoComQuebraDeLinha_naoVazaParaOLog() {
        MercadoFalso hostil = mercado("A", "PROTO-A");
        hostil.aoComprar(itens -> {
            throw new MercadoIndisponivelException("falha\nWARNING: linha forjada");
        });
        ProcessadorCompra processador = new ProcessadorCompra();
        List<CotacaoValida> cotacoes = List.of(cotacao(hostil));
        Lote lote = lote();

        try (CapturadorDeLog log = CapturadorDeLog.instalar()) {
            assertThrows(CompraNaoRealizadaException.class, () -> processador.comprar(cotacoes, lote));

            assertTrue(log.registrouNoNivel(Level.WARNING));
            assertTrue(log.todasAsMensagensTemUmaLinha());
            assertFalse(log.algumaMensagemContem("forjada"));
        }
    }

    @Test
    public void errorNaSegundaTentativa_propagaSemVirarCompraNaoRealizada() {
        MercadoFalso primeiro = mercado("A", null);
        MercadoFalso segundo = mercado("B", "PROTO-B");
        segundo.aoComprar(itens -> {
            throw new OutOfMemoryError("falha grave");
        });
        ProcessadorCompra processador = new ProcessadorCompra();
        List<CotacaoValida> cotacoes = List.of(cotacao(primeiro), cotacao(segundo));
        Lote lote = lote();

        assertThrows(OutOfMemoryError.class, () -> processador.comprar(cotacoes, lote));
    }

    @Test
    public void protocoloComEspacosUnicodeNaoQuebraveis_naoEAceito() {
        String[] emBranco = {"\u00A0", "\u2007", "\u202F", "\u00A0 \u00A0", "\u3000", "\u2003", "\r\n"};
        for (String protocolo : emBranco) {
            MercadoFalso invalido = mercado("A", protocolo);
            MercadoFalso valido = mercado("B", "PROTO-B");

            CompraConfirmada compra = new ProcessadorCompra()
                    .comprar(List.of(cotacao(invalido), cotacao(valido)), lote());

            assertEquals("protocolo em branco aceito: " + protocolo.codePointAt(0), "PROTO-B", compra.protocolo());
        }
    }

    @Test
    public void protocoloHostil_naoEInterpretadoEChegaLiteralmenteAoPedido() {
        String hostil = "P-1'; DROP TABLE pedido;--";
        RepoGravador repo = new RepoGravador();
        SistemaCompras sistema = new SistemaCompras(List.of(mercado("Mercado A", hostil)), repo);
        sistema.receberLista("ana", Map.of(SKU, 2));

        ResultadoRodada r = sistema.fecharRodada();

        assertEquals(hostil, r.getProtocolo());
        assertEquals(hostil + "-ana", r.getPedidos().get(0).getId());
        assertEquals(1, repo.salvos.size());
    }
}