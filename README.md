# Relatório do grupo: Compras Coletivas de Supermercado

**Grupo:** _(nome do grupo)_
**Integrantes (8):** _(nome, matrícula, @usuário no Git)_

| Nome | Matrícula | @usuário no Git |
|------|-----------|-----------------|
| Arthur Guilherme Aquino Santos |  231037656  | ArthurGuilher62 |
| Caio Lucas Messias Sabino |  231026302  | caiomsabino |
| João Carlos Lobo Sousa Monteiro |  231012245  |  joaolobo10 |
| João Victor Pires Sapiência Santos |  231026400  | JoaoSapiencia |
| Leonardo Porporati Barcellos |  231039113  | oyLeonardo |
| Matheus de Alcântara da Silva Campos |  231026509  | matheusdealcantara |
| Tiago Lemes Teixeira |  231026581  | TiagoTeixeira-2005 |
| Vilmar José Fagundes dos Passos Junior |  231026590  | VilmarFagundes |

> Este relatório é o seu roteiro para a defesa oral. Preencha com **fatos verificáveis** (hashes de commit, nomes de testes). Ele não substitui o domínio individual do código.

## 1. Visão geral da arquitetura
Técnica	Onde	Problema que evita	Teste que ataca	Custo
Fail fast	ProcessadorCompra, lança SemCotacaoValidaException sem cotações	NPE longe da origem	semCotacoes_lancaSemCotacaoValidaException	nenhum
Exceção com contexto	CompraNaoRealizadaException com as falhas como suppressed	perder a causa de cada falha	todasAsComprasFalham_preservaAsCausasComoSuprimidas	memória por falha
Cópia defensiva e imutabilidade	Collections.unmodifiableMap do lote e dos preços	mercado que altera o que recebe	loteEntregueAoMercadoEhImutavel, mercadoQueTentaAlterarOLote_...	uma cópia por compra
Log seguro	WARNING de mensagem fixa, sem nome do mercado	log injection	compraRecusada_registraWarningDeUmaLinhaSemONomeDoMercado, mensagemDeExcecaoComQuebraDeLinha_naoVazaParaOLog	menos detalhe no log
Validação de dado externo	emBranco(protocolo)	protocolo “invisível” aceito	protocoloComEspacosUnicodeNaoQuebraveis_naoEAceito	definição de “branco” mais ampla

_Em até 10 linhas: antes (o legado) e depois (suas classes e responsabilidades). Um diagrama simples é bem-vindo._

## 2. Code smells e refatorações

