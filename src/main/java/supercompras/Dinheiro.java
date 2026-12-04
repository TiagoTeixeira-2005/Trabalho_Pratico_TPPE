package supercompras;

import java.math.BigDecimal;
import java.math.RoundingMode;

final class Dinheiro {

    private Dinheiro() {
    }

    static long emCentavos(BigDecimal valor) {
        return valor.movePointRight(2).longValueExact();
    }

    static BigDecimal deCentavos(long centavos) {
        return BigDecimal.valueOf(centavos, 2);
    }

    static BigDecimal arredondar(BigDecimal valor) {
        return valor.setScale(2, RoundingMode.HALF_EVEN);
    }
}
