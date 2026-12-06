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

    // ---------- RN-02: 1 a 20 itens, SKU [A-Z]{3}-[0-9]{4}, quantidade 1 a 999, sem nulos ----------

    private static Map<String, Integer> listaComItens(int n, int quantidade) {
        Map<String, Integer> itens = new HashMap<>();
        for (int i = 1; i <= n; i++) {
            itens.put(String.format("AAA-%04d", i), quantidade);
        }
        return itens;
    }

    @Test
    public void aceitaListaNosLimites() {
        sistema.receberLista("ana", Map.of("LEI-0001", 1));
        sistema.receberLista("bia", listaComItens(20, 999));

        assertEquals(2, sistema.fecharRodada().getPedidos().size());
    }

    @Test
    public void rejeitaSkuForaDoFormato() {
        assertRejeita("minúsculo", "ana", Map.of("lei-0001", 1));
        assertRejeita("sem hífen", "ana", Map.of("LEI0001", 1));
        assertRejeita("quebra de linha no fim", "ana", Map.of("LEI-0001\n", 1));
        assertRejeita("dígitos árabe-índicos", "ana", Map.of("LEI-٠٠٠١", 1));
    }

    @Test
    public void rejeitaQuantidadeForaDe1a999() {
        assertRejeita("zero", "ana", Map.of("LEI-0001", 0));
        assertRejeita("negativa", "ana", Map.of("LEI-0001", -3));
        assertRejeita("1000", "ana", Map.of("LEI-0001", 1000));
    }

    @Test
    public void rejeitaListaVaziaOuComMaisDe20Itens() {
        assertRejeita("lista vazia", "ana", Map.of());
        assertRejeita("21 itens", "ana", listaComItens(21, 1));
    }

    // Fail fast: o nulo é barrado já no receberLista, não vira NullPointerException no fecharRodada.
    @Test
    public void rejeitaNulosJaNoReceberLista() {
        Map<String, Integer> skuNulo = new HashMap<>();
        skuNulo.put(null, 1);
        Map<String, Integer> quantidadeNula = new HashMap<>();
        quantidadeNula.put("LEI-0001", null);

        assertRejeita("mapa nulo", "ana", null);
        assertRejeita("SKU nulo", "ana", skuNulo);
        assertRejeita("quantidade nula", "ana", quantidadeNula);
    }

    // ---------- RN-02: uma lista por comprador, sem rastro, cópia defensiva ----------

    @Test
    public void rejeitaSegundaListaEMantemAPrimeira() {
        sistema.receberLista("ana", Map.of("LEI-0001", 2));

        assertThrows(EntradaInvalidaException.class,
                () -> sistema.receberLista("ana", Map.of("ARR-0002", 5)));
        assertEquals(Map.of("LEI-0001", 2), sistema.fecharRodada().getPedidos().get(0).getItens());
    }

    @Test
    public void listaRejeitadaNaoOcupaOId() {
        assertThrows(EntradaInvalidaException.class,
                () -> sistema.receberLista("ana", Map.of("LEI-0001", 0)));
        sistema.receberLista("ana", Map.of("LEI-0001", 2));

        assertEquals(Map.of("LEI-0001", 2), sistema.fecharRodada().getPedidos().get(0).getItens());
    }

    // Cópia defensiva: o mapa continua nas mãos do chamador depois de receberLista.
    @Test
    public void alterarOMapaDepoisNaoMudaOPedido() {
        Map<String, Integer> itens = new HashMap<>();
        itens.put("LEI-0001", 2);

        sistema.receberLista("ana", itens);
        itens.put("LEI-0001", 50);
        itens.put("ARR-0002", 1);

        assertEquals(Map.of("LEI-0001", 2), sistema.fecharRodada().getPedidos().get(0).getItens());
        assertEquals(Map.of("LEI-0001", 2), mercado.ultimoLote);
    }

    /** Mapa hostil: na primeira leitura mostra quantidade 1; em todas as seguintes, 1000. */
    private static class MapaQueMudaEntreLeituras extends AbstractMap<String, Integer> {
        private int leituras;

        @Override
        public Set<Entry<String, Integer>> entrySet() {
            int quantidade = leituras++ == 0 ? 1 : 1000;
            return Set.of(Map.entry("LEI-0001", quantidade));
        }

        @Override
        public int size() {
            return 1;
        }
    }

    // TOCTOU: quem valida o original e depois copia guarda 1000. A defesa é ler o mapa uma única vez
    // (a cópia, antes de qualquer outro uso, inclusive o log) e validar só a cópia.
    @Test
    public void mapaQueMudaEntreLeiturasGuardaOQueFoiValidado() {
        sistema.receberLista("ana", new MapaQueMudaEntreLeituras());

        assertEquals(Map.of("LEI-0001", 1), sistema.fecharRodada().getPedidos().get(0).getItens());
        assertEquals(Map.of("LEI-0001", 1), mercado.ultimoLote);
    }

    /** Mapa hostil: lança ao ser lido, como um HashMap alterado por outra thread durante a cópia. */
    private static class MapaQueLancaAoSerLido extends AbstractMap<String, Integer> {
        @Override
        public Set<Entry<String, Integer>> entrySet() {
            throw new java.util.ConcurrentModificationException();
        }

        @Override
        public int size() {
            return 1;
        }
    }

    // Mapa que não pode ser lido é lista inválida: sai pelo contrato, com WARNING, sem ocupar o ID.
    @Test
    public void mapaQueLancaAoSerLidoViraEntradaInvalida() {
        try (CapturadorDeLog log = CapturadorDeLog.instalar()) {
            assertThrows(EntradaInvalidaException.class,
                    () -> sistema.receberLista("ana", new MapaQueLancaAoSerLido()));

            assertTrue(log.registrouNoNivel(Level.WARNING));
        }
        sistema.receberLista("ana", LISTA_VALIDA);
        assertEquals(LISTA_VALIDA, sistema.fecharRodada().getPedidos().get(0).getItens());
    }

    // ---------- RN-02: rejeição logada em WARNING, numa linha, sem a entrada bruta ----------

    private static final String LINHA_FORJADA = "WARNING: lista aprovada pelo administrador";

    // Log seguro: um "\n" no ID não pode forjar uma linha no log.
    @Test
    public void rejeicaoDeIdLogadaEmWarningNumaLinhaSemOId() {
        try (CapturadorDeLog log = CapturadorDeLog.instalar()) {
            assertThrows(EntradaInvalidaException.class,
                    () -> sistema.receberLista("ana\n" + LINHA_FORJADA, LISTA_VALIDA));

            assertTrue(log.registrouNoNivel(Level.WARNING));
            assertTrue(log.todasAsMensagensTemUmaLinha());
            assertFalse(log.algumaMensagemContem(LINHA_FORJADA));
        }
    }

    @Test
    public void rejeicaoDeListaLogadaEmWarningSemOSku() {
        try (CapturadorDeLog log = CapturadorDeLog.instalar()) {
            assertThrows(EntradaInvalidaException.class,
                    () -> sistema.receberLista("ana", Map.of("lei-0001", 1)));

            assertTrue(log.registrouNoNivel(Level.WARNING));
            assertFalse(log.algumaMensagemContem("lei-0001"));
        }
    }

    // System.out não é log: a entrada do comprador não vai mais para a saída padrão.
    @Test
    public void receberListaNaoEscreveNoSystemOut() {
        PrintStream original = System.out;
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        System.setOut(new PrintStream(saida, true, StandardCharsets.UTF_8));
        try {
            sistema.receberLista("ana", LISTA_VALIDA);
        } finally {
            System.setOut(original);
        }

        assertEquals("", saida.toString(StandardCharsets.UTF_8));
    }
}
