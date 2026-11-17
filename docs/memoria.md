# Memória das importações — 17/11/2026

Pedido: “site caiu por RAM”. Contêiner Square Cloud de 512 MB; repouso informado pelo responsável: aproximadamente 325 MB. Essa medida é do processo completo; não é comparável diretamente ao heap do benchmark abaixo.

## Ensaio reproduzível

```sh
./gradlew spreadsheetMemoryBenchmark --offline --console=plain
```

O teste `SpreadsheetMemoryBenchmark` tem a tag `memory-benchmark`, excluída de `test`. Não precisa de Spring, banco, Docker nem dados do hospital. No sandbox foi usado também `-Pkotlin.compiler.execution.strategy=in-process --max-workers=2` para evitar a escrita do daemon Kotlin fora das pastas permitidas. A JVM **do benchmark** usa heap máximo de 512 MiB; isso não configura a API nem reproduz o limite total do contêiner.

Ambiente: Linux, OpenJDK 21.0.13.0.3, POI 5.5.1. Cada cenário gera XLSX fictício via SXSSF (janela de 20 linhas), antes da medição:

- Monitoramento: 6 abas de metas, 1.000 linhas × 60 colunas por aba.
- Cirurgia Forms: aba `Respostas ao formulário 1`, cabeçalhos do formato de 50 colunas; 1.000 linhas × 60 colunas físicas.
- Cirurgia anual: 12 abas `JAN 2026` a `DEZ 2026`, cabeçalhos e separadores dos blocos do formato anual; 1.000 linhas × 60 colunas por mês.

Em cada aba são 100 linhas preenchidas e 900 vazias com formatação. Há uma fórmula de resumo à direita também: a compactação não depende de arquivos sem fórmulas. Os leitores retornam respectivamente 600, 100 e 1.200 registros; a contagem é conferida em todas as execuções. A geração é excluída do tempo e do heap medidos. Um aquecimento por cenário; depois três leituras, com GC solicitado e pausa de 150 ms antes de cada uma. Uma thread amostra `MemoryMXBean.heapMemoryUsage.used` a cada 2 ms; `ThreadMXBean.getThreadAllocatedBytes` mede a alocação acumulada na thread leitora. O tempo é de parede, incluindo a espera de até 2 ms pelo amostrador.

O “antes” foi executado com os quatro leitores originais de `1d3408c`, antes de integrá-los à nova abertura. O ensaio final usou os mesmos arquivos geradores, cabeçalhos, fórmulas, JVM e tarefa nas duas versões. Para reproduzir a referência, use uma cópia daquela revisão com o benchmark e a tarefa Gradle desta mudança. Não é necessário alterar flags do deploy.

## Resultado

Medianas de três leituras por cenário (MiB = 1.048.576 bytes):

| Cenário | Pico antes (MiB) | Pico depois (MiB) | Alocação antes (MiB) | Alocação depois (MiB) | Tempo antes (ms) | Tempo depois (ms) |
|---|---:|---:|---:|---:|---:|---:|
| Monitoramento | 272.5 | 76.0 | 466.1 | 152.6 | 1035.5 | 597.7 |
| Cirurgia Forms | 72.6 | 49.8 | 86.0 | 38.1 | 251.6 | 130.9 |
| Cirurgia anual | 468.2 | 173.5 | 1020.9 | 457.0 | 1892.8 | 1077.0 |

Faixa do pico nas três leituras, incluindo a base:

| Cenário | Antes (MiB) | Depois (MiB) | Base antes/depois, mediana (MiB) |
|---|---:|---:|---:|
| Monitoramento | 271.3–272.9 | 73.0–124.6 | 23.5/23.5 |
| Cirurgia Forms | 68.3–74.0 | 47.9–52.8 | 22.8/22.8 |
| Cirurgia anual | 466.9–469.7 | 167.1–189.5 | 24.7/24.8 |

O pico mediano caiu **72,1% / 31,3% / 62,9%**, respectivamente.

O tempo mediano caiu **42,3% / 48,0% / 43,1%**, respectivamente.

A versão nova teve pico máximo de **189,5 MiB**, contra **469,7 MiB** na referência.

