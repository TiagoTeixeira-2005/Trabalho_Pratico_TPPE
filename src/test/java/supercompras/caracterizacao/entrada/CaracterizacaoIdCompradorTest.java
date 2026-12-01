package supercompras.caracterizacao.entrada;

import static org.junit.Assert.assertEquals;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

import supercompras.Mercado;
import supercompras.Pedido;
import supercompras.PedidoRepositorio;
import supercompras.SistemaCompras;

/**
 * CARACTERIZAÇÃO (dupla A, Caio): registra o que o legado faz HOJE com o identificador do comprador.
 *
 * Todos estes testes passam no legado e documentam comportamento ERRADO: o legado aceita qualquer ID.
 * Na Fase 3, o commit test: da RN-01 substitui cada um deles por um teste que exige EntradaInvalidaException.
 *
 * Smell associado: falta de barricada / validação na fronteira (SistemaCompras.receberLista, linhas 22-28).
 */
public class CaracterizacaoIdCompradorTest {

    private static final String PROTOCOLO = "PROTO-1";
    private static final Map<String, Integer> LISTA_VALIDA = Map.of("LEI-0001", 1);

    /** Mercado que cota qualquer SKU a 2,00, sem frete, e sempre devolve o mesmo protocolo. */
    private static class MercadoFixo implements Mercado {
        @Override
        public String nome() {
            return "Mercado A";
        }

        @Override
        public Map<String, BigDecimal> cotarPrecosUnitarios(Map<String, Integer> itens) {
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
            return PROTOCOLO;
        }
    }

    /** Repositório que descarta tudo: estes testes olham só o ResultadoRodada. */
    private static class RepositorioNulo implements PedidoRepositorio {
        @Override
        public void salvar(Pedido pedido) {
        }

        @Override
        public List<Pedido> buscarPorComprador(String compradorId) {
            return List.of();
        }
    }

    /** Recebe uma lista com o ID informado, fecha a rodada e confere que o pedido saiu com esse ID. */
    private void assertLegadoAceitaId(String compradorId) {
        SistemaCompras sistema = new SistemaCompras(List.of(new MercadoFixo()), new RepositorioNulo());

        sistema.receberLista(compradorId, LISTA_VALIDA);
        List<Pedido> pedidos = sistema.fecharRodada().getPedidos();

        assertEquals(1, pedidos.size());
        assertEquals(compradorId, pedidos.get(0).getCompradorId());
        assertEquals(PROTOCOLO + "-" + compradorId, pedidos.get(0).getId());
    }

    // legado: viola RN-01 (só minúsculas)
    @Test
    public void legadoAceitaIdComLetraMaiuscula() {
        assertLegadoAceitaId("Ana");
    }

    // legado: viola RN-01 (vazio)
    @Test
    public void legadoAceitaIdVazio() {
        assertLegadoAceitaId("");
    }

    // legado: viola RN-01 (nulo). O pedido sai com ID "PROTO-1-null".
    @Test
    public void legadoAceitaIdNulo() {
        assertLegadoAceitaId(null);
    }

    // legado: viola RN-01 (mínimo de 3 caracteres)
    @Test
    public void legadoAceitaIdComMenosDeTresCaracteres() {
        assertLegadoAceitaId("ab");
    }

    // legado: viola RN-01 (máximo de 30 caracteres)
    @Test
    public void legadoAceitaIdComMaisDeTrintaCaracteres() {
        assertLegadoAceitaId("a".repeat(31));
    }

    // legado: viola RN-01 (espaço não é permitido)
    @Test
    public void legadoAceitaIdComEspaco() {
        assertLegadoAceitaId("ana silva");
    }

    // legado: viola RN-01 e abre caminho para log injection (RN-11)
    @Test
    public void legadoAceitaIdComQuebraDeLinha() {
        assertLegadoAceitaId("ana\n");
    }

    // legado: viola RN-01 (acentos não são ASCII)
    @Test
    public void legadoAceitaIdComAcento() {
        assertLegadoAceitaId("joão");
    }

    // legado: viola RN-01 (dígitos árabe-índicos não são dígitos ASCII)
    @Test
    public void legadoAceitaIdComDigitosDeOutroAlfabeto() {
        assertLegadoAceitaId("ana١٢٣");
    }

    // legado: viola RN-01 (precisa começar por letra minúscula ou dígito)
    @Test
    public void legadoAceitaIdComecandoPorPonto() {
        assertLegadoAceitaId(".ana");
    }
}
