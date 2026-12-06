package supercompras;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ResultadoRodada {
    String mercadoVencedor;
    String protocolo;
    BigDecimal totalLote;
    final List<Pedido> pedidos = new ArrayList<>();

    public String getMercadoVencedor() { return mercadoVencedor; }
    public String getProtocolo() { return protocolo; }
    public BigDecimal getTotalLote() { return totalLote; }
    public List<Pedido> getPedidos() { return Collections.unmodifiableList(pedidos); }
}
