package supercompras;

import static org.junit.Assert.assertEquals;

import java.math.BigDecimal;
import org.junit.Test;

public class DinheiroTest {

    @Test
    public void emCentavosConverteReaisEmCentavos() {
        assertEquals(1050L, Dinheiro.emCentavos(new BigDecimal("10.50")));
    }

    @Test
    public void emCentavosAceitaValorComUmaCasa() {
        assertEquals(1050L, Dinheiro.emCentavos(new BigDecimal("10.5")));
    }

    @Test
    public void deCentavosDevolveValorComEscala2() {
        assertEquals(new BigDecimal("10.50"), Dinheiro.deCentavos(1050));
    }
}