| # | Smell encontrado (nome do catálogo) | Onde estava | Refatoração aplicada (nome) | Teste que protegeu | Commit |
|---|---|---|---|---|---|
| 1 | Falta de barricada (validação na fronteira) | `SistemaCompras.receberLista`, linhas 22-28: aceita qualquer identificador de comprador (maiúsculas, vazio, nulo, espaços, `\n`, acentos, dígitos de outros alfabetos) | Extrair Classe (`ValidadorEntrada`) + validação via TDD da RN-01 | `CaracterizacaoIdCompradorTest` | `2351593`<br>`a264d2e` |
| 2 | `null` como sinal (falha longe da origem) | `SistemaCompras.receberLista`, linhas 24-26 (`if (itens == null) return;` descarta a lista em silêncio). Quantidade ou SKU nulos são aceitos e só quebram depois, com `NullPointerException` dentro de `fecharRodada` (linhas 38 e 81) | Substituir Condicionais Aninhadas por Cláusulas-Guarda, com fail fast (`EntradaInvalidaException`) via TDD da RN-02 | `CaracterizacaoListaComprasTest`:<br>`legadoIgnoraMapaNuloSemErro`<br>`legadoAceitaQuantidadeNulaEQuebraSoNoFecharRodada`<br>`legadoAceitaSkuNuloEQuebraSoNoFecharRodada` | |
| 3 | Exposição de estrutura interna (*aliasing*) | `SistemaCompras.receberLista`, linha 27 (`listas.put(compradorId, itens)` guarda o mapa do chamador sem cópia) e `fecharRodada`, linha 97 (`p.setItens(l)` repassa o mesmo mapa ao `Pedido`) | Cópia defensiva (`Map.copyOf`) da entrada validada | `CaracterizacaoListaDuplicadaEAliasingTest` | |
| 4 | Campo público | `SistemaCompras`, linha 13 (`public Map<String, Map<String, Integer>> listas`) | Encapsular Campo | `CaracterizacaoListaDuplicadaEAliasingTest` | `37d11f6` |
| 5 | Código Morto (*Dead Code*) e estado estático | `SistemaCompras`, linhas 14 e 32 (`static int contador` é incrementado e nunca lido, e é compartilhado entre instâncias) | Remover Código Morto | `CaracterizacaoIdCompradorTest`<br>`CaracterizacaoListaDuplicadaEAliasingTest` | `441a70e` |
| 6 | `System.out` como log / log inseguro (*log injection*) | `SistemaCompras.receberLista`, linha 23 (imprime o ID e a lista brutos) e `fecharRodada`, linha 64 (imprime o nome do mercado, que vem de sistema externo). Um `\n` no ID ou no nome do mercado forja uma linha falsa na saída | Fase 2 (refatoração, sem mudar o comportamento): Extrair Classe → `LogSeguro`, com `sanitizar` ainda devolvendo o texto sem mudança, e todo valor externo do log passando por ele. Extrair Método → `registrarRecebimento` (`SistemaCompras`) e `registrarFalhaNaCotacao` (`AvaliadorCotacao`). Fase 3 (muda o comportamento, em commits `fix:` via TDD da RN-11): `sanitizar` troca `\n`/`\r` e o log passa para `java.util.logging` em `WARNING`, mexendo só nesses métodos | `CaracterizacaoLogEntradaTest` | `2c7da36`<br>`11d764e`<br>`25db86f`<br>`88e223a`<br>`ac53a74` |
| 7 | Comentários (*Comments*) | Comentários que repetem o nome do método ou dizem *o que* o trecho faz: `// recebe a lista de um comprador` (linha 21), `// pede cotacao pra todo mundo` (45), `// compra` (73) e `// divide entre os compradores` (89) | Remover Comentário (linha 21) e Extrair Método, em que o nome do método substitui o comentário → `comprar()` (linha 73) | Linha 21: —<br>Linha 73, `CaracterizacaoCompraTest`:<br>`legado_protocoloNullEAceitoEARodadaProssegue`<br>`legado_compraFalha_geraProtocoloNullEPedidoNullAna`<br>`legado_compraLancaRuntimeException_tambemViraProtocoloNull`<br>`legado_compraFalha_naoTentaOutroMercado`<br>`legado_semCotacaoValida_terminaEmNullPointerException`<br>`legado_compraBemSucedida_umComprador` | `b8e5fa7`<br>`2af097e` |
| 8 | Método Longo (*Long Method*) | `SistemaCompras.fecharRodada()`, linhas 31 a 118: agrega o lote (34 a 44, consolidação da RN-03), cota e valida as cotações (46 a 72, RN-04), compra (74 a 79), busca frete (83 a 87) e rateia e persiste (90 a 115). O trecho da compra é `protocolo = null; try { vencedor.comprar(lote, melhorPrecos) } catch (Exception e) { printStackTrace }` | Extrair Método → `agruparLote()` (34 a 44) e `escolherVencedor()` (46 a 72), que devolve a `CotacaoValida` vencedora ou `null`. Extrair Método → `comprar(vencedor, lote, precos)`, que devolve o protocolo (ou `null` se falhar, como hoje). `fecharRodada()` passa a chamar `String protocolo = comprar(...)` | `CaracterizacaoCotacaoTest`:<br>`deveSomarQuantidadesPorSkuEntreListas`<br>`excecaoEErrorDoMercadoSaoEngolidos`<br>`loteEntregueAoMercadoEhMutavel`<br>`skuAusenteCustaZeroEVence`<br>`freteIgnoradoNaEscolha`<br>`empateVencePrimeiroDaLista`<br>`CaracterizacaoCompraTest`:<br>`legado_protocoloNullEAceitoEARodadaProssegue`<br>`legado_compraFalha_geraProtocoloNullEPedidoNullAna`<br>`legado_compraLancaRuntimeException_tambemViraProtocoloNull`<br>`legado_compraFalha_naoTentaOutroMercado`<br>`legado_semCotacaoValida_terminaEmNullPointerException`<br>`legado_compraBemSucedida_umComprador` | `236eed1`<br>`32c45f9`<br>`2af097e` |
| 9 | Classe Grande (*Large Class*) | `SistemaCompras` acumula receber lista, agregar o lote (RN-03), cotar e validar as cotações (RN-04), escolher, comprar (74 a 79), ratear e persistir (`repo.salvar`, linha 113) | Extrair Classe → `ProcessadorCompra`: recebe o método `comprar()` extraído no smell 8 e passa a ser a única classe responsável por tentar a compra | `CaracterizacaoCompraTest`:<br>`legado_protocoloNullEAceitoEARodadaProssegue`<br>`legado_semCotacaoValida_terminaEmNullPointerException`<br>`legado_semNenhumMercado_terminaEmNullPointerException`<br>`legado_semCotacaoValida_naoLancaSemCotacaoValidaException`<br>`legado_compraFalha_geraProtocoloNullEPedidoNullAna`<br>`legado_compraLancaRuntimeException_tambemViraProtocoloNull`<br>`legado_compraFalha_naoTentaOutroMercado`<br>`legado_compraBemSucedida_umComprador` | `82a18e4` |
| 10 | Mudanças Divergentes (*Divergent Change*) | `SistemaCompras` teria de mudar por regra de compra (RN-08, fail-over), por persistência (`repo.salvar`) e por rateio (RN-07) | Extrair Classe: `ProcessadorCompra` isola o motivo de mudança "compra". Uma regra nova, como o fail-over, passa a alterar só essa classe | `CaracterizacaoCompraTest`:<br>`legado_protocoloNullEAceitoEARodadaProssegue`<br>`legado_semCotacaoValida_terminaEmNullPointerException`<br>`legado_semNenhumMercado_terminaEmNullPointerException`<br>`legado_semCotacaoValida_naoLancaSemCotacaoValidaException`<br>`legado_compraFalha_geraProtocoloNullEPedidoNullAna`<br>`legado_compraLancaRuntimeException_tambemViraProtocoloNull`<br>`legado_compraFalha_naoTentaOutroMercado`<br>`legado_compraBemSucedida_umComprador` | `82a18e4` |
| 11 | Aglomerados de Dados (*Data Clumps*) | `vencedor` (linhas 46, 69, 76, 81, 85, 95), `melhorPrecos` (48, 70, 76, 101) e `protocolo` (74, 76, 82, 93, 96) são variáveis soltas que caminham juntas: nascem na escolha do mercado e são consumidas juntas na compra e no rateio. A chamada `comprar(lote, melhorPrecos)` (linha 76) já mostra o par | Introduzir Objeto-Parâmetro / Extrair Classe → `CompraConfirmada(cotacao, protocolo)` | `CaracterizacaoCompraTest`:<br>`legado_compraBemSucedida_umComprador`<br>`legado_compraFalha_geraProtocoloNullEPedidoNullAna` | |
| 12 | Obsessão por Primitivos (*Primitive Obsession*) | `SistemaCompras.java` e `Mercado.java` (uso direto de `Map` para representar o lote e os preços cotados) | | | |
| 13 | Inveja de Funcionalidade (*Feature Envy*) | `SistemaCompras.java` (inspecionando dados e validando regras internas dos retornos de `Mercado.java` na RN-04) | | | |
| 14 | Exceção engolida | `SistemaCompras.fecharRodada`: linhas 63-66 (`catch (Throwable t)` na cotação só imprime e passa para o próximo mercado), 77-79 (`e.printStackTrace()` na compra) e 86-87 (`catch` vazio no frete). A falha da compra vira `protocolo = null` e o erro só aparece depois | Lançar as exceções do contrato (`CompraNaoRealizadaException`) via TDD da RN-08 | `CaracterizacaoCotacaoTest`:<br>`excecaoEErrorDoMercadoSaoEngolidos`<br>`CaracterizacaoCompraTest`:<br>`legado_compraFalha_geraProtocoloNullEPedidoNullAna`<br>`legado_compraLancaRuntimeException_tambemViraProtocoloNull`<br>`CaracterizacaoListaComprasTest`:<br>`legadoAceitaQuantidadeNulaEQuebraSoNoFecharRodada` (passa pelo `printStackTrace`) | |
| 15 | Nomes não informativos (*Mysterious Name*) | `SistemaCompras.fecharRodada`, linhas 35-43 e 90-113 (`c`, `l`, `p`, `m`, `r`, `f`, `v`, `sub`) | Renomear Variável | `CaracterizacaoIdCompradorTest`<br>`CaracterizacaoListaDuplicadaEAliasingTest`<br>`CaracterizacaoListaComprasTest`<br>(todos passam por `fecharRodada`) | `13779fe` |
| 16 | Textos mágicos (*Magic Literal*) | Aparece durante a Fase 3: as expressões regulares do ID (`[a-z0-9][a-z0-9_.-]{2,29}`) e do SKU (`[A-Z]{3}-[0-9]{4}`) nascem como literais dentro de `ValidadorEntrada` | Introduzir Constante (passo "refatora" do ciclo de TDD, depois do verde) | Testes da RN-01 e da RN-02 (Fase 3) | |
| 17 | Campo exposto | `PedidoRepositorioJdbc`: campo `Connection c` visível no pacote | Encapsular Campo (`private final`) | `PedidoRepositorioJdbcTest`  `legado_salvaEBuscaPedidoComItens`, `legado_BuscaRetornaApenasComprador` | `36dd5b5` |
| 18 | Método Longo (*Long Method*) | `PedidoRepositorioJdbc.buscarPorComprador()`: consulta, mapeamento do `Pedido` e carga dos itens no mesmo método | Extrair Método → `mapearPedido(ResultSet)` e `carregarItens(Pedido)` | `PedidoRepositorioJdbcTest`  `legado_salvaEBuscaPedidoComItens`, `legado_BuscaRetornaApenasComprador` | `36dd5b5`<br>`bab7ea4` |
| 19 | Textos mágicos (*Magic Literal*) | `PedidoRepositorioJdbc`: SQL escrito inline no construtor, em `salvar()` e na busca | Introduzir Constante (SQL) | `PedidoRepositorioJdbcTest` `legado_salvaEBuscaPedidoComItens`, `legado_BuscaRetornaApenasComprador` | `6075921` |
| 20 | Vazamento de recursos | `PedidoRepositorioJdbc`: `Statement` e `ResultSet` nunca fechados | Introduzir `try-with-resources` | `PedidoRepositorioJdbcTest` `legado_salvaEBuscaPedidoComItens`, `legado_BuscaRetornaApenasComprador` | `2cdcbda` |

