package com.pickledgames.stardewvalleyguide.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.pickledgames.stardewvalleyguide.R
import com.pickledgames.stardewvalleyguide.activities.MainActivity
import com.pickledgames.stardewvalleyguide.databinding.ListItemFarmBinding
import com.pickledgames.stardewvalleyguide.fragments.EditFarmDialogFragment
import com.pickledgames.stardewvalleyguide.models.Farm

class FarmsAdapter(
        private val farms: List<Farm>,
        private val onFarmClicked: (farm: Farm, position: Int) -> Unit
) : RecyclerView.Adapter<FarmsAdapter.FarmViewHolder>() {

    /** The Edit Farms screen: a tap opens the edit dialog for that farm. */
    constructor(farms: List<Farm>, mainActivity: MainActivity) : this(farms, { farm, position ->
        EditFarmDialogFragment.newInstance(farm, position)
                .show(mainActivity.supportFragmentManager, EditFarmDialogFragment.TAG)
    })

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FarmViewHolder {
        val binding = ListItemFarmBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        val holder = FarmViewHolder(binding)
        // Resolve the row at tap time: notifyItemRemoved moves the rows below without rebinding them, so a
        // position captured at bind time would point one farm further down (ASV-106).
        binding.root.setOnClickListener {
            val position = holder.bindingAdapterPosition
            if (position != RecyclerView.NO_POSITION && position < farms.size) {
                onFarmClicked(farms[position], position)
            }
        }
        return holder
    }

    override fun getItemCount(): Int {
        return farms.size
    }

    override fun onBindViewHolder(holder: FarmViewHolder, position: Int) {
        holder.bindFarm(farms[position])
    }

    class FarmViewHolder(
            private val binding: ListItemFarmBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bindFarm(farm: Farm) {
            val context = binding.root.context
            binding.farmNameTextView.text = String.format(context.resources.getString(R.string.farm_name_template), farm.name)
            binding.farmTypeTextView.text = String.format(context.resources.getString(R.string.farm_type_template), farm.farmType)
            binding.farmTypeImageView.setImageResource(farm.farmType.getImageId(context))
            binding.farmTypeImageView.contentDescription = farm.name
        }
    }
}
