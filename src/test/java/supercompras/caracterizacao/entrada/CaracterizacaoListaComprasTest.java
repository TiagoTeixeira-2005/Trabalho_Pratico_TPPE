package supercompras.caracterizacao.entrada;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

import supercompras.Mercado;
import supercompras.Pedido;
import supercompras.PedidoRepositorio;
import supercompras.SistemaCompras;
import supercompras.SemCotacaoValidaException;

/**
 * CARACTERIZAÇÃO (dupla A, Vilmar): registra o que o legado faz HOJE com o CONTEÚDO da lista de compras.
 *
 * Todos estes testes passam no legado e documentam comportamento ERRADO: receberLista guarda qualquer mapa,
 * sem olhar SKU, quantidade nem tamanho.
 *
 * Smells associados:
 *  - Falta de barricada na fronteira: SistemaCompras.receberLista, linhas 22-28.
 *  - null como sinal: "if (itens == null) return;" (linhas 24-26) descarta a entrada em silêncio.
 *  - Falha longe da origem: valor ou chave nulos são aceitos em receberLista e só quebram depois,
 *    com NullPointerException dentro de fecharRodada.
 *
 * Os testes usam só a API do contrato, para continuarem compilando depois da refatoração.
 */
public class CaracterizacaoListaComprasTest {

    private static final String COMPRADOR = "ana";
    private static final String PROTOCOLO = "PROTO-1";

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

    private static SistemaCompras novoSistema() {
        return new SistemaCompras(List.of(new MercadoFixo()), new RepositorioNulo());
    }

    /** Recebe a lista, fecha a rodada e confere que ela virou um pedido, exatamente como foi enviada. */
    private static void assertLegadoAceitaLista(Map<String, Integer> itens) {
        SistemaCompras sistema = novoSistema();

        sistema.receberLista(COMPRADOR, itens);
        List<Pedido> pedidos = sistema.fecharRodada().getPedidos();

        assertEquals(1, pedidos.size());
        assertEquals(COMPRADOR, pedidos.get(0).getCompradorId());
        assertEquals(itens, pedidos.get(0).getItens());
    }

    /** Lista com n SKUs válidos e distintos (AAA-0001, AAA-0002, ...), cada um com quantidade 1. */
    private static Map<String, Integer> listaComItens(int n) {
        Map<String, Integer> itens = new HashMap<>();
        for (int i = 1; i <= n; i++) {
            itens.put(String.format("AAA-%04d", i), 1);
        }
        return itens;
    }


    // legado: viola RN-02 (SKU só com letras maiúsculas)
    @Test
    public void legadoAceitaSkuMinusculo() {
        assertLegadoAceitaLista(Map.of("lei-0001", 1));
    }

    // legado: viola RN-02 (falta o hífen)
    @Test
    public void legadoAceitaSkuForaDoFormato() {
        assertLegadoAceitaLista(Map.of("LEI0001", 1));
    }

    // legado: viola RN-02 (o \n no fim também abre caminho para log injection, RN-11)
    @Test
    public void legadoAceitaSkuComQuebraDeLinha() {
        assertLegadoAceitaLista(Map.of("LEI-0001\n", 1));
    }

    // legado: viola RN-02 (dígitos árabe-índicos não são dígitos ASCII)
    @Test
    public void legadoAceitaSkuComDigitosDeOutroAlfabeto() {
        assertLegadoAceitaLista(Map.of("LEI-٠٠٠١", 1));
    }

    // ---------- Quantidade (1 a 999) ----------

    // legado: viola RN-02 (quantidade mínima é 1)
    @Test
    public void legadoAceitaQuantidadeZero() {
        assertLegadoAceitaLista(Map.of("LEI-0001", 0));
    }

    // legado: viola RN-02 (quantidade negativa gera valor negativo no pedido)
    @Test
    public void legadoAceitaQuantidadeNegativa() {
        assertLegadoAceitaLista(Map.of("LEI-0001", -3));
    }

    // legado: viola RN-02 (quantidade máxima é 999)
    @Test
    public void legadoAceitaQuantidadeAcimaDe999() {
        assertLegadoAceitaLista(Map.of("LEI-0001", 1000));
    }

    // ---------- Tamanho da lista (1 a 20 itens) ----------

    // legado: viola RN-02 (lista precisa ter pelo menos 1 item). Sai um pedido sem itens.
    @Test
    public void legadoAceitaListaVazia() {
        assertLegadoAceitaLista(Map.of());
    }

    // legado: viola RN-02 (lista tem no máximo 20 itens)
    @Test
    public void legadoAceitaListaComVinteEUmItens() {
        assertLegadoAceitaLista(listaComItens(21));
    }

    // ---------- Nulos ----------

    // legado: viola RN-02 (null como sinal). A lista nula é descartada em silêncio, sem exceção:
    // a rodada fecha normalmente e o comprador simplesmente não aparece.
    @Test
    public void legadoIgnoraMapaNuloSemErro() {
        SistemaCompras sistema = novoSistema();

        sistema.receberLista(COMPRADOR, null);
        List<Pedido> pedidos = sistema.fecharRodada().getPedidos();

        assertTrue(pedidos.isEmpty());
    }

    // legado: viola RN-02 (falha longe da origem). receberLista aceita a quantidade nula sem reclamar;
    // o erro só aparece no fecharRodada, como NullPointerException, em vez de EntradaInvalidaException.
    @Test
    public void legadoAceitaQuantidadeNulaEQuebraSoNoFecharRodada() {
        SistemaCompras sistema = novoSistema();
        Map<String, Integer> itens = new HashMap<>();
        itens.put("LEI-0001", null);

        sistema.receberLista(COMPRADOR, itens);

        assertThrows(SemCotacaoValidaException.class, sistema::fecharRodada);
    }

    // legado: viola RN-02 (falha longe da origem). receberLista aceita o SKU nulo sem reclamar;
    // o erro só aparece no fecharRodada, como NullPointerException, em vez de EntradaInvalidaException.
    @Test
    public void legadoAceitaSkuNuloEQuebraSoNoFecharRodada() {
        SistemaCompras sistema = novoSistema();
        Map<String, Integer> itens = new HashMap<>();
        itens.put(null, 1);

        sistema.receberLista(COMPRADOR, itens);

        assertThrows(NullPointerException.class, sistema::fecharRodada);
    }
}