## 3. TDD: regra por regra

| Regra | Teste(s) que a especificam | Commit vermelho (`test:`) | Commit verde (`feat:`/`fix:`) | Refatoração posterior |
|---|---|---|---|---|
| RN-01 | | | | |
| RN-02 | | | | |
| RN-03 | | | | |
| RN-04 | | | | |
| RN-05 | | | | |
| RN-06 | | | | |
| RN-07 | | | | |
| RN-08 | `ProcessadorCompraTest`<br>`FecharRodadaCompraTest`<br>`CaracterizacaoCompraTest` |`51c5a58`<br>`4388227`<br>`f62bd4f` | `6e4f41c`<br>`5558214`<br>`5d41b77` | |
| RN-09 | | | | |
| RN-10 | | | | |
| RN-11 | `persisteNomeComApostrofo`<br>`NaoRetornaPedidosDeOutrosClientes`<br>`persisteNomeComPontoEVirgula` | `9401d72`<br>`a5c19b2` | `887ab52`<br>`5668ab9`<br>`99507b1` | |
| RN-12 | `SalvarLancaPersistenciaException`<br>`falhaBuscaCompradorLancaPersistenciaException`<br>`construtorLancaPesistenciaException`<br>`DesfazPedido`<br>`RestauraAutocommitOriginalAposSucesso`<br>`RestauraAutocommitOriginalAposFalha`<br>`NuncaFechaConexaoCompartilhada` | `d7d0f64`<br>`c9c21c4`<br>`fb820bd`<br>`0347ac6`<br>`8fe2f5b`<br>`8fe2f5b`<br>`7f84a31`  | `7ee08bf`<br>`5a56640`<br>`33f8d49`<br>`df98970`<br>`2555c39`<br>`2555c39`| |

