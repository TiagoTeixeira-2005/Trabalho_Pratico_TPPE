package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.Test;


public class ProcessadorCompraTest {
    private static final String SKU = "LEI-0001";

    private static MercadoFalso mercado(String nome, String protocolo) {
        return new MercadoFalso(nome, Map.of(SKU, new BigDecimal("2.50")), "1.00", protocolo);
    }

    private static CotacaoValida cotacao(Mercado mercado) {
        return new CotacaoValida(mercado, mercado.nome(), Map.of(SKU, new BigDecimal("2.50")),
                new BigDecimal("1.00"), new BigDecimal("6.00"));
    }

    private static Lote lote() {
        return Lote.de(Map.of("ana", Map.of(SKU, 2)));
    }

    private static void recusarCom(MercadoFalso mercado, Exception falha) {
        mercado.aoComprar(itens -> {
            throw (MercadoIndisponivelException) falha;
        });
    }

    @Test
    public void semCotacoes_lancaSemCotacaoValidaException() {
        assertThrows(SemCotacaoValidaException.class, () -> new ProcessadorCompra().comprar(List.of(), lote()));
    }

    @Test
    public void umaCotacao_compraConfirmada_devolveCotacaoEProtocolo() {
        MercadoFalso mercado = mercado("Mercado A", "PROTO-1");
        CotacaoValida cotacao = cotacao(mercado);

        CompraConfirmada compra = new ProcessadorCompra().comprar(List.of(cotacao), lote());

        assertSame(cotacao, compra.cotacao());
        assertEquals("PROTO-1", compra.protocolo());
        assertEquals(1, mercado.chamadasComprar);
    }

    @Test
    public void mercadoIndisponivelNaCompra_tentaOProximoMercado() {
        MercadoFalso primeiro = mercado("A", "PROTO-A");
        recusarCom(primeiro, new MercadoIndisponivelException("fora do ar"));
        MercadoFalso segundo = mercado("B", "PROTO-B");

        CompraConfirmada compra = new ProcessadorCompra()
                .comprar(List.of(cotacao(primeiro), cotacao(segundo)), lote());

        assertEquals("PROTO-B", compra.protocolo());
        assertSame(segundo, compra.cotacao().mercado());
        assertEquals(1, primeiro.chamadasComprar);
        assertEquals(1, segundo.chamadasComprar);
    }

    @Test
    public void runtimeExceptionNaCompra_tentaOProximoMercado() {
        MercadoFalso primeiro = mercado("A", "PROTO-A");
        primeiro.aoComprar(itens -> {
            throw new IllegalStateException("erro inesperado");
        });
        MercadoFalso segundo = mercado("B", "PROTO-B");

        CompraConfirmada compra = new ProcessadorCompra()
                .comprar(List.of(cotacao(primeiro), cotacao(segundo)), lote());

        assertEquals("PROTO-B", compra.protocolo());
    }

    @Test
    public void protocoloNulo_naoEAceitoETentaOProximoMercado() {
        MercadoFalso primeiro = mercado("A", null);
        MercadoFalso segundo = mercado("B", "PROTO-B");

        CompraConfirmada compra = new ProcessadorCompra()
                .comprar(List.of(cotacao(primeiro), cotacao(segundo)), lote());

        assertEquals("PROTO-B", compra.protocolo());
        assertEquals(1, primeiro.chamadasComprar);
    }

    @Test
    public void protocoloVazioOuEmBranco_naoEAceitoETentaOProximoMercado() {
        MercadoFalso vazio = mercado("A", "");
        MercadoFalso emBranco = mercado("B", "  \t ");
        MercadoFalso valido = mercado("C", "PROTO-C");

        CompraConfirmada compra = new ProcessadorCompra()
                .comprar(List.of(cotacao(vazio), cotacao(emBranco), cotacao(valido)), lote());

        assertEquals("PROTO-C", compra.protocolo());
    }

    @Test
    public void primeiraCompraConfirmada_naoCompraDeOutroMercado() {
        MercadoFalso primeiro = mercado("A", "PROTO-A");
        MercadoFalso segundo = mercado("B", "PROTO-B");

        CompraConfirmada compra = new ProcessadorCompra()
                .comprar(List.of(cotacao(primeiro), cotacao(segundo)), lote());

        assertEquals("PROTO-A", compra.protocolo());
        assertEquals(0, segundo.chamadasComprar);
    }

    @Test
    public void tentaOsMercadosNaOrdemDasCotacoes() {
        List<String> ordem = new ArrayList<>();
        MercadoFalso a = mercado("A", null);
        a.aoComprar(itens -> {
            ordem.add("A");
            return null;
        });
        MercadoFalso b = mercado("B", null);
        b.aoComprar(itens -> {
            ordem.add("B");
            return null;
        });
        MercadoFalso c = mercado("C", null);
        c.aoComprar(itens -> {
            ordem.add("C");
            return "PROTO-C";
        });

        new ProcessadorCompra().comprar(List.of(cotacao(a), cotacao(b), cotacao(c)), lote());

        assertEquals(List.of("A", "B", "C"), ordem);
    }

    @Test
    public void mesmoMercadoNaoEhTentadoDuasVezes() {
        MercadoFalso repetido = mercado("A", null);
        MercadoFalso outro = mercado("B", "PROTO-B");

        CompraConfirmada compra = new ProcessadorCompra()
                .comprar(List.of(cotacao(repetido), cotacao(repetido), cotacao(outro)), lote());

        assertEquals("PROTO-B", compra.protocolo());
        assertEquals(1, repetido.chamadasComprar);
    }

    @Test
    public void todasAsComprasFalham_lancaCompraNaoRealizadaException() {
        MercadoFalso primeiro = mercado("A", null);
        MercadoFalso segundo = mercado("B", "");
        ProcessadorCompra processador = new ProcessadorCompra();
        List<CotacaoValida> cotacoes = List.of(cotacao(primeiro), cotacao(segundo));
        Lote lote = lote();

        assertThrows(CompraNaoRealizadaException.class, () -> processador.comprar(cotacoes, lote));

        assertEquals(1, primeiro.chamadasComprar);
        assertEquals(1, segundo.chamadasComprar);
    }

    @Test
    public void umUnicoMercadoRepetidoQueFalha_lancaCompraNaoRealizadaExceptionComUmaTentativa() {
        MercadoFalso repetido = mercado("A", null);
        ProcessadorCompra processador = new ProcessadorCompra();
        List<CotacaoValida> cotacoes = List.of(cotacao(repetido), cotacao(repetido));
        Lote lote = lote();

        assertThrows(CompraNaoRealizadaException.class, () -> processador.comprar(cotacoes, lote));

        assertEquals(1, repetido.chamadasComprar);
    }
}
