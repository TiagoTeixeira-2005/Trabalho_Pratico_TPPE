package supercompras.caracterizacao.entrada;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

import supercompras.Mercado;
import supercompras.Pedido;
import supercompras.PedidoRepositorio;
import supercompras.SistemaCompras;
import static org.junit.Assert.assertNotSame;

/**
 * CARACTERIZAÇÃO (dupla A, Caio): o que o legado faz HOJE com uma segunda lista do mesmo comprador
 * e com o mapa recebido do chamador (que não é confiável, RN-02).
 *
 * Smells associados:
 *  - Exposição de estrutura interna / aliasing: SistemaCompras.receberLista guarda o mapa do chamador
 *    sem cópia (linha 27) e fecharRodada o repassa ao Pedido (p.setItens(l), linha 97).
 *
 * Os testes usam só a API do contrato, para continuarem compilando depois da refatoração
 * (por exemplo, quando o campo público "listas" for encapsulado).
 */
public class CaracterizacaoListaDuplicadaEAliasingTest {

    /** Mercado que cota qualquer SKU a 2,00, sem frete, e guarda o último lote que recebeu. */
    private static class MercadoEspiao implements Mercado {
        private Map<String, Integer> ultimoLote;

        @Override
        public String nome() {
            return "Mercado A";
        }

        @Override
        public Map<String, BigDecimal> cotarPrecosUnitarios(Map<String, Integer> itens) {
            ultimoLote = itens;
            Map<String, BigDecimal> precos = new HashMap<>();
            for (String sku : itens.keySet()) {
                precos.put(sku, new BigDecimal("2.00"));
            }
            return precos;
        }

        @Override
        public BigDecimal frete(Map<String, Integer> itens) {
            return BigDecimal.ZERO;
        }

        @Override
        public String comprar(Map<String, Integer> itens, Map<String, BigDecimal> precosUnitarios) {
            return "PROTO-1";
        }
    }

    /** Repositório que descarta tudo: estes testes olham só o ResultadoRodada e o mercado. */
    private static class RepositorioNulo implements PedidoRepositorio {
        @Override
        public void salvar(Pedido pedido) {
        }

        @Override
        public List<Pedido> buscarPorComprador(String compradorId) {
            return List.of();
        }
    }

    private static SistemaCompras sistemaCom(Mercado mercado) {
        return new SistemaCompras(List.of(mercado), new RepositorioNulo());
    }

    // legado: viola RN-02 (uma única lista por rodada). A segunda substitui a primeira, sem erro.
    @Test
    public void legadoSubstituiPrimeiraListaQuandoMesmoCompradorEnviaSegunda() {
        MercadoEspiao mercado = new MercadoEspiao();
        SistemaCompras sistema = sistemaCom(mercado);

        sistema.receberLista("ana", Map.of("LEI-0001", 2));
        sistema.receberLista("ana", Map.of("ARR-0002", 5));
        List<Pedido> pedidos = sistema.fecharRodada().getPedidos();

        assertEquals(1, pedidos.size());
        assertEquals(Map.of("ARR-0002", 5), pedidos.get(0).getItens());
        assertEquals(Map.of("ARR-0002", 5), mercado.ultimoLote);
    }

    // legado: viola RN-02 ("o que foi validado é exatamente o que foi guardado").
    // Alterar o mapa depois de entregá-lo muda o lote da rodada.
    @Test
    public void legadoUsaAlteracaoFeitaNoMapaDepoisDeReceberLista() {
        MercadoEspiao mercado = new MercadoEspiao();
        SistemaCompras sistema = sistemaCom(mercado);
        Map<String, Integer> itens = new HashMap<>();
        itens.put("LEI-0001", 2);

        sistema.receberLista("ana", itens);
        itens.put("LEI-0001", 50);
        itens.put("ARR-0002", 1);
        sistema.fecharRodada();

        assertEquals(Integer.valueOf(50), mercado.ultimoLote.get("LEI-0001"));
        assertEquals(Integer.valueOf(1), mercado.ultimoLote.get("ARR-0002"));
    }

    // RN-12: o Pedido guarda uma cópia; alterar o mapa do comprador depois não o afeta.
    @Test
    public void pedidoNaoCompartilhaOMapaDoComprador() {
        SistemaCompras sistema = sistemaCom(new MercadoEspiao());
        Map<String, Integer> itens = new HashMap<>();
        itens.put("LEI-0001", 2);

        sistema.receberLista("ana", itens);
        Pedido pedido = sistema.fecharRodada().getPedidos().get(0);

        assertNotSame(itens, pedido.getItens());
        itens.put("ARR-0002", 9);
        assertEquals(Map.of("LEI-0001", 2), pedido.getItens());
    }
}
