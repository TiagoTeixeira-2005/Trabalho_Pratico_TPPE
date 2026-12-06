package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertFalse;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;


public class PedidoRepositorioJdbcTest {
	
	private Connection conexao;
	private PedidoRepositorioJdbc repositorio;
	
	@Before
	public void prepararBase() throws SQLException {
		
		String url = "jdbc:h2:mem:supercompras_" + UUID.randomUUID().toString().replace("-", "") + ";DB_CLOSE_DELAY=-1";
		conexao = DriverManager.getConnection(url);
		repositorio = new PedidoRepositorioJdbc(conexao);
	}
	
	@After
	public void fecharBase() throws SQLException {
		conexao.close();
	}
	
	private static Pedido novoPedido(String id, String comprador, String mercado) {
		
		Pedido pedido = new Pedido();
		pedido.setId(id);
		pedido.setCompradorId(comprador);
		pedido.setMercado(mercado);
		pedido.setProtocolo("PROTO-"+id);
		pedido.setSubtotal(new BigDecimal("10.00"));
		pedido.setFrete(new BigDecimal("2.00"));
		pedido.setTotal(new BigDecimal("12.00"));
		pedido.setItens(new HashMap<>(Map.of("SKU1", 2)));
		pedido.setValoresPorSku(new HashMap<>(Map.of("SKU1", new BigDecimal("10.00"))));
		return pedido;
	}
	
	private static Pedido pedidoComItemInvalido(String id) {
	    Pedido pedido = novoPedido(id, "ana", "Mercado Central");
	    Map<String, Integer> itens = new HashMap<>(pedido.getItens());
		itens.put("SKU-COM-MAIS-DE-VINTE-CARACTERES", 1);
		pedido.setItens(itens);
		Map<String, BigDecimal> valores = new HashMap<>(pedido.getValoresPorSku());
		valores.put("SKU-COM-MAIS-DE-VINTE-CARACTERES", new BigDecimal("5.00"));
		pedido.setValoresPorSku(valores);
	    return pedido;
	}

	private Object rastreado(Object real, Class<?> tipo, List<boolean[]> recursos, boolean registrar) {
	    boolean[] fechado = new boolean[1];
	    if (registrar) {
	        recursos.add(fechado);
	    }
	    return Proxy.newProxyInstance(
	            tipo.getClassLoader(),
	            new Class<?>[] { tipo },
	            (proxy, metodo, args) -> {
	                if (metodo.getName().equals("close")) {
	                    fechado[0] = true;
	                }
	                Object resultado;
	                try {
	                    resultado = metodo.invoke(real, args);
	                } catch (InvocationTargetException e) {
	                    throw e.getCause();
	                }
	                if (resultado instanceof PreparedStatement) {
	                    return rastreado(resultado, PreparedStatement.class, recursos, true);
	                }
	                if (resultado instanceof Statement) {
	                    return rastreado(resultado, Statement.class, recursos, true);
	                }
	                if (resultado instanceof ResultSet) {
	                    return rastreado(resultado, ResultSet.class, recursos, true);
	                }
	                return resultado;
	            });
	}
	
	@Test
	public void salvaEBuscaPedidoComItens() {
		
		repositorio.salvar(novoPedido("p1-ana","ana", "Mercado Central"));
		
		List<Pedido> encontrados = repositorio.buscarPorComprador("ana");
		assertEquals(1,encontrados.size());
		
		Pedido pedido = encontrados.get(0);
		assertEquals("p1-ana", pedido.getId());
		assertEquals("ana", pedido.getCompradorId());
		assertEquals("Mercado Central", pedido.getMercado());
		assertEquals("PROTO-p1-ana", pedido.getProtocolo());
		assertEquals(new BigDecimal("10.00"), pedido.getSubtotal());
		assertEquals(new BigDecimal("2.00"), pedido.getFrete());
		assertEquals(new BigDecimal("12.00"), pedido.getTotal());
		assertEquals(1, pedido.getItens().size());
		assertEquals(Integer.valueOf(2), pedido.getItens().get("SKU1"));
		assertEquals(new BigDecimal("10.00"), pedido.getValoresPorSku().get("SKU1"));
	}
	
	@Test
	public void buscaDeCompradorInexistente() {
		
		repositorio.salvar(novoPedido("p1-ana","ana","Mercado Central"));
		assertTrue(repositorio.buscarPorComprador("Tiago").isEmpty());
	}
	
	@Test
	public void protocoloNulo() {
		
		Pedido pedido = novoPedido("p1b-ana","ana","Mercado Central");
		pedido.setProtocolo(null);
		repositorio.salvar(pedido);
		List<Pedido> encontrados = repositorio.buscarPorComprador("ana");
		assertEquals(1,encontrados.size());
		assertNull(encontrados.get(0).getProtocolo());
	}
	
	@Test
	public void persisteNomeComApostrofo() {
	    repositorio.salvar(novoPedido("p2-ana", "ana", "Mercado d'Água"));

	    List<Pedido> encontrados = repositorio.buscarPorComprador("ana");

	    assertEquals(1, encontrados.size());
	    assertEquals("Mercado d'Água", encontrados.get(0).getMercado());
	}
	
