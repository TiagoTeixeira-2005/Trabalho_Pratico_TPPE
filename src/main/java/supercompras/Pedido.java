package supercompras;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

public class Pedido {
    private String id;
    private String compradorId;
    private String mercado;
    private String protocolo;
    private Map<String, Integer> itens = new HashMap<>();
    private Map<String, BigDecimal> valoresPorSku = new HashMap<>();
    private BigDecimal subtotal;
    private BigDecimal frete;
    private BigDecimal total;

    public String getId() { return id; }
    void setId(String id) { this.id = id; }
    public String getCompradorId() { return compradorId; }
    void setCompradorId(String compradorId) { this.compradorId = compradorId; }
    public String getMercado() { return mercado; }
    void setMercado(String mercado) { this.mercado = mercado; }
    public String getProtocolo() { return protocolo; }
    void setProtocolo(String protocolo) { this.protocolo = protocolo; }
    public Map<String, Integer> getItens() { return Collections.unmodifiableMap(itens); }
    void setItens(Map<String, Integer> itens) { this.itens = new TreeMap<>(itens); }
    public Map<String, BigDecimal> getValoresPorSku() { return Collections.unmodifiableMap(valoresPorSku); }
    void setValoresPorSku(Map<String, BigDecimal> v) { this.valoresPorSku = new TreeMap<>(v); }
    public BigDecimal getSubtotal() { return subtotal; }
    void setSubtotal(BigDecimal subtotal) { this.subtotal = subtotal; }
    public BigDecimal getFrete() { return frete; }
    void setFrete(BigDecimal frete) { this.frete = frete; }
    public BigDecimal getTotal() { return total; }
    void setTotal(BigDecimal total) { this.total = total; }
}
