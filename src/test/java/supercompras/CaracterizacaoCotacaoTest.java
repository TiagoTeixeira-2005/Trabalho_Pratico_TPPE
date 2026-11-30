package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.junit.Test;

public class CaracterizacaoCotacaoTest {
    private static class RepositorioNulo implements PedidoRepositorio {
        @Override
        public void salvar(Pedido pedido) {
        }

        @Override
        public List<Pedido> buscarPorComprador(String compradorId) {
            return List.of();
        }
    }

    private SistemaCompras sistemaCom(Mercado... mercados) {
        SistemaCompras sistema = new SistemaCompras(List.of(mercados), new RepositorioNulo());
        sistema.receberLista("ana", Map.of("ARROZ", 2, "FEIJAO", 1));
        return sistema;
    }

    // legado: viola RN-04
    @Test
    public void skuAusenteCustaZeroEVence() {
        MercadoFalso completo = new MercadoFalso("Completo",
                Map.of("ARROZ", new BigDecimal("5.00"), "FEIJAO", new BigDecimal("8.00")), "0.00", "P1");
        MercadoFalso semFeijao = new MercadoFalso("SemFeijao",
                Map.of("ARROZ", new BigDecimal("5.00")), "0.00", "P2");
        SistemaCompras sistema = sistemaCom(completo, semFeijao);

        assertThrows(NullPointerException.class, sistema::fecharRodada);
        assertEquals(1, semFeijao.chamadasComprar);
        assertEquals(0, completo.chamadasComprar);
    }

    // legado: viola RN-05
    @Test
    public void freteIgnoradoNaEscolha() {
        MercadoFalso freteGratis = new MercadoFalso("FreteGratis",
                Map.of("ARROZ", new BigDecimal("5.10"), "FEIJAO", new BigDecimal("8.00")), "0.00", "P1");
        MercadoFalso freteCaro = new MercadoFalso("FreteCaro",
                Map.of("ARROZ", new BigDecimal("5.00"), "FEIJAO", new BigDecimal("8.00")), "50.00", "P2");

        ResultadoRodada resultado = sistemaCom(freteGratis, freteCaro).fecharRodada();

        assertEquals("FreteCaro", resultado.getMercadoVencedor());
    }

    // legado: viola RN-06
    @Test
    public void empateVencePrimeiroDaLista() {
        MercadoFalso zebra = new MercadoFalso("Zebra",
                Map.of("ARROZ", new BigDecimal("5.00"), "FEIJAO", new BigDecimal("8.00")), "0.00", "P1");
        MercadoFalso abc = new MercadoFalso("Abc",
                Map.of("ARROZ", new BigDecimal("5.00"), "FEIJAO", new BigDecimal("8.00")), "0.00", "P2");

        ResultadoRodada resultado = sistemaCom(zebra, abc).fecharRodada();

        assertEquals("Zebra", resultado.getMercadoVencedor());
    }
}
