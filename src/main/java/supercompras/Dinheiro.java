package supercompras;

import java.math.BigDecimal;

final class Dinheiro {

    private Dinheiro() {
    }

    static long emCentavos(BigDecimal valor) {
        return valor.movePointRight(2).longValueExact();
    }

    static BigDecimal deCentavos(long centavos) {
        return BigDecimal.valueOf(centavos, 2);
    }
}
