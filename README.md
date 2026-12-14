# Hora do Remédio

App Android de lembrete de medicamento, feito do zero (Kotlin).

## O que faz (v1.3)

- Adicionar medicamento com nome, dose (opcional) e os horários de cada tomada
- Editar, excluir e ativar/desativar cada medicamento
- Na hora marcada, aviso do tipo escolhido em Configurações:
  **Tela cheia** (tela de alarme com som em repetição) ou **Pop-up**
  (faixa no topo da tela, som uma vez, fica na barra de notificações);
  nos dois, vibração opcional e botões **Tomei**, **Adiar** e **Pular**
- Som do alerta escolhível entre os sons de alarme do aparelho ou um
  arquivo de áudio de qualquer pasta (o app guarda uma cópia, que vai
  junto no backup), com teste
- Mostra a próxima tomada na tela principal
- Menu de três pontinhos: Configurações, Ajuda e Sobre
- Configurações: tipo de aviso, som do alerta, vibração liga/desliga, tempo de adiamento
  (10, 15, 20 ou 30 min), backup e permissões
- Backup em JSON (`HdoRem-aaaammdd-hhmmss.json`) com medicamentos e
  configurações, para troca de celular
- Botões e interruptores verde-azulados; nas telas internas, a seta de
  Voltar e o nome da tela ficam fixos no topo, só o conteúdo rola
- Cada horário tem botões **Editar** e **Remover** na tela de edição

## Bateria e reinicialização

O app **não fica rodando em segundo plano**: ele agenda os alarmes no
`AlarmManager` do Android (`setAlarmClock`) e só acorda na hora da tomada.
Entre uma tomada e outra, o consumo é praticamente zero.

Ao reiniciar o celular, o `BootReceiver` reagenda todos os alarmes
automaticamente (também ao mudar hora/fuso e ao atualizar o app).

## Permissões pedidas na tela principal (só as que faltarem)

- Alarmes exatos (Android 12+) — para tocar na hora certa
- Notificações (Android 13+)
- Ignorar otimização de bateria (recomendado)

## Build

Compilado pelo GitHub Actions (workflow `build-apk.yml`), como o Cat Mini Print.
O APK sai em **Actions → run → artefato `app-debug-apk`**.

A assinatura usa uma chave fixa de depuração (`app/debug.keystore.b64`,
decodificada pelo workflow), para o APK novo instalar por cima do anterior
sem perder os medicamentos. Por isso este repositório deve ficar **privado**.

Dados guardados só no aparelho (SharedPreferences), sem conta e sem nuvem.

## Como testar

1. Instale o APK do artefato `app-debug-apk` da build mais recente.
2. Adicione um medicamento de teste com horário para daqui a 2 minutos.
3. Bloqueie a tela e aguarde: deve abrir a tela do alarme com som e vibração.
4. Teste **Adiar 10 min** e, na volta, **Tomei**.
5. Reinicie o celular e confira se o próximo alarme continua agendado
   (a tela principal mostra a próxima tomada).
