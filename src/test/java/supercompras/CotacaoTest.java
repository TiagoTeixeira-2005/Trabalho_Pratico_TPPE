package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.junit.Test;

public class CotacaoTest {
    private static class RepositorioNulo implements PedidoRepositorio {
        @Override
        public void salvar(Pedido pedido) {
        }

        @Override
        public List<Pedido> buscarPorComprador(String compradorId) {
            return List.of();
        }
    }

    private final AvaliadorCotacao avaliador = new AvaliadorCotacao();

    private Lote loteDe(Map<String, Integer> itens) {
        return Lote.de(Map.of("ana", itens));
    }

    @Test
    public void totalSomaItensEFrete() {
        MercadoFalso mercado = new MercadoFalso("Mercado",
                Map.of("ARROZ", new BigDecimal("5.00"), "FEIJAO", new BigDecimal("8.00")), "3.00", "P1");

        List<CotacaoValida> cotacoes = avaliador.avaliar(List.of(mercado), loteDe(Map.of("ARROZ", 2, "FEIJAO", 1)));

        assertEquals(new BigDecimal("21.00"), cotacoes.get(0).total());
    }

    @Test
    public void totalArredondaCadaLinhaComHalfEven() {
        MercadoFalso mercado = new MercadoFalso("Mercado",
                Map.of("ARROZ", new BigDecimal("0.335"), "FEIJAO", new BigDecimal("0.125")), "1.00", "P1");

        List<CotacaoValida> cotacoes = avaliador.avaliar(List.of(mercado), loteDe(Map.of("ARROZ", 3, "FEIJAO", 1)));

        assertEquals(new BigDecimal("2.12"), cotacoes.get(0).total());
    }

    @Test
    public void avaliarOrdenaCotacoesPeloTotalComFrete() {
        MercadoFalso freteCaro = new MercadoFalso("FreteCaro",
                Map.of("ARROZ", new BigDecimal("5.00"), "FEIJAO", new BigDecimal("8.00")), "50.00", "P1");
        MercadoFalso freteGratis = new MercadoFalso("FreteGratis",
                Map.of("ARROZ", new BigDecimal("5.10"), "FEIJAO", new BigDecimal("8.00")), "0.00", "P2");

        List<CotacaoValida> cotacoes = avaliador.avaliar(List.of(freteCaro, freteGratis),
                loteDe(Map.of("ARROZ", 2, "FEIJAO", 1)));

        assertEquals(2, cotacoes.size());
        assertEquals(freteGratis, cotacoes.get(0).mercado());
        assertEquals(freteCaro, cotacoes.get(1).mercado());
    }

    @Test
    public void freteEntraNaEscolhaDoVencedor() {
        MercadoFalso freteGratis = new MercadoFalso("FreteGratis",
                Map.of("ARROZ", new BigDecimal("5.10"), "FEIJAO", new BigDecimal("8.00")), "0.00", "P1");
        MercadoFalso freteCaro = new MercadoFalso("FreteCaro",
                Map.of("ARROZ", new BigDecimal("5.00"), "FEIJAO", new BigDecimal("8.00")), "50.00", "P2");
        SistemaCompras sistema = new SistemaCompras(List.of(freteGratis, freteCaro), new RepositorioNulo());
        sistema.receberLista("ana", Map.of("ARROZ", 2, "FEIJAO", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("FreteGratis", resultado.getMercadoVencedor());
    }

    @Test
    public void mercadoSemSkuDoLoteFicaForaDaLista() {
        MercadoFalso completo = new MercadoFalso("Completo",
                Map.of("ARROZ", new BigDecimal("5.00"), "FEIJAO", new BigDecimal("8.00")), "0.00", "P1");
        MercadoFalso semFeijao = new MercadoFalso("SemFeijao",
                Map.of("ARROZ", new BigDecimal("5.00")), "0.00", "P2");

        List<CotacaoValida> cotacoes = avaliador.avaliar(List.of(completo, semFeijao),
                loteDe(Map.of("ARROZ", 2, "FEIJAO", 1)));

        assertEquals(1, cotacoes.size());
        assertEquals(completo, cotacoes.get(0).mercado());
    }

    @Test
    public void mercadoIndisponivelNaCotacaoFicaForaDaLista() {
        MercadoFalso indisponivel = new MercadoFalso("Indisponivel", Map.of(), "0.00", "P1");
        indisponivel.aoCotar(itens -> {
            throw new MercadoIndisponivelException("fora do ar");
        });
        MercadoFalso valido = mercadoValido("Valido");

        List<CotacaoValida> cotacoes = avaliador.avaliar(List.of(indisponivel, valido),
                loteDe(Map.of("ARROZ", 2, "FEIJAO", 1)));

        assertEquals(1, cotacoes.size());
        assertEquals(valido, cotacoes.get(0).mercado());
    }

    @Test
    public void runtimeExceptionNaCotacaoFazMercadoFicarForaDaLista() {
        MercadoFalso comFalha = new MercadoFalso("ComFalha", Map.of(), "0.00", "P1");
        comFalha.aoCotar(itens -> {
            throw new IllegalStateException("falha inesperada");
        });
        MercadoFalso valido = mercadoValido("Valido");

        List<CotacaoValida> cotacoes = avaliador.avaliar(List.of(comFalha, valido),
                loteDe(Map.of("ARROZ", 2, "FEIJAO", 1)));

        assertEquals(1, cotacoes.size());
        assertEquals(valido, cotacoes.get(0).mercado());
    }

    @Test
    public void errorNaCotacaoPropaga() {
        MercadoFalso comErro = new MercadoFalso("ComErro", Map.of(), "0.00", "P1");
        comErro.aoCotar(itens -> {
            throw new OutOfMemoryError("falha grave");
        });

        assertThrows(OutOfMemoryError.class, () -> avaliador.avaliar(List.of(comErro),
                loteDe(Map.of("ARROZ", 2, "FEIJAO", 1))));
    }

}