## 4. Defesas: técnica, lugar, ataque e teste

| Técnica defensiva | Onde foi aplicada | Problema que evita | Teste que ataca a defesa | Custo / efeito colateral |
|---|---|---|---|---|
| Barricada |`PedidoRepositorioJdbc.buscarPorComprador()`, valida o id com `ValidadorEntrada` antes de consultar | Id hostil chegando ao banco | `IdDeCompradorForaDoFormatoNaoConsultaOBanco` | Uma validação por busca |
| Fail fast / pré-condição | `ProcessadorCompra`, lança `SemCotacaoValidaException` quando não há cotações | `NullPointerException` longe da origem | `semCotacoes_lancaSemCotacaoValidaException` | Nenhum |
| Exceção com contexto | `CompraNaoRealizadaException`, preserva as falhas como *suppressed* | Perder a causa de cada falha | `todasAsComprasFalham_preservaAsCausasComoSuprimidas` | Memória por falha |
| Cópia defensiva / imutabilidade | | | | |
| `try-with-resources` | `PedidoRepositorioJdbc`, construtor, `gravar()`, `buscarPorComprador()` e `carregarItens()` | `Statement` e `ResultSet` vazados | `FechaTodosOsRecursosJdbcEmSucessoEEmFalha` | Nenhum |
| Consulta parametrizada |`PedidoRepositorioJdbc.salvar()`, `buscarPorComprador()` e `carregarItens()` | Injeção de SQL, apóstrofo e `;` no dado | `persisteNomeComApostrofo`, `persisteNomeComPontoEVirgula`, `NaoRetornaPedidosDeOutrosClientes` | Nenhum |
| Log seguro | `LogSeguro`, com registro `WARNING` de mensagem fixa, sem nome do mercado ou dados externos | *Log injection* e falsificação de linhas no log | `compraRecusada_registraWarningDeUmaLinhaSemONomeDoMercado`, `mensagemDeExcecaoComQuebraDeLinha_naoVazaParaOLog` | Menos detalhes no log |

## 5. Onde NÃO aplicamos defesa (e por quê)

_Defesa em excesso também é defeito. Cite pelo menos três lugares onde o grupo decidiu **não** validar ou **não** capturar algo, com a justificativa._

## 6. Decisões difíceis e divergências do grupo

_Pelo menos duas decisões em que houve discordância, as alternativas e o critério usado._

## 7. Limitações conhecidas

_O que o sistema ainda não protege. Honestidade vale ponto na defesa._

## 8. Quem fez o quê

| Integrante | Principais contribuições (commits, testes, partes do código) |
|---|---|
| | |
