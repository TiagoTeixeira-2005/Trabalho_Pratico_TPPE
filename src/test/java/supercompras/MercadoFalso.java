package supercompras;

import java.math.BigDecimal;
import java.util.Map;

class MercadoFalso implements Mercado {
    interface Resposta<T> {
        T responder(Map<String, Integer> itens) throws MercadoIndisponivelException;
    }

    private final String nome;
    private Resposta<Map<String, BigDecimal>> cotacao;
    private Resposta<BigDecimal> frete;
    private Resposta<String> compra;

    Map<String, Integer> loteRecebido;
    int chamadasCotar = 0;
    int chamadasFrete = 0;
    int chamadasComprar = 0;

    MercadoFalso(String nome, Map<String, BigDecimal> precos, String frete, String protocolo) {
        this.nome = nome;
        BigDecimal valorFrete = new BigDecimal(frete);
        this.cotacao = itens -> precos;
        this.frete = itens -> valorFrete;
        this.compra = itens -> protocolo;
    }

    void aoCotar(Resposta<Map<String, BigDecimal>> resposta) {
        this.cotacao = resposta;
    }

    void aoCalcularFrete(Resposta<BigDecimal> resposta) {
        this.frete = resposta;
    }

    void aoComprar(Resposta<String> resposta) {
        this.compra = resposta;
    }

    @Override
    public String nome() {
        return nome;
    }

    @Override
    public Map<String, BigDecimal> cotarPrecosUnitarios(Map<String, Integer> itens)
            throws MercadoIndisponivelException {
        chamadasCotar++;
        loteRecebido = itens;
        return cotacao.responder(itens);
    }

    @Override
    public BigDecimal frete(Map<String, Integer> itens) throws MercadoIndisponivelException {
        chamadasFrete++;
        return frete.responder(itens);
    }

    @Override
    public String comprar(Map<String, Integer> itens, Map<String, BigDecimal> precosUnitarios)
            throws MercadoIndisponivelException {
        chamadasComprar++;
        return compra.responder(itens);
    }
}
