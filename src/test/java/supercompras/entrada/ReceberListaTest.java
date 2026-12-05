package supercompras.entrada;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.AbstractMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;

import org.junit.Test;

import supercompras.EntradaInvalidaException;
import supercompras.Mercado;
import supercompras.Pedido;
import supercompras.PedidoRepositorio;
import supercompras.SistemaCompras;
import supercompras.suporte.CapturadorDeLog;

/**
 * Barricada de SistemaCompras.receberLista (dupla A): RN-01 (ID do comprador) e RN-02 (lista de compras).
 * Tudo o que vem do comprador é validado na entrada; o que é rejeitado gera EntradaInvalidaException
 * na hora, sem deixar rastro e sem repetir a entrada bruta na mensagem.
 */
public class ReceberListaTest {

    private static final Map<String, Integer> LISTA_VALIDA = Map.of("LEI-0001", 2);

    /** Mercado que cota qualquer SKU a 2,00, sem frete, sempre compra e guarda o último lote recebido. */
    private static class MercadoEspiao implements Mercado {
        Map<String, Integer> ultimoLote;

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

    private static class RepositorioNulo implements PedidoRepositorio {
        @Override
        public void salvar(Pedido pedido) {
        }

        @Override
        public List<Pedido> buscarPorComprador(String compradorId) {
            return List.of();
        }
    }

    private final MercadoEspiao mercado = new MercadoEspiao();
    private final SistemaCompras sistema = new SistemaCompras(List.of(mercado), new RepositorioNulo());

    private static void assertRejeita(String caso, String compradorId, Map<String, Integer> itens) {
        SistemaCompras novo = new SistemaCompras(List.of(new MercadoEspiao()), new RepositorioNulo());
        assertThrows("deveria rejeitar: " + caso, EntradaInvalidaException.class,
                () -> novo.receberLista(compradorId, itens));
    }

    // ---------- RN-01: ID casa, por inteiro, com [a-z0-9][a-z0-9_.-]{2,29} ----------

    @Test
    public void aceitaIdNoFormato() {
        sistema.receberLista("ana", LISTA_VALIDA);
        sistema.receberLista("1b.c_d-e", LISTA_VALIDA);
        sistema.receberLista("z".repeat(30), LISTA_VALIDA);

        assertEquals(3, sistema.fecharRodada().getPedidos().size());
    }

    // Barricada: entradas hostis. "ana\n" pega quem usa find() com "$" em vez de matches().
    @Test
    public void rejeitaIdForaDoFormato() {
        assertRejeita("ID nulo", null, LISTA_VALIDA);
        assertRejeita("ID vazio", "", LISTA_VALIDA);
        assertRejeita("2 caracteres", "ab", LISTA_VALIDA);
        assertRejeita("31 caracteres", "a".repeat(31), LISTA_VALIDA);
        assertRejeita("maiúscula", "Ana", LISTA_VALIDA);
        assertRejeita("espaço", "ana silva", LISTA_VALIDA);
        assertRejeita("quebra de linha no fim", "ana\n", LISTA_VALIDA);
        assertRejeita("acento", "joão", LISTA_VALIDA);
        assertRejeita("dígitos árabe-índicos", "ana١٢٣", LISTA_VALIDA);
        assertRejeita("começa por ponto", ".ana", LISTA_VALIDA);
    }

    @Test
    public void mensagemDaRejeicaoNaoContemOId() {
        EntradaInvalidaException erro = assertThrows(EntradaInvalidaException.class,
                () -> sistema.receberLista("ANA.HOSTIL", LISTA_VALIDA));

        assertFalse(String.valueOf(erro.getMessage()).contains("ANA.HOSTIL"));
    }

    @Test
    public void idRejeitadoNaoViraPedido() {
        assertThrows(EntradaInvalidaException.class, () -> sistema.receberLista("Ana", LISTA_VALIDA));
        sistema.receberLista("bia", LISTA_VALIDA);

        List<Pedido> pedidos = sistema.fecharRodada().getPedidos();
        assertEquals(1, pedidos.size());
        assertEquals("bia", pedidos.get(0).getCompradorId());
    }
}
