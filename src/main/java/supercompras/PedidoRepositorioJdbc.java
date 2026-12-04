package supercompras;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class PedidoRepositorioJdbc implements PedidoRepositorio {
    
	private static final String SELECTITENS = "SELECT * FROM pedido_item WHERE pedido_id = '";

	private static final String SELECTPEDIDO = "SELECT * FROM pedido WHERE comprador_id = '";

	private static final String INSERTITEM = "INSERT INTO pedido_item VALUES ('";

	private static final String INSERTPEDIDO = "INSERT INTO pedido VALUES ('";

	private static final String CRIARTABELAITEM = "CREATE TABLE IF NOT EXISTS pedido_item (pedido_id VARCHAR(200), sku VARCHAR(20), "
	        + "quantidade INT, valor DECIMAL(19,2))";

	private static final String CRIARTABELAPEDIDO = "CREATE TABLE IF NOT EXISTS pedido (id VARCHAR(200) PRIMARY KEY, comprador_id VARCHAR(100), "
	        + "mercado VARCHAR(200), protocolo VARCHAR(200), subtotal DECIMAL(19,2), frete DECIMAL(19,2), total DECIMAL(19,2))";
    
	private final Connection c;

    public PedidoRepositorioJdbc(Connection c) {
        this.c = c;
        try {
            Statement s = c.createStatement();
            s.execute(CRIARTABELAPEDIDO);
            s.execute(CRIARTABELAITEM);
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public void salvar(Pedido p) {
        try {
            Statement s = c.createStatement();
            s.executeUpdate(INSERTPEDIDO + p.getId() + "', '" + p.getCompradorId() + "', '"
                    + p.getMercado() + "', '" + p.getProtocolo() + "', " + p.getSubtotal() + ", " + p.getFrete()
                    + ", " + p.getTotal() + ")");
            for (Map.Entry<String, Integer> e : p.getItens().entrySet()) {
                s.executeUpdate(INSERTITEM + p.getId() + "', '" + e.getKey() + "', "
                        + e.getValue() + ", " + p.getValoresPorSku().get(e.getKey()) + ")");
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public List<Pedido> buscarPorComprador(String compradorId) {
        List<Pedido> r = new ArrayList<>();
        try {
            Statement s = c.createStatement();
            ResultSet rs = s.executeQuery(SELECTPEDIDO + compradorId + "'");
            while (rs.next()) {
                Pedido p = mapearPedido(rs);
                carregarItens(p);
                r.add(p);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return r;
    }

	private void carregarItens(Pedido p) throws SQLException {
		Statement s2 = c.createStatement();
		ResultSet ri = s2.executeQuery(SELECTITENS + p.getId() + "'");
		while (ri.next()) {
		    p.getItens().put(ri.getString("sku"), ri.getInt("quantidade"));
		    p.getValoresPorSku().put(ri.getString("sku"), ri.getBigDecimal("valor"));
		}
	}

	private Pedido mapearPedido(ResultSet rs) throws SQLException {
		Pedido p = new Pedido();
		p.setId(rs.getString("id"));
		p.setCompradorId(rs.getString("comprador_id"));
		p.setMercado(rs.getString("mercado"));
		p.setProtocolo(rs.getString("protocolo"));
		p.setSubtotal(rs.getBigDecimal("subtotal"));
		p.setFrete(rs.getBigDecimal("frete"));
		p.setTotal(rs.getBigDecimal("total"));
		return p;
	}
}
