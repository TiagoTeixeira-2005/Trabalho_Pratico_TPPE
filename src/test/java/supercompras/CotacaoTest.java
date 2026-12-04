package supercompras;

import static org.junit.Assert.assertEquals;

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

    @Test(expected = UnsupportedOperationException.class)
    public void loteEntregueAoMercadoEhImutavel() {
        Mercado mercadoQueTentaMutacao = new Mercado() {
            @Override
            public String nome() {
                return "MercadoMutante";
            }

            @Override
            public Map<String, BigDecimal> cotarPrecosUnitarios(Map<String, Integer> itens) {
                itens.put("MACARRAO", 1);
                return Map.of();
            }

            @Override
            public BigDecimal frete(Map<String, Integer> itens) {
                return BigDecimal.ZERO;
            }

            @Override
            public ConfirmacaoPedido comprar(String pedidoId, Map<String, Integer> itens) {
                return null;
            }
        };

        avaliador.avaliar(List.of(mercadoQueTentaMutacao), loteDe(Map.of("ARROZ", 1)));
    }
}