Pico é heap **total amostrado**, incluindo a base do teste; alocação é o total acumulado, não memória simultaneamente retida. O GC e o agendamento afetam os picos, por isso também se registra a faixa das três execuções. São leituras locais, sem persistência: não medem RSS, metaspace, pilhas, memória nativa, repouso da API completa nem importações concorrentes. Os números demonstram a redução nessa carga fictícia; não garantem que o processo inteiro caberá em 512 MB em toda situação.

## Implementação e limites

`shared/spreadsheet/CompactWorkbook.kt` abre o upload por arquivo temporário, sem criar outro byte array do arquivo inteiro. Faz uma passagem StAX pelas entradas de planilha do ZIP, guarda apenas um fragmento de célula por vez e escreve um XLSX compacto em disco. Usa `ZipSecureFile`, preservando as proteções do POI contra ZIPs excessivamente comprimidos; DTD e entidades externas são recusados.

Somente células BLANK sem conteúdo são compactadas; a última célula de cada linha conserva a largura original. Cabeçalhos, coordenadas, lacunas internas, strings vazias (distintas de BLANK nas fórmulas), valores, fórmulas, estilos de células com valor, datas, nomes de abas e metadados do workbook são preservados. Depois de abrir o arquivo compacto com `OPCPackage` em modo de leitura, remove somente o fim inteiramente vazio, conservando as duas primeiras linhas. Havendo fórmulas, strings vazias também impedem esse corte para preservar `COUNTA`/`ISBLANK`. Dados posteriores a lacunas e resumos à direita não são descartados; as regras existentes continuam decidindo o que incorporar.

O POI ainda materializa as células com conteúdo e calcula as fórmulas como antes. `CELL` (inclusive dentro de nomes definidos) consulta atributos de células vazias: nesses arquivos usa-se o original por arquivo, sem compactação/corte, para preservar a avaliação. XLS legado, já aceito por `WorkbookFactory` em Cirurgia/Parto, continua aceito sem compactação. Arquivos densos, com muitas strings vazias explícitas ou com `CELL`, terão ganho menor. O método não é um leitor SAX que usa valores de fórmula possivelmente desatualizados em cache.

Os quatro leitores usam essa abertura, incluindo o anual via `PoiSurgeryWorkbookReader`. O restante das regras não mudou: ids, cabeçalhos, avisos, “NÃO PREENCHIDO”, reconciliação, ensaio e gravação. Workbook, pacote ZIP, streams e temporários são liberados em sucesso ou falha. O custo adicional é disco temporário para o original e o compacto; nenhum arquivo é mantido após a leitura.

`application.yml`: Tomcat máximo 50 threads e mínimo disponível 5; Hikari máximo 5 conexões e mínimo ocioso 2. `open-in-view: false` mantido; sem inicialização preguiçosa. Isso reduz recursos ociosos e limita concorrência para o volume informado, sem atrasar a primeira chamada. O efeito no repouso de produção não foi medido localmente.

**Não há atributo de MANIFEST nem configuração Spring dentro do jar que defina o heap máximo/metaspace de uma JVM já iniciada por `java -jar`.** Esses limites são opções de inicialização da JVM (`-Xmx`, `-XX:MaxMetaspaceSize`, etc.). Sem controle do comando ou ambiente pelo provedor, o jar não pode fixá-los. Não foi adicionado relançamento do processo, flag fictícia, chamada a GC no app nem tentativa de contornar o deploy.

O log opcional por importação não foi incluído; nenhuma informação pessoal ou nome de arquivo enviado foi acrescentado ao log.

## Verificação

- `./gradlew test --offline --console=plain`: 743 testes, 0 falhas, 0 erros, 0 pulados, incluindo os testes de importação e integração com Testcontainers.
- `CompactWorkbookTest`: sete testes novos cobrem cabeçalhos e largura, lacunas, fim vazio, dados à direita, números de linha, Unicode/escape XML, datas, booleanos/valores vazios explícitos, erros, fórmulas entre abas e resumos, `CELL` direto/em nome definido, string vazia versus BLANK, abas vazias, XLS legado, fechamento em falha e arquivo inválido.
- `./gradlew spreadsheetMemoryBenchmark --offline --console=plain`: três cenários, três medidas cada, contagens conferidas; executado antes e depois, fora da suíte normal.
- `git diff --check`: sem erros de whitespace.

Frontend, contratos REST/OpenAPI e migrations não foram alterados.
