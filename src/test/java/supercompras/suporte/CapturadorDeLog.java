package supercompras.suporte;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;

/**
 * Dublê de teste (dupla A, Vilmar): captura tudo o que é registrado no java.util.logging.
 *
 * Fica anexado ao logger RAIZ (Logger.getLogger("")), o mesmo ponto que a suíte oculta observa.
 * Assim ele vê os registros de qualquer logger do sistema, seja qual for o nome usado
 * (ex.: Logger.getLogger(SistemaCompras.class.getName())).
 *
 * Uso típico (remover sempre no fim, para os testes não dependerem uns dos outros):
 *
 * <pre>
 * try (CapturadorDeLog log = CapturadorDeLog.instalar()) {
 *     sistema.receberLista("ana\n", itens);
 *     assertTrue(log.registrouNoNivel(Level.WARNING));
 *     assertFalse(log.algumaMensagemContem("ana\n"));
 *     assertTrue(log.todasAsMensagensTemUmaLinha());
 * }
 * </pre>
 *
 * Reaproveitado na Fase 3 (RN-02 e RN-11) e pelas outras duplas, que só precisam usá-lo.
 */
public final class CapturadorDeLog extends Handler implements AutoCloseable {

    private final Logger raiz = Logger.getLogger("");
    private final Level nivelOriginalDaRaiz;
    private final List<LogRecord> registros = Collections.synchronizedList(new ArrayList<>());

    private CapturadorDeLog() {
        nivelOriginalDaRaiz = raiz.getLevel();
        setLevel(Level.ALL);
        setFormatter(new SimpleFormatter());
    }

    /** Cria o capturador e o anexa ao logger raiz, liberando todos os níveis. */
    public static CapturadorDeLog instalar() {
        CapturadorDeLog capturador = new CapturadorDeLog();
        capturador.raiz.setLevel(Level.ALL);
        capturador.raiz.addHandler(capturador);
        return capturador;
    }

    @Override
    public void publish(LogRecord registro) {
        if (registro != null && isLoggable(registro)) {
            registros.add(registro);
        }
    }

    @Override
    public void flush() {
    }

    /** Desanexa do logger raiz e devolve o nível que ele tinha antes. */
    @Override
    public void close() {
        raiz.removeHandler(this);
        raiz.setLevel(nivelOriginalDaRaiz);
    }

    /** Cópia dos registros capturados até agora, na ordem em que chegaram. */
    public List<LogRecord> registros() {
        synchronized (registros) {
            return List.copyOf(registros);
        }
    }

    /** Mensagens já formatadas (parâmetros {0}, {1}... substituídos), na ordem em que chegaram. */
    public List<String> mensagens() {
        List<String> mensagens = new ArrayList<>();
        for (LogRecord registro : registros()) {
            mensagens.add(mensagemFormatada(registro));
        }
        return mensagens;
    }

    public boolean vazio() {
        return registros.isEmpty();
    }

    public boolean registrouNoNivel(Level nivel) {
        for (LogRecord registro : registros()) {
            if (registro.getLevel().equals(nivel)) {
                return true;
            }
        }
        return false;
    }

    /** true se algum texto registrado (mensagem formatada ou exceção anexada) contém o trecho. */
    public boolean algumaMensagemContem(String trecho) {
        for (LogRecord registro : registros()) {
            if (mensagemFormatada(registro).contains(trecho)) {
                return true;
            }
            Throwable erro = registro.getThrown();
            if (erro != null && String.valueOf(erro.getMessage()).contains(trecho)) {
                return true;
            }
        }
        return false;
    }

    /** true se nenhuma mensagem tem quebra de linha (\n ou \r), ou seja, nenhuma forja linha nova. */
    public boolean todasAsMensagensTemUmaLinha() {
        for (String mensagem : mensagens()) {
            if (mensagem.indexOf('\n') >= 0 || mensagem.indexOf('\r') >= 0) {
                return false;
            }
        }
        return true;
    }

    private String mensagemFormatada(LogRecord registro) {
        String mensagem = getFormatter().formatMessage(registro);
        return mensagem == null ? "" : mensagem;
    }
}
