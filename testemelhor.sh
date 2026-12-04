#!/usr/bin/env bash
# Compila e executa TODOS os testes de src/test/java (classes *Test), com asserções habilitadas (-ea).
set -euo pipefail

cd "$(dirname "$0")"

GREEN='\033[0;32m'
RED='\033[0;31m'
CYAN='\033[0;36m'
RESET='\033[0m'

./build.sh
echo -e "${GREEN}✔ build OK${RESET}"

LIBS=$(ls libs/*.jar | tr '\n' ':')
CLASSES=$(cd src/test/java && find . -name '*Test.java' | sed 's|^\./||; s|\.java$||; s|/|.|g' | tr '\n' ' ')

TMP_DIR=$(mktemp -d)
trap 'rm -rf "$TMP_DIR"' EXIT

cat << 'EOF' > "$TMP_DIR/ListenerColorido.java"
import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.runner.Description;
import org.junit.runner.JUnitCore;
import org.junit.runner.Result;
import org.junit.runner.notification.Failure;
import org.junit.runner.notification.RunListener;

public class ListenerColorido {
    private static PrintStream filtroSemStack(PrintStream destino) {
        return new PrintStream(new OutputStream() {
            private final ByteArrayOutputStream linha = new ByteArrayOutputStream();

            @Override
            public void write(int b) {
                if (b == '\n') {
                    flushLinha();
                } else if (b != '\r') {
                    linha.write(b);
                }
            }

            private void flushLinha() {
                String texto = linha.toString(StandardCharsets.UTF_8);
                linha.reset();
                if (texto.matches("^\\s*at\\s+.*")
                        || texto.matches("^\\s*\\.\\.\\.\\s+\\d+\\s+more.*")
                        || texto.matches("^Caused by:.*")) {
                    return;
                }
                destino.println(texto);
            }
        }, true, StandardCharsets.UTF_8);
    }

    public static void main(String[] args) throws Exception {
        PrintStream outOriginal = System.out;
        PrintStream errOriginal = System.err;

        JUnitCore core = new JUnitCore();
        Set<String> falharam = new HashSet<>();
        List<String> relatorioFalhas = new ArrayList<>();

        core.addListener(new RunListener() {
            private String atual;

            @Override
            public void testStarted(Description desc) {
                if (desc.getMethodName() != null) {
                    atual = desc.getClassName() + "#" + desc.getMethodName();
                }
            }

            @Override
            public void testFailure(Failure failure) {
                String nome = failure.getDescription().getMethodName() != null
                        ? failure.getDescription().getClassName() + "#" + failure.getDescription().getMethodName()
                        : failure.getDescription().getDisplayName();
                falharam.add(nome);

                StringBuilder bloco = new StringBuilder();
                bloco.append("\033[0;31m✖ ").append(nome).append("\033[0m");
                if (failure.getMessage() != null && !failure.getMessage().isBlank()) {
                    bloco.append("\n\033[0;31m  ").append(failure.getMessage()).append("\033[0m");
                }
                if (failure.getException() != null) {
                    String exc = failure.getException().getClass().getName();
                    if (failure.getMessage() == null || !failure.getMessage().contains(exc)) {
                        bloco.append("\n\033[0;31m  [").append(exc).append("]\033[0m");
                    }
                }
                relatorioFalhas.add(bloco.toString());
            }

            @Override
            public void testFinished(Description desc) {
                if (desc.getMethodName() != null && atual != null && !falharam.contains(atual)) {
                    outOriginal.println("\033[0;32m✔ " + atual + "\033[0m");
                }
                atual = null;
            }
        });

        Class<?>[] classes = new Class<?>[args.length];
        for (int i = 0; i < args.length; i++) {
            classes[i] = Class.forName(args[i]);
        }

        System.setOut(filtroSemStack(outOriginal));
        System.setErr(filtroSemStack(errOriginal));
        Result result;
        try {
            result = core.run(classes);
        } finally {
            System.setOut(outOriginal);
            System.setErr(errOriginal);
        }

        if (!relatorioFalhas.isEmpty()) {
            outOriginal.println("\n\033[0;31m── Falhas encontradas ──\033[0m");
            for (String falha : relatorioFalhas) {
                outOriginal.println(falha);
            }
        }

        outOriginal.printf("%nResumo: %d rodados, %d falhas, %.3fs%n",
                result.getRunCount(), result.getFailureCount(), result.getRunTime() / 1000.0);
        System.exit(result.wasSuccessful() ? 0 : 1);
    }
}
EOF

javac -cp "out/main:out/test:$LIBS" -d "$TMP_DIR" "$TMP_DIR/ListenerColorido.java"

echo -e "${CYAN}── Testes que passaram ──${RESET}"
set +e
java -ea -Dfile.encoding=UTF-8 -cp "out/main:out/test:$TMP_DIR:$LIBS" ListenerColorido $CLASSES
EXIT_CODE=$?
set -e

echo ""
if [ "$EXIT_CODE" -eq 0 ]; then
  echo -e "${GREEN}✔ TUDO VERDE${RESET}"
else
  echo -e "${RED}✖ FALHAS ENCONTRADAS (código $EXIT_CODE)${RESET}"
fi

exit "$EXIT_CODE"