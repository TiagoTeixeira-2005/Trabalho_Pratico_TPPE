package supercompras;

import java.math.BigDecimal;
import java.util.Map;

class MercadoFalso implements Mercado {
    private final String nome;
    private final Map<String, BigDecimal> precos;
    private final BigDecimal frete;
    private final String protocolo;

    Map<String, Integer> loteRecebido;
    int chamadasCotar = 0;
    int chamadasFrete = 0;
    int chamadasComprar = 0;

    MercadoFalso(String nome, Map<String, BigDecimal> precos, String frete, String protocolo) {
        this.nome = nome;
        this.precos = precos;
        this.frete = new BigDecimal(frete);
        this.protocolo = protocolo;
    }

    @Override
    public String nome() {
        return nome;
    }

    @Override
    public Map<String, BigDecimal> cotarPrecosUnitarios(Map<String, Integer> itens) {
        chamadasCotar++;
        loteRecebido = itens;
        return precos;
    }

    @Override
    public BigDecimal frete(Map<String, Integer> itens) {
        chamadasFrete++;
        return frete;
    }

    @Override
    public String comprar(Map<String, Integer> itens, Map<String, BigDecimal> precosUnitarios) {
        chamadasComprar++;
        return protocolo;
    }
}
