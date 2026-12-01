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

    // legado: comportamento correto (soma por SKU), mas acoplado em fecharRodada
    @Test
    public void deveSomarQuantidadesPorSkuEntreListas() {
        MercadoFalso mercado = new MercadoFalso("Mercado",
                Map.of("LEI-0001", new BigDecimal("4.50"),
                       "ARR-0002", new BigDecimal("10.00"),
                       "FEI-0003", new BigDecimal("7.00")),
                "0.00", "P1");

        SistemaCompras sistema = new SistemaCompras(List.of(mercado), new RepositorioNulo());
        sistema.receberLista("ana", Map.of("LEI-0001", 2, "ARR-0002", 3));
        sistema.receberLista("bruno", Map.of("LEI-0001", 3, "FEI-0003", 1));

        sistema.fecharRodada();

        assertEquals(Integer.valueOf(5), mercado.loteRecebido.get("LEI-0001"));
        assertEquals(Integer.valueOf(3), mercado.loteRecebido.get("ARR-0002"));
        assertEquals(Integer.valueOf(1), mercado.loteRecebido.get("FEI-0003"));
    }

    // legado: viola RN-04 (captura Throwable, engolindo tanto Exception quanto Error)
    @Test
    public void excecaoEErrorDoMercadoSaoEngolidos() {
        MercadoFalso indisponivel = new MercadoFalso("Indisponivel", Map.of(), "0.00", "P1");
        indisponivel.aoCotar(itens -> {
            throw new MercadoIndisponivelException("fora do ar");
        });

        MercadoFalso erroJvm = new MercadoFalso("ErroJvm", Map.of(), "0.00", "P2");
        erroJvm.aoCotar(itens -> {
            throw new OutOfMemoryError("falha grave");
        });

        MercadoFalso valido = new MercadoFalso("Valido",
                Map.of("ARROZ", new BigDecimal("5.00"), "FEIJAO", new BigDecimal("8.00")), "0.00", "P3");

        ResultadoRodada resultado = sistemaCom(indisponivel, erroJvm, valido).fecharRodada();

        assertEquals("Valido", resultado.getMercadoVencedor());
    }

    // legado: viola RN-03 (entrega TreeMap mutável ao mercado)
    @Test
    public void loteEntregueAoMercadoEhMutavel() {
        MercadoFalso mercado = new MercadoFalso("Mercado",
                Map.of("ARROZ", new BigDecimal("5.00"), "FEIJAO", new BigDecimal("8.00")), "0.00", "P1");
        SistemaCompras sistema = sistemaCom(mercado);

        sistema.fecharRodada();

        mercado.loteRecebido.put("ARROZ", 999);
        assertEquals(Integer.valueOf(999), mercado.loteRecebido.get("ARROZ"));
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