	@Test
	public void persisteNomeComPontoEVirgula() {
	    String hostil = "x'); DROP TABLE pedido; --";
	    repositorio.salvar(novoPedido("p5-ana", "ana", hostil));
	    repositorio.salvar(novoPedido("p5-bia", "bia", "Mercado; Norte"));

	    List<Pedido> pedidoAna = repositorio.buscarPorComprador("ana");
	    List<Pedido> pedidoBia = repositorio.buscarPorComprador("bia");

	    assertEquals(1, pedidoAna.size());
	    assertEquals(hostil, pedidoAna.get(0).getMercado());
	    assertEquals(1, pedidoBia.size());
	    assertEquals("Mercado; Norte", pedidoBia.get(0).getMercado());
	}
	
	@Test
	public void NaoRetornaPedidosDeOutrosClientes() {
		repositorio.salvar(novoPedido("p3-ana", "ana", "Mercado Central"));
	    repositorio.salvar(novoPedido("p3-bia", "bia", "Mercado Norte"));
	    
	    List<Pedido> encontrados = repositorio.buscarPorComprador("x' OR '1'='1");
	    assertTrue(encontrados.isEmpty());
	}
	
	@Test
	public void BuscaRetornaApenasComprador() {
		repositorio.salvar(novoPedido("p4-ana", "ana", "Mercado Central"));
		repositorio.salvar(novoPedido("p4-bia", "bia", "Mercado Norte"));
		
		List<Pedido> encontrados = repositorio.buscarPorComprador("ana");
		assertEquals(1, encontrados.size());
		assertEquals("ana", encontrados.get(0).getCompradorId());
	}
	
	@Test
	public void SalvarLancaPersistenciaException (){
		repositorio.salvar(novoPedido("p6-ana","ana","Mercado Central"));
		PersistenciaException e = assertThrows(PersistenciaException.class, () -> repositorio.salvar(novoPedido("p6-ana","ana","Mercado Central")));
		
		assertNotNull(e.getCause());
	}
	
	@Test
	public void falhaBuscaCompradorLancaPersistenciaException() throws SQLException {
		conexao.close();
		PersistenciaException e = assertThrows(PersistenciaException.class, () -> repositorio.buscarPorComprador("ana"));
		
		assertNotNull(e.getCause());
	}
	
	@Test
	public void construtorLancaPesistenciaException() throws SQLException {
		String url = "jdbc:h2:mem:supercompras_" + UUID.randomUUID().toString().replace("-", "") + ";DB_CLOSE_DELAY=-1";
	    Connection fechada = DriverManager.getConnection(url);
	    fechada.close();

	    PersistenciaException e = assertThrows(PersistenciaException.class, () -> new PedidoRepositorioJdbc(fechada));

	    assertNotNull(e.getCause());
	}
	
	@Test
	public void DesfazPedido() throws SQLException {
		Pedido pedido = novoPedido ("P7-ana","ana","Mercado Central");
		Map<String, Integer> itens = new HashMap<>(pedido.getItens());
		itens.put("SKU-COM-MUITOS-CARACTERES-MESMO+20", 1);
		pedido.setItens(itens);
		Map<String, BigDecimal> valores = new HashMap<>(pedido.getValoresPorSku());
		valores.put("SKU-COM-MAIS-DE-VINTE-CARACTERES", new BigDecimal("5.00"));
		pedido.setValoresPorSku(valores);
		
		assertThrows(PersistenciaException.class, () -> repositorio.salvar(pedido));
		assertTrue(repositorio.buscarPorComprador("ana").isEmpty());
	}
	
	@Test
	public void NuncaFechaConexaoCompartilhada() throws SQLException {
		repositorio.salvar(novoPedido("p9-ana", "ana", "Mercado Central"));
	    assertFalse(conexao.isClosed());

	    assertThrows(PersistenciaException.class, () -> repositorio.salvar(pedidoComItemInvalido("p9-falha")));
	    assertFalse(conexao.isClosed());

	    assertEquals(1, repositorio.buscarPorComprador("ana").size());
	    assertFalse(conexao.isClosed());

	    assertTrue(repositorio.buscarPorComprador("x' OR '1'='1").isEmpty());
	    assertFalse(conexao.isClosed());
	}
	
	@Test
	public void RestauraAutocommitOriginalAposSucesso() throws SQLException {
	    for (boolean original : new boolean[] { true, false }) {
	        conexao.setAutoCommit(original);
	        repositorio.salvar(novoPedido("p8-ok-" + original, "ana", "Mercado Central"));

	        assertEquals(original, conexao.getAutoCommit());
	    }
	}

	@Test
	public void RestauraAutocommitOriginalAposFalha() throws SQLException {
	    for (boolean original : new boolean[] { true, false }) {
	        conexao.setAutoCommit(original);

	        assertThrows(PersistenciaException.class, () -> repositorio.salvar(pedidoComItemInvalido("p8-falha")));

	        assertEquals(original, conexao.getAutoCommit());
	    }
	}
	
	@Test
	public void fechaTodosOsRecursosJdbcEmSucessoEEmFalha() {
	    List<boolean[]> recursos = new ArrayList<>();
	    PedidoRepositorioJdbc repo = new PedidoRepositorioJdbc(
	            (Connection) rastreado(conexao, Connection.class, recursos, false));

	    repo.salvar(novoPedido("p10-ana", "ana", "Mercado Central"));
	    assertThrows(PersistenciaException.class,
	            () -> repo.salvar(pedidoComItemInvalido("p10-falha")));
	    assertEquals(1, repo.buscarPorComprador("ana").size());

	    assertFalse(recursos.isEmpty());
	    for (boolean[] fechado : recursos) {
	        assertTrue(fechado[0]);
	    }
	}
}