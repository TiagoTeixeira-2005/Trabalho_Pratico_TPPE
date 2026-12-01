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

_Em até 10 linhas: antes (o legado) e depois (suas classes e responsabilidades). Um diagrama simples é bem-vindo._

## 2. Code smells e refatorações

| # | Smell encontrado (nome do catálogo) | Onde estava | Refatoração aplicada (nome) | Teste que protegeu | Commit |
|---|---|---|---|---|---|
| 1 | **Large Class** / **Long Method** | `SistemaCompras.java` (consolidação do lote e processamento/validação de cotações nas RN-03 e RN-04) | | | |
| 2 | **Primitive Obsession** | `SistemaCompras.java` e `Mercado.java` (uso direto de `Map` para representar o lote e os preços cotados) |  | | |
| 3 | **Feature Envy** | `SistemaCompras.java` (inspecionando dados e validando regras internas dos retornos de `Mercado.java` na RN-04) |  | | |
| 4 | **Método Longo** | `SistemaCompras.fecharRodada()`, linhas 31 a 118: agrega o lote (34 a 44), cota (46 a 72), compra (74 a 79), busca frete (83 a 87) e rateia e persiste (90 a 115). O trecho da compra é `protocolo = null; try { vencedor.comprar(lote, melhorPrecos) } catch (Exception e) { printStackTrace }` | **Extrair Método** → `comprar(vencedor, lote, precos)`, que devolve o protocolo (ou `null` se falhar, como hoje). `fecharRodada()` passa a chamar `String protocolo = comprar(...)` | `CaracterizacaoCompraTest`:<br>`legado_protocoloNullEAceitoEARodadaProssegue`<br>`legado_compraFalha_geraProtocoloNullEPedidoNullAna`<br>`legado_compraLancaRuntimeException_tambemViraProtocoloNull`<br>`legado_compraFalha_naoTentaOutroMercado`<br>`legado_semCotacaoValida_terminaEmNullPointerException`<br>`legado_compraBemSucedida_umComprador` |  |
| 5 | **Comentários como indício de refatoração** | Comentários que dizem *o que* o trecho faz: `// pede cotacao pra todo mundo` (linha 45), `// compra` (73) e `// divide entre os compradores` (89) | **Extrair Método** (o nome do método substitui o comentário) → `comprar()` (linha 73) | `CaracterizacaoCompraTest`:<br>`legado_protocoloNullEAceitoEARodadaProssegue`<br>`legado_compraFalha_geraProtocoloNullEPedidoNullAna`<br>`legado_compraLancaRuntimeException_tambemViraProtocoloNull`<br>`legado_compraFalha_naoTentaOutroMercado`<br>`legado_semCotacaoValida_terminaEmNullPointerException`<br>`legado_compraBemSucedida_umComprador` |  |
| 6 | **Classe Grande ou Inchada** | `SistemaCompras` acumula receber lista, agregar, cotar, escolher, comprar (74 a 79), ratear e persistir (`repo.salvar`, linha 113) | **Extrair Classe** → `ProcessadorCompra`: recebe o método `comprar()` da linha 1 e passa a ser a única classe responsável por tentar a compra | `CaracterizacaoCompraTest`:<br>`legado_protocoloNullEAceitoEARodadaProssegue`<br>`legado_semCotacaoValida_terminaEmNullPointerException`<br>`legado_semNenhumMercado_terminaEmNullPointerException`<br>`legado_semCotacaoValida_naoLancaSemCotacaoValidaException`<br>`legado_compraFalha_geraProtocoloNullEPedidoNullAna`<br>`legado_compraLancaRuntimeException_tambemViraProtocoloNull`<br>`legado_compraFalha_naoTentaOutroMercado`<br>`legado_compraBemSucedida_umComprador` | |
| 7 | **Mudanças Divergentes** | A mesma classe teria de mudar por regra de compra (RN-08, fail-over), por persistência (`repo.salvar`) e por rateio (RN-07). | **Extrair Classe**: `ProcessadorCompra` isola o motivo de mudança "compra". Uma regra nova, como o fail-over, passa a alterar só essa classe | `CaracterizacaoCompraTest`:<br>`legado_protocoloNullEAceitoEARodadaProssegue`<br>`legado_semCotacaoValida_terminaEmNullPointerException`<br>`legado_semNenhumMercado_terminaEmNullPointerException`<br>`legado_semCotacaoValida_naoLancaSemCotacaoValidaException`<br>`legado_compraFalha_geraProtocoloNullEPedidoNullAna`<br>`legado_compraLancaRuntimeException_tambemViraProtocoloNull`<br>`legado_compraFalha_naoTentaOutroMercado`<br>`legado_compraBemSucedida_umComprador` |  |
| 8 | **Aglomerados de Dados** | `vencedor` (linhas 46, 69, 76, 81, 85, 95), `melhorPrecos` (48, 70, 76, 101) e `protocolo` (74, 76, 82, 93, 96) são variáveis soltas que caminham juntas: nascem na escolha do mercado e são consumidas juntas na compra e no rateio. A chamada `comprar(lote, melhorPrecos)` (linha 76) já mostra o par | **Introduzir objeto-parâmetro** / **Extrair Classe** → `CompraConfirmada(cotacao, protocolo)` | `CaracterizacaoCompraTest`:<br>`legado_compraBemSucedida_umComprador`<br>`legado_compraFalha_geraProtocoloNullEPedidoNullAna` |  |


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
| RN-08 | | | | |
| RN-09 | | | | |
| RN-10 | | | | |
| RN-11 | | | | |
| RN-12 | | | | |

## 4. Defesas: técnica, lugar, ataque e teste

| Técnica defensiva | Onde foi aplicada | Problema que evita | Teste que ataca a defesa | Custo / efeito colateral |
|---|---|---|---|---|
| Barricada | | | | |
| Fail fast / pré-condição | | | | |
| Asserção | | | | |
| Exceção com contexto | | | | |
| Cópia defensiva / imutabilidade | | | | |
| `try-with-resources` | | | | |
| Consulta parametrizada | | | | |
| Log seguro | | | | |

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
