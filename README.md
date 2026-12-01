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
| 1 | Falta de barricada (validação na fronteira) | `SistemaCompras.receberLista`, linhas 22-28: aceita qualquer identificador de comprador (maiúsculas, vazio, nulo, espaços, `\n`, acentos, dígitos de outros alfabetos) | Extrair Classe (`ValidadorEntrada`) + validação via TDD da RN-01 | `CaracterizacaoIdCompradorTest` | |
| 2 | Exposição de estrutura interna (aliasing) | `SistemaCompras.receberLista`, linha 27 (`listas.put(compradorId, itens)` guarda o mapa do chamador sem cópia) e `fecharRodada`, linha 97 (`p.setItens(l)` repassa o mesmo mapa ao `Pedido`) | Cópia defensiva (`Map.copyOf`) da entrada validada | `CaracterizacaoListaDuplicadaEAliasingTest` | |
| 3 | Campo público | `SistemaCompras`, linha 13 (`public Map<String, Map<String, Integer>> listas`) | Encapsular Campo | `CaracterizacaoListaDuplicadaEAliasingTest` | |
| 4 | Estado estático + código morto | `SistemaCompras`, linhas 14 e 32 (`static int contador` é incrementado e nunca lido, e é compartilhado entre instâncias) | Remover código morto | `CaracterizacaoIdCompradorTest`, `CaracterizacaoListaDuplicadaEAliasingTest` | |
| 5 | Comentário redundante | `SistemaCompras`, linha 21 (`// recebe a lista de um comprador` repete o nome do método) | Remover comentário | — | |
| 6 | `null` como sinal (falha longe da origem) | `SistemaCompras.receberLista`, linhas 24-26 (`if (itens == null) return;` descarta a lista em silêncio). Quantidade ou SKU nulos são aceitos e só quebram depois, com `NullPointerException` dentro de `fecharRodada` (linhas 38 e 81) | Substituir Condicionais Aninhadas por Cláusulas-Guarda, com fail fast (`EntradaInvalidaException`) via TDD da RN-02 | `CaracterizacaoListaComprasTest` (`legadoIgnoraMapaNuloSemErro`, `legadoAceitaQuantidadeNulaEQuebraSoNoFecharRodada`, `legadoAceitaSkuNuloEQuebraSoNoFecharRodada`) | |
| 7 | `System.out` como log / log inseguro (*log injection*) | `SistemaCompras.receberLista`, linha 23 (imprime o ID e a lista brutos) e `fecharRodada`, linha 64 (imprime o nome do mercado, que vem de sistema externo). Um `\n` no ID ou no nome do mercado forja uma linha falsa na saída | Não é refatoração (muda o comportamento): `java.util.logging` em `WARNING`, mensagem de uma linha sem a entrada bruta, e Extrair Classe `LogSeguro` (sanitiza `\n`/`\r`) via TDD da RN-02 e da RN-11, em commits `fix:` | `CaracterizacaoLogEntradaTest` | |
| 8 | Exceção engolida | `SistemaCompras.fecharRodada`, linhas 77-79 (`e.printStackTrace()` na compra) e 86-87 (`catch` vazio no frete): a falha vira `protocolo = null` e o erro só aparece depois | Lançar as exceções do contrato (`CompraNaoRealizadaException`) via TDD da RN-08 (dupla D) | `CaracterizacaoListaComprasTest` (`legadoAceitaQuantidadeNulaEQuebraSoNoFecharRodada` passa pelo `printStackTrace`) e os testes de caracterização da compra (dupla D) | |
| 9 | Nomes não informativos | `SistemaCompras.fecharRodada`, linhas 35-43 e 90-113 (`c`, `l`, `p`, `m`, `r`, `f`, `v`, `sub`) | Renomear Variável | `CaracterizacaoIdCompradorTest`, `CaracterizacaoListaDuplicadaEAliasingTest`, `CaracterizacaoListaComprasTest` (todos passam por `fecharRodada`) | |
| 10 | Textos mágicos | Aparece durante a Fase 3: as expressões regulares do ID (`[a-z0-9][a-z0-9_.-]{2,29}`) e do SKU (`[A-Z]{3}-[0-9]{4}`) nascem como literais dentro de `ValidadorEntrada` | Introduzir Constante (passo "refatora" do ciclo de TDD, depois do verde) | Testes da RN-01 e da RN-02 (Fase 3) | |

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
