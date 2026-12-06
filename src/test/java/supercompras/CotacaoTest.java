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
    public void freteEhArredondadoAntesDeCompararTotais() {
        MercadoFalso zebra = new MercadoFalso("Zebra",
                Map.of("ARROZ", new BigDecimal("5.00"), "FEIJAO", new BigDecimal("8.00")), "0.00", "P1");
        MercadoFalso abc = new MercadoFalso("Abc",
                Map.of("ARROZ", new BigDecimal("5.00"), "FEIJAO", new BigDecimal("8.00")), "0.004", "P2");

        List<CotacaoValida> cotacoes = avaliador.avaliar(List.of(zebra, abc),
                loteDe(Map.of("ARROZ", 2, "FEIJAO", 1)));

        assertEquals(abc, cotacoes.get(0).mercado());
        assertEquals(new BigDecimal("18.00"), cotacoes.get(0).total());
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
                Map.of("ARR-0001", new BigDecimal("5.10"), "FEI-0001", new BigDecimal("8.00")), "0.00", "P1");
        MercadoFalso freteCaro = new MercadoFalso("FreteCaro",
                Map.of("ARR-0001", new BigDecimal("5.00"), "FEI-0001", new BigDecimal("8.00")), "50.00", "P2");
        SistemaCompras sistema = new SistemaCompras(List.of(freteGratis, freteCaro), new RepositorioNulo());
        sistema.receberLista("ana", Map.of("ARR-0001", 2, "FEI-0001", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("FreteGratis", resultado.getMercadoVencedor());
    }

    private SistemaCompras sistemaCom(Mercado... mercados) {
        SistemaCompras sistema = new SistemaCompras(List.of(mercados), new RepositorioNulo());
        sistema.receberLista("ana", Map.of("ARR-0001", 2, "FEI-0001", 1));
        return sistema;
    }

    private MercadoFalso mercadoComPrecosIguais(String nome) {
        return new MercadoFalso(nome,
                Map.of("ARR-0001", new BigDecimal("5.00"), "FEI-0001", new BigDecimal("8.00")), "0.00", "P-" + nome);
    }

    @Test
    public void empateVenceMenorNome() {
        ResultadoRodada resultado = sistemaCom(mercadoComPrecosIguais("Zebra"), mercadoComPrecosIguais("Abc"))
                .fecharRodada();

        assertEquals("Abc", resultado.getMercadoVencedor());
    }

    @Test
    public void desempateIndependeDaOrdemDosMercados() {
        MercadoFalso zebra = mercadoComPrecosIguais("Zebra");
        MercadoFalso abc = mercadoComPrecosIguais("Abc");
        Lote lote = loteDe(Map.of("ARR-0001", 2, "FEI-0001", 1));

        assertEquals(abc, avaliador.avaliar(List.of(zebra, abc), lote).get(0).mercado());
        assertEquals(abc, avaliador.avaliar(List.of(abc, zebra), lote).get(0).mercado());
    }

    @Test
    public void empateContaOFrete() {
        MercadoFalso zebra = new MercadoFalso("Zebra",
                Map.of("ARROZ", new BigDecimal("5.00"), "FEIJAO", new BigDecimal("8.00")), "2.00", "P1");
        MercadoFalso abc = new MercadoFalso("Abc",
                Map.of("ARROZ", new BigDecimal("6.00"), "FEIJAO", new BigDecimal("8.00")), "0.00", "P2");

        List<CotacaoValida> cotacoes = avaliador.avaliar(List.of(zebra, abc), loteDe(Map.of("ARROZ", 2, "FEIJAO", 1)));

        assertEquals(abc, cotacoes.get(0).mercado());
        assertEquals(zebra, cotacoes.get(1).mercado());
    }

    @Test
    public void loteEntregueAoMercadoEhImutavel() {
        MercadoFalso mercado = new MercadoFalso("Mercado",
                Map.of("ARROZ", new BigDecimal("5.00")), "0.00", "P1");

        avaliador.avaliar(List.of(mercado), loteDe(Map.of("ARROZ", 1)));

        assertThrows(UnsupportedOperationException.class, () -> mercado.loteRecebido.put("ARROZ", 999));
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

    @Test
    public void nomeEmBrancoFazMercadoFicarForaDaLista() {
        MercadoFalso semNome = mercadoValido("   ");

        List<CotacaoValida> cotacoes = avaliador.avaliar(List.of(semNome),
                loteDe(Map.of("ARROZ", 2, "FEIJAO", 1)));

        assertEquals(0, cotacoes.size());
    }

    @Test
    public void precoMenorQueUmCentavoFazMercadoFicarForaDaLista() {
        MercadoFalso precoBaixo = new MercadoFalso("PrecoBaixo",
                Map.of("ARROZ", new BigDecimal("0.009"), "FEIJAO", new BigDecimal("8.00")), "0.00", "P1");

        List<CotacaoValida> cotacoes = avaliador.avaliar(List.of(precoBaixo),
                loteDe(Map.of("ARROZ", 2, "FEIJAO", 1)));

        assertEquals(0, cotacoes.size());
    }

    @Test
    public void freteNegativoFazMercadoFicarForaDaLista() {
        MercadoFalso freteNegativo = mercadoValido("FreteNegativo");
        freteNegativo.aoCalcularFrete(itens -> new BigDecimal("-0.01"));

        List<CotacaoValida> cotacoes = avaliador.avaliar(List.of(freteNegativo),
                loteDe(Map.of("ARROZ", 2, "FEIJAO", 1)));

        assertEquals(0, cotacoes.size());
    }

    @Test
    public void alterarMapaDePrecosDepoisDeDevolverNaoMudaTotalDaCotacao() {
        Map<String, BigDecimal> precos = new java.util.HashMap<>();
        precos.put("ARROZ", new BigDecimal("5.00"));
        precos.put("FEIJAO", new BigDecimal("8.00"));
        MercadoFalso mercado = new MercadoFalso("Mercado", Map.of(), "0.00", "P1");
        mercado.aoCotar(itens -> precos);
        mercado.aoCalcularFrete(itens -> {
            precos.put("ARROZ", new BigDecimal("100.00"));
            return BigDecimal.ZERO;
        });

        List<CotacaoValida> cotacoes = avaliador.avaliar(List.of(mercado),
                loteDe(Map.of("ARROZ", 2, "FEIJAO", 1)));

        assertEquals(new BigDecimal("18.00"), cotacoes.get(0).total());
    }

    @Test
    public void chaveExtraComPrecoNuloEhIgnorada() {
        Map<String, BigDecimal> precos = new java.util.HashMap<>();
        precos.put("ARROZ", new BigDecimal("5.00"));
        precos.put("FEIJAO", new BigDecimal("8.00"));
        precos.put("MIL-0001", null);
        MercadoFalso mercado = new MercadoFalso("Mercado", precos, "0.00", "P1");

        List<CotacaoValida> cotacoes = avaliador.avaliar(List.of(mercado),
                loteDe(Map.of("ARROZ", 2, "FEIJAO", 1)));

        assertEquals(1, cotacoes.size());
    }

    @Test
    public void chaveExtraNulaEhIgnorada() {
        Map<String, BigDecimal> precos = new java.util.HashMap<>();
        precos.put("ARROZ", new BigDecimal("5.00"));
        precos.put("FEIJAO", new BigDecimal("8.00"));
        precos.put(null, new BigDecimal("1.00"));
        MercadoFalso mercado = new MercadoFalso("Mercado", precos, "0.00", "P1");

        List<CotacaoValida> cotacoes = avaliador.avaliar(List.of(mercado),
                loteDe(Map.of("ARROZ", 2, "FEIJAO", 1)));

        assertEquals(1, cotacoes.size());
    }

    @Test
    public void nomeQueLancaExcecaoSoDesqualificaOMercado() {
        MercadoFalso explosivo = new MercadoFalso("Explosivo",
                Map.of("ARROZ", new BigDecimal("1.00"), "FEIJAO", new BigDecimal("1.00")), "0.00", "P1") {
            @Override
            public String nome() {
                throw new IllegalStateException("boom");
            }
        };
        MercadoFalso bom = mercadoValido("Bom");

        List<CotacaoValida> cotacoes = avaliador.avaliar(List.of(explosivo, bom),
                loteDe(Map.of("ARROZ", 2, "FEIJAO", 1)));

        assertEquals(1, cotacoes.size());
        assertEquals(bom, cotacoes.get(0).mercado());
    }

    private MercadoFalso mercadoValido(String nome) {
        return new MercadoFalso(nome,
                Map.of("ARROZ", new BigDecimal("5.00"), "FEIJAO", new BigDecimal("8.00")), "0.00", "P1");
    }
}
