package pt.uptomar.dam2026.TomarAlerta

import android.text.format.DateFormat
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import pt.uptomar.dam2026.TomarAlerta.databinding.ItemAlertaBinding

/**
 * Liga a lista de ocorrências ao RecyclerView, que só cria os cartões visíveis no ecrã
 */
class AlertaAdapter : ListAdapter<Alerta, AlertaAdapter.AlertaViewHolder>(Comparador) {

    class AlertaViewHolder(val binding: ItemAlertaBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AlertaViewHolder =
        AlertaViewHolder(
            ItemAlertaBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        )

    override fun onBindViewHolder(holder: AlertaViewHolder, position: Int) {
        val alerta = getItem(position)
        val context = holder.itemView.context
        val estado = Estado.entries.find { it.valor == alerta.estado }
        val categoria = Categoria.entries.find { it.valor == alerta.categoria }

        with(holder.binding) {
            txtTitle.text = alerta.titulo
            txtAddress.text = alerta.morada
            txtDate.text = DateFormat.getMediumDateFormat(context).format(alerta.dataCriacao)

            // se a API devolver um valor que a app não conhece, mostra-o como veio
            txtCategory.text = categoria?.let { context.getString(it.nome) } ?: alerta.categoria
            txtStatus.text = estado?.let { context.getString(it.nome) } ?: alerta.estado
            txtStatus.setTextColor(
                ContextCompat.getColor(context, (estado ?: Estado.PENDENTE).cor)
            )
        }
    }

    /**
     * Permite ao RecyclerView atualizar só os cartões que mudaram
     */
    private object Comparador : DiffUtil.ItemCallback<Alerta>() {
        override fun areItemsTheSame(antigo: Alerta, novo: Alerta) = antigo.id == novo.id
        override fun areContentsTheSame(antigo: Alerta, novo: Alerta) = antigo == novo
    }
}
