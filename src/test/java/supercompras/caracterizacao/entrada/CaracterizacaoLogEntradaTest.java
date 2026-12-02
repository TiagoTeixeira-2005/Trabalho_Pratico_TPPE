package supercompras.caracterizacao.entrada;

import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import supercompras.Mercado;
import supercompras.MercadoIndisponivelException;
import supercompras.Pedido;
import supercompras.PedidoRepositorio;
import supercompras.SistemaCompras;
import supercompras.suporte.CapturadorDeLog;

/**
 * CARACTERIZAÇÃO (dupla A, Vilmar): registra como o legado faz "log" HOJE.
 *
 * Todos estes testes passam no legado e documentam comportamento ERRADO:
 *  - a entrada bruta do comprador vai direto para o System.out (linha 23);
 *  - nada é registrado no java.util.logging (é ali que a suíte oculta procura o WARNING);
 *  - uma quebra de linha no ID do comprador ou no nome do mercado (linha 64) forja uma linha falsa
 *    na saída (log injection).
 *
 *
 * Smells associados: System.out como log / log inseguro (SistemaCompras, linhas 23 e 64).
 */
public class CaracterizacaoLogEntradaTest {

    private static final String LINHA_FORJADA = "WARNING: lista aprovada pelo administrador";

    private final ByteArrayOutputStream saidaCapturada = new ByteArrayOutputStream();
    private PrintStream saidaOriginal;

    /** Troca o System.out por um buffer, para o teste ler o que o legado imprime. */
    @Before
    public void capturarSystemOut() {
        saidaOriginal = System.out;
        System.setOut(new PrintStream(saidaCapturada, true, StandardCharsets.UTF_8));
    }

    /** Devolve o System.out original, mesmo se o teste falhar. */
    @After
    public void restaurarSystemOut() {
        System.setOut(saidaOriginal);
    }

    /** Linhas impressas no System.out até agora (\n e \r\n contam como quebra, como num arquivo de log). */
    private String[] linhasDaSaida() {
        return saidaCapturada.toString(StandardCharsets.UTF_8).split("\\R");
    }

    private boolean algumaLinhaComecaCom(String inicio) {
        for (String linha : linhasDaSaida()) {
            if (linha.startsWith(inicio)) {
                return true;
            }
        }
        return false;
    }

    /** Mercado que cota qualquer SKU a 2,00, sem frete, e sempre devolve o mesmo protocolo. */
    private static class MercadoFixo implements Mercado {
        private final String nome;

        MercadoFixo(String nome) {
            this.nome = nome;
        }

        @Override
        public String nome() {
            return nome;
        }

        @Override
        public Map<String, BigDecimal> cotarPrecosUnitarios(Map<String, Integer> itens)
                throws MercadoIndisponivelException {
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

    /** Mercado hostil: o nome vem de fora (não confiável) e a cotação sempre falha. */
    private static class MercadoForaDoAr extends MercadoFixo {
        MercadoForaDoAr(String nome) {
            super(nome);
        }

        @Override
        public Map<String, BigDecimal> cotarPrecosUnitarios(Map<String, Integer> itens)
                throws MercadoIndisponivelException {
            throw new MercadoIndisponivelException("fora do ar");
        }
    }

    /** Repositório que descarta tudo: estes testes olham só a saída e o log. */
    private static class RepositorioNulo implements PedidoRepositorio {
        @Override
        public void salvar(Pedido pedido) {
        }

        @Override
        public List<Pedido> buscarPorComprador(String compradorId) {
            return List.of();
        }
    }

    private static SistemaCompras sistemaCom(Mercado... mercados) {
        return new SistemaCompras(List.of(mercados), new RepositorioNulo());
    }

    // legado: viola RN-02 (o log não pode conter a entrada bruta) e usa System.out como log.
    @Test
    public void legadoEscreveEntradaBrutaNoSystemOut() {
        SistemaCompras sistema = sistemaCom(new MercadoFixo("Mercado A"));

        sistema.receberLista("ana", Map.of("LEI-0001", 2));

        String saida = saidaCapturada.toString(StandardCharsets.UTF_8);
        assertTrue(saida.contains("ana"));
        assertTrue(saida.contains("LEI-0001=2"));
    }

    // legado: viola RN-02 (rejeição logada em WARNING). Entrada inválida não gera nenhum registro
    // no java.util.logging: a única "trilha" é o System.out.
    @Test
    public void legadoNaoRegistraEntradaInvalidaNoLogging() {
        SistemaCompras sistema = sistemaCom(new MercadoFixo("Mercado A"));

        try (CapturadorDeLog log = CapturadorDeLog.instalar()) {
            sistema.receberLista("ANA", Map.of("lei-0001", 0));

            assertTrue(log.vazio());
        }
    }

    // legado: viola RN-11 (log injection). O \n no ID do comprador quebra a linha do "log"
    // e o resto do ID vira uma linha nova, que parece escrita pelo sistema.
    @Test
    public void legadoPermiteQuebraDeLinhaNoIdForjarLinhaNoLog() {
        SistemaCompras sistema = sistemaCom(new MercadoFixo("Mercado A"));

        sistema.receberLista("ana\n" + LINHA_FORJADA, Map.of("LEI-0001", 1));

        assertTrue(algumaLinhaComecaCom(LINHA_FORJADA));
    }

    // legado: viola RN-11 (log injection). O nome do mercado vem de um sistema externo não confiável;
    // quando a cotação falha, ele é impresso sem sanitizar (linha 64) e forja uma linha.
    @Test
    public void legadoPermiteQuebraDeLinhaNoNomeDoMercadoForjarLinhaNoLog() {
        SistemaCompras sistema = sistemaCom(
                new MercadoForaDoAr("Mercado B\n" + LINHA_FORJADA),
                new MercadoFixo("Mercado A"));
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        sistema.fecharRodada();

        assertTrue(algumaLinhaComecaCom(LINHA_FORJADA));
    }
}
