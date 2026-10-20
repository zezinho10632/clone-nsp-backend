# Relatório IA da unidade

`POST /api/v1/reports/analysis` exige `REPORT_VIEW`. O frontend envia os fatos já calculados; o backend pede uma narrativa em português, valida o JSON, os limites de texto e seus números. `UNAVAILABLE` é HTTP 200 e permite o texto automático do frontend. `facts` deve ser objeto, até 48 KiB em UTF-8 serializado e oito níveis de objetos/arrays (objeto raiz = nível um).

Configuração por ambiente:

| Variável | Padrão |
|---|---|
| `NSP_AI_PROVIDER` | `gemini` (`gemini`, `openai`, `none`) |
| `NSP_AI_TIMEOUT` | `45s` por tentativa de modelo |
| `NSP_AI_MAX_PER_HOUR` | `12` por pessoa, janela deslizante |
| `GEMINI_API_KEY` | vazia |
| `NSP_AI_GEMINI_MODELS` | `gemini-flash-latest,gemini-flash-lite-latest` |
| `NSP_AI_OPENAI_BASE_URL` | `https://api.openai.com/v1` |
| `NSP_AI_OPENAI_API_KEY` | vazia |
| `NSP_AI_OPENAI_MODELS` | `gpt-4o-mini` |

`none` ou chave vazia desabilita o narrador sem criar clientes. Guarde chaves no ambiente/gerenciador de segredos, nunca no repositório. Nos testes, o provedor é `none`.

Para trocar Gemini por OpenAI, OpenRouter, Groq ou Ollama local, defina `NSP_AI_PROVIDER=openai`, `NSP_AI_OPENAI_BASE_URL` para a URL compatível terminada em `/v1`, `NSP_AI_OPENAI_MODELS` para os modelos disponíveis e `NSP_AI_OPENAI_API_KEY`. Ollama pode usar um valor fictício não vazio quando não exige autenticação. O servidor precisa aceitar modo JSON e os parâmetros do cliente OpenAI. Os modelos são tentados em ordem somente em caso de 429; o retorno identifica o modelo que respondeu (nome informado pelo provedor quando disponível).

Só respostas escritas entram no cache em memória (SHA-256 do contexto e fatos canônicos, 24 horas, 200 entradas). Hits não consomem cota; cada requisição sem cache consome uma unidade, incluindo retry e indisponibilidade. Cache e cotas são locais ao processo e se perdem no restart; múltiplas instâncias têm limites independentes.

`ReportKnowledgePort` permite substituir o acervo de seções Markdown por recuperação com embeddings, sem mudar o caso de uso ou o contrato HTTP. O adapter atual seleciona as chaves em `facts.indicators[*].key` e sempre inclui `situacao`.

A política confere todas as folhas numéricas dos fatos, valores absolutos, arredondamentos a zero/uma casa e sinais trocados; permite também contagens inteiras de meses de zero a doze. Compara após arredondar a uma casa; vírgula é decimal. Um ponto com três casas só é milhar se o inteiro correspondente existir nos fatos. Anos não são liberados a partir do período ou do ano de comparação: precisam constar nos fatos. Números proibidos geram uma nova tentativa; nova violação gera `REJECTED`. JSON inválido ou falha de formato gera `FAILED`.

A conferência numérica não comprova relações entre valores, nomes nem a correção semântica da narrativa. O prompt limita essas afirmações; o frontend continua responsável pela qualidade e origem dos fatos enviados. Não há recálculo de indicadores nem diagnóstico clínico.
