package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.junit.Test;

public class Smell1Rn03Test {

    // Guarda o último mapa `lote` que chegou em `cotarPrecosUnitarios`
    // pra gente conseguir checar o conteúdo e a imutabilidade depois do `fecharRodada()`
    private Map<String, Integer> ultimoLoteRecebido;

    private final PedidoRepositorio repoFake = new PedidoRepositorio() {
        @Override
        public void salvar(Pedido pedido) {
        }

        @Override
        public List<Pedido> buscarPorComprador(String id) {
            return List.of();
        }
    };

    private Mercado mercadoCaptor() {
        return new Mercado() {
            @Override
            public String nome() {
                return "Mercado Mock";
            }

            @Override
            public Map<String, BigDecimal> cotarPrecosUnitarios(Map<String, Integer> lote) {
                // salva a referência do mapa recebido para inspecionar no teste
                ultimoLoteRecebido = lote;

                // devolve preço unitário para cada SKU usado no teste
                return Map.of(
                    "LEI-0001", new BigDecimal("4.50"),
                    "ARR-0002", new BigDecimal("10.00"),
                    "FEI-0003", new BigDecimal("7.00")
                );
            }

            @Override
            public BigDecimal frete(Map<String, Integer> lote) {
                return BigDecimal.ZERO;
            }

            @Override
            public String comprar(Map<String, Integer> l, Map<String, BigDecimal> p) {
                return "PROTO-OK";
            }
        };
    }

    @Test
    public void deveSomarQuantidadesPorSkuEntreListas() {
        // limpa antes de rodar para não vazar estado de outro teste
        ultimoLoteRecebido = null;

        SistemaCompras sistema = new SistemaCompras(List.of(mercadoCaptor()), repoFake);

        // ana pede 2 de LEI-0001 e 3 de ARR-0002
        sistema.receberLista("ana", Map.of("LEI-0001", 2, "ARR-0002", 3));
        // bruno pede 3 de LEI-0001 (tem que somar com os 2 da Ana = 5) e 1 de FEI-0003
        sistema.receberLista("bruno", Map.of("LEI-0001", 3, "FEI-0003", 1));

        sistema.fecharRodada();

        // confere se cada SKU ficou com a soma certa
        assertEquals(Integer.valueOf(5), ultimoLoteRecebido.get("LEI-0001"));
        assertEquals(Integer.valueOf(3), ultimoLoteRecebido.get("ARR-0002"));
        assertEquals(Integer.valueOf(1), ultimoLoteRecebido.get("FEI-0003"));
    }

    @Test
    public void mapaImutavelAoMercado() {
        ultimoLoteRecebido = null;

        SistemaCompras sistema = new SistemaCompras(List.of(mercadoCaptor()), repoFake);
        sistema.receberLista("ana", Map.of("LEI-0001", 2, "ARR-0002", 3));
        sistema.receberLista("bruno", Map.of("LEI-0001", 3, "FEI-0003", 1));

        sistema.fecharRodada();

        // exige que tentar alterar o mapa entregue ao mercado lance `UnsupportedOperationException`.
        // no código legado, como o mapa ainda é um `TreeMap` mutável, ele não lança nada
        // e o teste falha (fase vermelha do TDD).
        assertThrows(UnsupportedOperationException.class, () -> ultimoLoteRecebido.put("LEI-0001", 999));
    }
}