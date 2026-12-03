# ClinicaPW2

## Agenda e agendamentos

Médicos, secretaria e administradores podem cadastrar horários em **Disponibilizar horário**. O formulário gera blocos automaticamente no período e nos dias selecionados, conforme a faixa de atendimento e duração da consulta (30 minutos por padrão). Os blocos partem exatamente do horário inicial informado; horários duplicados são ignorados. Na tela **Horários disponíveis**, é possível selecionar vários horários e enviá-los em uma única reserva; secretaria e administração escolhem o paciente uma vez para todo o lote. A reserva em lote é transacional e falha por inteiro se algum horário tiver sido ocupado.

Os formulários de cadastro de médico e paciente mantêm a opção de vincular um usuário existente ainda não associado a uma pessoa.

No cadastro público, pacientes informam seus dados pessoais e credenciais; o sistema cria e vincula `Usuario` e `Paciente` com o perfil `PACIENTE`, liberando o acesso imediatamente. Médicos informam CRM e especialidade, e secretários informam seus dados pessoais. Ambas as contas profissionais são criadas inativas e pendentes até um administrador aprovar ou rejeitar a solicitação em **Administração → Solicitações de cadastro**; a aprovação libera o acesso com o perfil correspondente.

Em **Agendamentos**, a clínica pode confirmar o comparecimento. A confirmação cria a `Consulta` vinculada ao `Agendamento` e altera sua situação para `REALIZADO`. Agendar, por si só, não cria consulta. O cancelamento de um agendamento pendente altera sua situação para `CANCELADO` e libera o horário novamente.

Em **Médicos → Livro de honorários**, administradores e secretaria registram tarifas por médico com data de início de vigência. Cada novo período encerra o anterior na véspera e o histórico não é sobrescrito. Ao confirmar a presença, o sistema busca a tarifa vigente na data marcada e grava uma cópia em `Consulta`; mudanças futuras não alteram consultas registradas. A confirmação é bloqueada se não houver uma tarifa vigente para aquele médico e data.

O cadastro de horários impede duplicidade por médico/data/hora. A reserva bloqueia a linha da agenda durante a transação e somente aceita horários `DISPONIVEL`, evitando que duas requisições reservem o mesmo horário.
