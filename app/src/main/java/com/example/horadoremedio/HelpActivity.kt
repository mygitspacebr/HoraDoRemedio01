package com.example.horadoremedio

import android.os.Bundle
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

/** Ajuda: todas as funcionalidades do app e como utilizá-las (letra 16sp). */
class HelpActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(20))
        }
        root.addView(TextView(this).apply {
            text = HELP_TEXT
            textSize = 16f
            setPadding(0, dp(4), 0, 0)
        })
        setContentView(screenWithFixedHeader(this, "Ajuda", root) { finish() })
    }

    companion object {
        private const val HELP_TEXT = """1. Adicionar medicamento
Na tela principal, toque em Adicionar medicamento. Informe o nome, a dose (opcional, por exemplo "1 comprimido de 50 mg") e adicione os horários de cada tomada. Toque em Salvar. O alarme já fica agendado para todos os dias nesses horários.

2. Próxima tomada
No topo da tela principal, o app mostra qual é a próxima tomada agendada, com o nome do medicamento, o horário e o dia.

3. Editar, excluir e ativar/desativar
Cada medicamento aparece num cartão com nome, dose e horários. Toque em Editar para mudar nome, dose ou horários, e em Excluir para apagar (os alarmes dele são cancelados). Na tela de edição, cada horário tem os botões Editar (para alterar aquele horário) e Remover. Use o interruptor do cartão para desativar temporariamente um medicamento sem excluí-lo: desativado, ele não toca; ao reativar, os alarmes voltam.

4. Aviso da tomada
Na hora marcada, o celular avisa do jeito escolhido em Configurações, em Tipo de aviso. Em Tela cheia, ele toca o som do alerta repetindo, vibra (se a vibração estiver ligada) e abre a tela de aviso com o nome do medicamento, a dose e o horário, mesmo com a tela bloqueada; se ninguém atender, o som para sozinho depois de 5 minutos, mas a tela continua aberta. Em Pop-up, ele mostra uma faixa no topo da tela com o medicamento, toca o som uma vez e vibra (se ligado); a faixa some em poucos segundos, mas o aviso fica na barra de notificações até você responder. Nos dois tipos, toque em Tomei para encerrar o aviso, em Adiar para ser lembrado de novo depois do tempo de adiamento escolhido nas Configurações, ou em Pular (Pular esta dose, na tela cheia) para dispensar aquela tomada sem ser lembrado de novo — a próxima tomada continua agendada normalmente. No pop-up, tocar no aviso (fora dos botões) abre a tela de aviso, sem repetir o som.

5. Menu (três pontinhos)
No canto superior direito da tela principal, toque nos três pontinhos para abrir Configurações, Ajuda e Sobre. Nas telas internas, a seta de Voltar e o nome da tela ficam fixos no topo: use a seta no canto superior esquerdo para voltar, sem precisar rolar o texto.

6. Tipo de aviso
Em Configurações, escolha em Tipo de aviso entre Tela cheia (som repetindo) e Pop-up (som uma vez), conforme descrito no item 4. A escolha vale para todos os medicamentos e horários.

7. Som do alerta
Em Configurações, toque em Escolher som para selecionar o som do alarme entre os sons do aparelho, ou em Escolher arquivo de áudio para usar um arquivo seu de qualquer pasta (MP3, OGG, M4A, WAV...). Nesse caso, o app guarda uma cópia do arquivo, então o som continua funcionando mesmo se o original for apagado. Toque em Testar som para ouvir como ficou. O som toca no volume de alarme do celular, nos dois tipos de aviso.

8. Vibração
Em Configurações, ligue ou desligue a opção Vibrar no aviso da tomada, conforme a sua preferência. Vale para os dois tipos de aviso.

9. Tempo de adiamento
Em Configurações, escolha no menu o tempo do botão Adiar do aviso: 10, 15, 20 ou 30 minutos.

10. Backup (exportar / importar)
Em Configurações, toque em Exportar para salvar um arquivo de backup (HdoRem-aaaammdd-hhmmss.json) com os medicamentos cadastrados e as configurações (inclusive a cópia do arquivo de som, se você tiver escolhido um). Guarde esse arquivo num lugar seguro. Numa troca de celular, instale o app no aparelho novo, toque em Importar e escolha o arquivo: os medicamentos e as configurações são restaurados e os alarmes, reagendados. Atenção: importar substitui os dados atuais do app.

11. Permissões
Se faltar alguma permissão, ela aparece em Configurações, na seção Permissões. Alarmes exatos permitem tocar na hora certa; notificações permitem mostrar o aviso; ignorar a otimização de bateria evita que o sistema atrase ou cancele os alarmes. Toque no botão de cada permissão e autorize na tela do sistema.

12. Bateria e reinicialização
O app não fica rodando em segundo plano: ele agenda os alarmes no sistema e só acorda na hora da tomada, sem gastar bateria. Ao reiniciar o celular, os alarmes são reagendados automaticamente — você não precisa abrir o app depois de reiniciar.

13. Seus dados
Os medicamentos e as configurações ficam guardados só no seu celular, sem conta e sem nuvem. O único arquivo que sai do aparelho é o backup que você exportar."""
    }
}
