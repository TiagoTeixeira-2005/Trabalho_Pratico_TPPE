package supercompras.entrada;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;

import org.junit.Test;

import supercompras.Mercado;
import supercompras.MercadoIndisponivelException;
import supercompras.Pedido;
import supercompras.PedidoRepositorio;
import supercompras.SistemaCompras;
import supercompras.suporte.CapturadorDeLog;

/**
 * RN-11, parte de logs (dupla A): todo valor externo que vai para o log passa por LogSeguro.
 * O nome do mercado vem de um sistema externo não confiável. Quando a cotação dele falha, a falha é
 * registrada no java.util.logging em WARNING, numa única linha: um "\n" ou "\r" no nome não pode forjar
 * uma linha falsa no log (log injection). O nome continua aparecendo, sanitizado, para identificar quem falhou.
 */
public class LogSeguroTest {

    private static final String LINHA_FORJADA = "WARNING: lista aprovada pelo administrador";

    /** Mercado que cota qualquer SKU a 2,00, sem frete, e sempre compra. */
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

    private static class RepositorioNulo implements PedidoRepositorio {
        @Override
        public void salvar(Pedido pedido) {
        }

        @Override
        public List<Pedido> buscarPorComprador(String compradorId) {
            return List.of();
        }
    }

    /** Fecha uma rodada em que o mercado com o nome hostil falha e o "Mercado A" vence. */
    private static void fecharRodadaComMercadoQueFalha(String nomeHostil) {
        SistemaCompras sistema = new SistemaCompras(
                List.of(new MercadoForaDoAr(nomeHostil), new MercadoFixo("Mercado A")),
                new RepositorioNulo());
        sistema.receberLista("ana", Map.of("LEI-0001", 1));
        sistema.fecharRodada();
    }

    @Test
    public void falhaNaCotacaoLogadaEmWarningNumaLinhaMesmoComQuebraDeLinhaNoNome() {
        try (CapturadorDeLog log = CapturadorDeLog.instalar()) {
            fecharRodadaComMercadoQueFalha("Mercado B\n" + LINHA_FORJADA);

            assertTrue(log.registrouNoNivel(Level.WARNING));
            assertTrue(log.todasAsMensagensTemUmaLinha());
            assertTrue(log.algumaMensagemContem("Mercado B"));
        }
    }

    // "\r" sozinho também quebra a linha em vários leitores de log.
    @Test
    public void retornoDeCarroNoNomeTambemNaoForjaLinha() {
        try (CapturadorDeLog log = CapturadorDeLog.instalar()) {
            fecharRodadaComMercadoQueFalha("Mercado B\r" + LINHA_FORJADA);

            assertTrue(log.registrouNoNivel(Level.WARNING));
            assertTrue(log.todasAsMensagensTemUmaLinha());
        }
    }

    // System.out não é log: a falha na cotação não vai mais para a saída padrão.
    @Test
    public void falhaNaCotacaoNaoEscreveNoSystemOut() {
        PrintStream original = System.out;
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        System.setOut(new PrintStream(saida, true, StandardCharsets.UTF_8));
        try {
            fecharRodadaComMercadoQueFalha("Mercado B");
        } finally {
            System.setOut(original);
        }

        assertEquals("", saida.toString(StandardCharsets.UTF_8));
    }
}
