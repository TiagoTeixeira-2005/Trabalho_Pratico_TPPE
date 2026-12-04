package supercompras;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class RepartidorMaiorResto {
    private RepartidorMaiorResto() {
    }

    static Map<String, BigDecimal> repartir(BigDecimal valor, Map<String, BigDecimal> pesos) {
        BigDecimal centavos = valor.movePointRight(2);
        BigDecimal pesoTotal = pesos.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        // Sem peso líquido, a divisão é igual entre os compradores.
        boolean pesosZerados = pesoTotal.signum() == 0;
        BigDecimal divisor = pesosZerados ? BigDecimal.valueOf(pesos.size()) : pesoTotal;
        Map<String, BigDecimal> parcelas = new HashMap<>();
        Map<String, BigDecimal> restos = new HashMap<>();
        BigDecimal centavosRestantes = centavos;
        for (Map.Entry<String, BigDecimal> entrada : pesos.entrySet()) {
            BigDecimal peso = pesosZerados ? BigDecimal.ONE : entrada.getValue();
            BigDecimal numerador = centavos.multiply(peso);
            BigDecimal parcelaEmCentavos = numerador.divide(divisor, 0, RoundingMode.FLOOR);
            parcelas.put(entrada.getKey(), parcelaEmCentavos.movePointLeft(2));
            restos.put(entrada.getKey(), numerador.subtract(parcelaEmCentavos.multiply(divisor)).abs());
            centavosRestantes = centavosRestantes.subtract(parcelaEmCentavos);
        }

        List<String> ordemDosRestos = new ArrayList<>(pesos.keySet());
        ordemDosRestos.sort(Comparator.<String, BigDecimal>comparing(restos::get).reversed()
                .thenComparing(Comparator.nullsLast(Comparator.naturalOrder())));
        int centavosParaDistribuir = centavosRestantes.intValueExact();
        assert centavosParaDistribuir >= 0 && centavosParaDistribuir < pesos.size();
        for (int i = 0; i < centavosParaDistribuir; i++) {
            parcelas.merge(ordemDosRestos.get(i), Dinheiro.deCentavos(1), BigDecimal::add);
        }
        return parcelas;
    }
}
