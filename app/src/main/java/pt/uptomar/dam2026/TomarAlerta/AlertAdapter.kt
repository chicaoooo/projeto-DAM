package pt.uptomar.dam2026.TomarAlerta

import android.content.res.ColorStateList
import android.text.format.DateFormat
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import pt.uptomar.dam2026.TomarAlerta.databinding.ItemAlertBinding

/**
 * Liga a lista de ocorrências ao RecyclerView, que só cria os cartões visíveis no ecrã
 */
class AlertAdapter(
    private val onClick: (Alert) -> Unit
) : ListAdapter<Alert, AlertAdapter.AlertViewHolder>(DiffCallback) {

    // guarda as views de um cartão, para não as procurar outra vez
    class AlertViewHolder(val binding: ItemAlertBinding) : RecyclerView.ViewHolder(binding.root)

    // cria um cartão novo a partir do layout item_alert.xml
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AlertViewHolder =
        AlertViewHolder(
            ItemAlertBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        )

    /*
     * Preenche o cartão com os dados da ocorrência na posição indicada.
     * É chamado sempre que um cartão aparece no ecrã.
     */
    override fun onBindViewHolder(holder: AlertViewHolder, position: Int) {
        val alert = getItem(position)
        val context = holder.itemView.context
        val status = Status.entries.find { it.value == alert.status }
        val category = Category.entries.find { it.value == alert.category }

        // tocar no cartão abre a publicação completa
        holder.itemView.setOnClickListener { onClick(alert) }

        with(holder.binding) {
            txtTitle.text = alert.title
            txtAddress.text = alert.address
            txtAddress.isVisible = !alert.address.isNullOrBlank()
            txtDate.text = DateFormat.getMediumDateFormat(context).format(alert.createdAt)

            // se a API devolver um valor que a app não conhece, mostra-o como veio
            txtCategory.text = category?.let { context.getString(it.label) } ?: alert.category
            txtStatus.showStatus(status, alert.status)
        }
    }

    /**
     * Permite ao RecyclerView atualizar só os cartões que mudaram
     */
    private object DiffCallback : DiffUtil.ItemCallback<Alert>() {
        override fun areItemsTheSame(oldItem: Alert, newItem: Alert) = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: Alert, newItem: Alert) = oldItem == newItem
    }
}

/**
 * Mostra o estado numa etiqueta arredondada, com o texto na cor do estado e o fundo na mesma cor, mais clara
 */
fun TextView.showStatus(status: Status?, rawValue: String?) {
    // se a API devolver um valor que a app não conhece, mostra-o como veio
    text = status?.let { context.getString(it.label) } ?: rawValue
    val color = ContextCompat.getColor(context, (status ?: Status.PENDING).color)
    setTextColor(color)
    // 0x2E deixa o fundo com cerca de 18% de opacidade
    backgroundTintList = ColorStateList.valueOf(ColorUtils.setAlphaComponent(color, 0x2E))
}
