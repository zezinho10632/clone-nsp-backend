# Campos das metas
Tela: /monitoring/fields

## Para que serve a tela Campos das metas
A tela **Campos das metas** (menu Monitoramento → Campos das metas) configura as perguntas das metas 01, 02, 03, 06 e 07 do monitoramento: acrescentar, editar o texto, mudar a ordem e desativar perguntas. A **Meta 05** (higiene das mãos) aparece como "estrutura fixa (OMS)": segue os 5 momentos da OMS e não é configurável.

No topo aparecem a versão da configuração e "Última alteração por [nome] em [data]" (ou "Configuração padrão"). Cada aba de meta mostra quantas perguntas ela tem.

Quem abre: quem tem a tela Campos das metas liberada em Acessos.

Qual conjunto de perguntas cada unidade usa (Padrão ou Neonatal) e quando isso vale é escolhido na tela **Regras por unidade** (menu Monitoramento → Regras por unidade); aqui se edita o texto das perguntas.

## Como acrescentar ou editar uma pergunta da meta
Na tela Campos das metas (menu Monitoramento → Campos das metas), escolha a meta e clique em **Nova pergunta**, ou no lápis de uma pergunta para editar. Na janela, preencha:
- **Texto da pergunta**: de 2 a 160 caracteres;
- **Tipo**: Sim / Não / Não se aplica, Sim / Não, Lista de opções ou Texto livre;
- **Opções · uma por linha, em MAIÚSCULAS** (só para lista): de 2 a 10 opções diferentes, até 60 caracteres cada;
- **Subtítulo na ficha (opcional)**: até 60 caracteres. Perguntas seguidas com o mesmo subtítulo aparecem juntas (ex.: Conferência do rótulo);
- **Entra no percentual** e **Opcional**;
- **Condição de aparecer**: "Sempre visível" ou depende de outra pergunta, com "Mostrar quando a resposta for" SIM ou NÃO.

Clique em **Aplicar à lista**. A pergunta aparece com a etiqueta "Nova · não salva" ou "Alterada · não salva". Para gravar, clique em **Salvar alterações** (aparece "Configuração salva.").

## Como mudar a ordem ou desativar uma pergunta
Na tela Campos das metas (menu Monitoramento → Campos das metas):
- Use as setas **Subir** e **Descer** de cada pergunta para mudar a ordem em que aparece na ficha.
- Use a chave **Ativa/Desativada** para desativar. Desativar tira a pergunta da ficha e das contas, sem apagar o que já foi lançado.

Depois clique em **Salvar alterações**, ou em **Descartar** para desfazer tudo que não foi salvo ("Descartar todas as alterações não salvas?"). Se sair da tela com mudanças, o sistema pergunta "Há perguntas não salvas. Sair e descartar essas alterações?".

Uma pergunta **nunca é apagada**, só desativada.

## Regras e erros da configuração dos campos das metas
Na tela Campos das metas (menu Monitoramento → Campos das metas), as regras são:
- Perguntas com o cadeado **Alimenta o Dashboard** são as que viram indicadores: "Paciente com medicação em infusão?", "Escala de risco de queda na admissão" e "Escala de risco de queda diária" (Meta 06), "Risco na admissão" e "Escala de LPP diária" (Meta 07). Delas **só o texto pode mudar**.
- Só perguntas Sim / Não ou Sim / Não / Não se aplica podem entrar no percentual ("só SIM / NÃO entram no percentual.").
- A condição precisa apontar para outra pergunta SIM / NÃO da mesma meta e não pode formar ciclo.
- Mensagens comuns: "texto de 2 a 160 caracteres e subtítulo até 60.", "lista exige 2 a 10 opções distintas em MAIÚSCULAS de até 60 caracteres.", "pergunta nunca é apagada; desative-a.".

A etiqueta de cada pergunta mostra o tipo, "Entra no percentual" ou "Só informação", "Opcional", o subtítulo e a condição. O tablet guarda a última configuração para trabalhar sem internet.
