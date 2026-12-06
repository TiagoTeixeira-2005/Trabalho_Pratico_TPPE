package supercompras;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.PreparedStatement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.math.BigDecimal;
import java.util.TreeMap;


public class PedidoRepositorioJdbc implements PedidoRepositorio {
    
	private static final String SELECTITENS = "SELECT * FROM pedido_item WHERE pedido_id = ?";

	private static final String SELECTPEDIDO = "SELECT * FROM pedido WHERE comprador_id = ?";

	private static final String INSERTITEM = "INSERT INTO pedido_item VALUES (?, ?, ?, ?)";

	private static final String INSERTPEDIDO = "INSERT INTO pedido VALUES (?, ?, ?, ?, ?, ?, ?)";

	private static final String CRIARTABELAITEM = "CREATE TABLE IF NOT EXISTS pedido_item (pedido_id VARCHAR(200), sku VARCHAR(20), "
	        + "quantidade INT, valor DECIMAL(19,2))";

	private static final String CRIARTABELAPEDIDO = "CREATE TABLE IF NOT EXISTS pedido (id VARCHAR(200) PRIMARY KEY, comprador_id VARCHAR(100), "
	        + "mercado VARCHAR(200), protocolo VARCHAR(200), subtotal DECIMAL(19,2), frete DECIMAL(19,2), total DECIMAL(19,2))";
    
	private final Connection c;

    public PedidoRepositorioJdbc(Connection c) {
        this.c = c;
        try (Statement s = c.createStatement()) {
            s.execute(CRIARTABELAPEDIDO);
            s.execute(CRIARTABELAITEM);
        } catch (SQLException e) {
        	 throw new PersistenciaException("Falha ao criar o esquema do banco", e);
        }
    }

    public void salvar(Pedido p) {
    	boolean autoCommitOriginal = true;
    	PersistenciaException falha = null;
    	try {
    		
    		autoCommitOriginal = c.getAutoCommit();
    		c.setAutoCommit(false);
    		gravar(p);
            c.commit();
        } catch (SQLException e) {
        	
        	falha = new PersistenciaException("Falha ao salvar pedido", e);
        	try {
        		
        		c.rollback();
        	} catch (SQLException ex) {
        		falha.addSuppressed(ex);
        	}
    	}finally {
    		try {
    			
    			c.setAutoCommit(autoCommitOriginal);
    		}catch (SQLException e) {
    			
    			if(falha == null) {
    				falha = new PersistenciaException("Falha ao restaurar o autocommit", e);
    			}else {
    				falha.addSuppressed(e);
    			}
    		}
    	}
    	if (falha != null) {
            throw falha;
        }
    }
	
	private void gravar (Pedido p) throws SQLException{
		try (PreparedStatement psPedido = c.prepareStatement(INSERTPEDIDO);
	    		PreparedStatement psItem = c.prepareStatement(INSERTITEM)){
	            	
	        		c.setAutoCommit(false);
	        		psPedido.setString(1, p.getId());
	        		psPedido.setString(2, p.getCompradorId());
	        		psPedido.setString(3, p.getMercado());
	        		psPedido.setString(4, p.getProtocolo());
	        		psPedido.setBigDecimal(5, p.getSubtotal());
	        		psPedido.setBigDecimal(6, p.getFrete());
	        		psPedido.setBigDecimal(7, p.getTotal());
	        		psPedido.executeUpdate();
	            for (Map.Entry<String, Integer> e : p.getItens().entrySet()) {
	                
	            	psItem.setString(1, p.getId());
	            	psItem.setString(2, e.getKey());
	            	psItem.setInt(3, e.getValue());
	            	psItem.setBigDecimal(4, p.getValoresPorSku().get(e.getKey()));
	            	psItem.executeUpdate();
	            }
		}
	}

    public List<Pedido> buscarPorComprador(String compradorId) {
        List<Pedido> r = new ArrayList<>();
        if (!ValidadorEntrada.compradorValido(compradorId)) {
            return r;
        }
        try (PreparedStatement ps = c.prepareStatement(SELECTPEDIDO) ) {
            ps.setString(1, compradorId);
        	try(ResultSet rs = ps.executeQuery()){
	            while (rs.next()) {
	                Pedido p = mapearPedido(rs);
	                carregarItens(p);
	                r.add(p);
	            }
        	}
        } catch (SQLException e) {
        	throw new PersistenciaException("Falha ao buscar pedidos do comprador", e);
        }
        return r;
    }

	private void carregarItens(Pedido p) throws SQLException {
		try(PreparedStatement ps = c.prepareStatement(SELECTITENS)){
			ps.setString(1, p.getId());
			try(ResultSet ri = ps.executeQuery()){
				Map<String, Integer> itens = new TreeMap<>();
				Map<String, BigDecimal> valores = new TreeMap<>();
				while (ri.next()) {
					itens.put(ri.getString("sku"), ri.getInt("quantidade"));
					valores.put(ri.getString("sku"), ri.getBigDecimal("valor"));
				}
				p.setItens(itens);
				p.setValoresPorSku(valores);
			}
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
